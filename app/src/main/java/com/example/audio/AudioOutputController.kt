package com.example.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * Minimal abstraction over [AudioTrack] so the streaming loop can safely recover from
 * `ERROR_DEAD_OBJECT`, stalled writes, and Bluetooth / headset route transitions — and
 * be verified directly in JVM unit tests.
 */
internal interface AudioOutputTrack {
    val bufferSizeInFrames: Int
    val isPlaying: Boolean
    fun writeBlocking(pcm: ShortArray, offset: Int, size: Int): Int
    fun play()
    fun pauseAndFlush()
    fun stopAndRelease()
}

internal class AndroidAudioOutputTrack(
    private val track: AudioTrack
) : AudioOutputTrack {

    override val bufferSizeInFrames: Int
        get() = runCatching { track.bufferSizeInFrames }.getOrDefault(0)

    override val isPlaying: Boolean
        get() = runCatching {
            track.state == AudioTrack.STATE_INITIALIZED &&
                track.playState == AudioTrack.PLAYSTATE_PLAYING
        }.getOrDefault(false)

    override fun writeBlocking(pcm: ShortArray, offset: Int, size: Int): Int {
        return track.write(pcm, offset, size, AudioTrack.WRITE_BLOCKING)
    }

    override fun play() {
        track.play()
    }

    override fun pauseAndFlush() {
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.pause()
                track.flush()
            }
        }
    }

    override fun stopAndRelease() {
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
            }
        }
        runCatching {
            track.release()
        }
    }

    companion object {
        fun create(sampleRate: Int, frameCount: Int): AudioOutputTrack? {
            val bytesPerFrame = 4 // stereo 16-bit PCM
            val chunkBytes = frameCount * bytesPerFrame
            val minBufBytes = runCatching {
                AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }.getOrDefault(chunkBytes).coerceAtLeast(chunkBytes)

            // Generous ~340ms hardware AudioTrack FIFO (8 chunks of 2048 frames @ 48 kHz = 65,536 bytes)
            val desiredBufferBytes = maxOf(minBufBytes * 6, chunkBytes * 8)
            val trackBufferBytes = ((desiredBufferBytes + chunkBytes - 1) / chunkBytes) * chunkBytes

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(trackBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return null

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching { track.release() }
                return null
            }

            return AndroidAudioOutputTrack(track)
        }
    }
}

/**
 * Observes Android audio output route changes (Bluetooth A2DP / BLE Audio / SCO, wired headsets,
 * USB audio, hearing aids) and manages [AudioManager] focus requests without requiring any extra
 * Android permissions.
 */
internal class AndroidAudioRouteAndFocusManager(
    private val appContext: Context?,
    private val onFocusChange: (Int) -> Unit,
    private val onRouteChanged: () -> Unit
) {
    private val stateLock = Any()
    private var audioManager: AudioManager? = null
    private var focusRequest: AudioFocusRequest? = null
    private var deviceCallback: AudioDeviceCallback? = null
    private var noisyReceiver: BroadcastReceiver? = null
    private val knownSinkDeviceIds = HashSet<Int>()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        onFocusChange(change)
    }

    private fun resolveAudioManager(): AudioManager? {
        val ctx = appContext ?: return null
        return audioManager ?: (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
            ?.also { audioManager = it }
    }

    fun registerRouteObservers() {
        val ctx = appContext ?: return
        val am = resolveAudioManager() ?: return
        synchronized(stateLock) {
            if (deviceCallback == null) {
                knownSinkDeviceIds.clear()
                runCatching {
                    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                        .filter { it.isSink && isRelevantOutputDeviceType(it.type) }
                        .forEach { knownSinkDeviceIds.add(it.id) }
                }

                val callback = object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                        val routeChanged = synchronized(stateLock) {
                            var changed = false
                            for (device in addedDevices) {
                                if (device.isSink && isRelevantOutputDeviceType(device.type)) {
                                    if (knownSinkDeviceIds.add(device.id)) {
                                        changed = true
                                    }
                                }
                            }
                            changed
                        }
                        if (routeChanged) {
                            onRouteChanged()
                        }
                    }

                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                        val routeChanged = synchronized(stateLock) {
                            var changed = false
                            for (device in removedDevices) {
                                if (device.isSink && isRelevantOutputDeviceType(device.type)) {
                                    if (knownSinkDeviceIds.remove(device.id)) {
                                        changed = true
                                    }
                                }
                            }
                            changed
                        }
                        if (routeChanged) {
                            onRouteChanged()
                        }
                    }
                }

                runCatching {
                    am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
                    deviceCallback = callback
                }
            }

            if (noisyReceiver == null) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                            // Games continue playing on speaker after Bluetooth/headset disconnect;
                            // rebuild AudioTrack so playback switches cleanly without going silent.
                            onRouteChanged()
                        }
                    }
                }
                runCatching {
                    ContextCompat.registerReceiver(
                        ctx,
                        receiver,
                        IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )
                    noisyReceiver = receiver
                }
            }
        }
    }

    fun unregisterRouteObservers() {
        val ctx = appContext
        val am = audioManager
        synchronized(stateLock) {
            deviceCallback?.let { cb ->
                runCatching { am?.unregisterAudioDeviceCallback(cb) }
            }
            deviceCallback = null
            knownSinkDeviceIds.clear()

            noisyReceiver?.let { receiver ->
                runCatching { ctx?.unregisterReceiver(receiver) }
            }
            noisyReceiver = null
        }
    }

    @Suppress("DEPRECATION")
    fun requestAudioFocus(): Int {
        val am = resolveAudioManager() ?: return AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(focusListener)
                    .build()
                    .also { focusRequest = it }
                am.requestAudioFocus(req)
            } else {
                am.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
    }

    @Suppress("DEPRECATION")
    fun abandonAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                am.abandonAudioFocus(focusListener)
            }
        }
    }

    companion object {
        internal fun isRelevantOutputDeviceType(type: Int): Boolean {
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                type == AudioDeviceInfo.TYPE_USB_ACCESSORY ||
                type == AudioDeviceInfo.TYPE_HDMI ||
                type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                type == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
                type == AudioDeviceInfo.TYPE_AUX_LINE ||
                type == AudioDeviceInfo.TYPE_DOCK
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                type == AudioDeviceInfo.TYPE_USB_HEADSET
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                type == AudioDeviceInfo.TYPE_HEARING_AID
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    type == AudioDeviceInfo.TYPE_HDMI_EARC)
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                type == AudioDeviceInfo.TYPE_BLE_BROADCAST
            ) {
                return true
            }
            return false
        }
    }
}
