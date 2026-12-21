package com.example

import android.media.AudioManager
import android.media.AudioTrack
import com.example.audio.AudioDspPrimitives
import com.example.audio.AudioOutputTrack
import com.example.audio.InstrumentKind
import com.example.audio.MusicContext
import com.example.audio.PondAudioEngine
import com.example.audio.SilkHallReverb
import com.example.model.AcousticEnsemble
import com.example.model.AudioMode
import com.example.model.GameWorld
import com.example.model.PondTheme
import com.example.model.SoundscapeStyle
import com.example.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class PondAudioEngineTest {

    @Test
    fun wavetableSineMatchesReferenceSinWithinTolerance() {
        var maxErr = 0.0
        for (i in 0 until 8192) {
            val phaseTable = (i / 8192.0) * AudioDspPrimitives.TABLE_SIZE_DOUBLE
            val radians = (i / 8192.0) * 2.0 * PI
            val approx = AudioDspPrimitives.sampleTable(AudioDspPrimitives.WAVE_SINE, phaseTable).toDouble()
            val exact = sin(radians)
            val err = abs(approx - exact)
            if (err > maxErr) maxErr = err
        }
        assertTrue("Wavetable max error too high: $maxErr", maxErr < 0.0002)
    }

    @Test
    fun transparentLimiterIsStrictlyLinearBelowThresholdAndNeverHardClips() {
        val threshold = 0.78f
        val ceiling = 0.93f

        // Must be 100% LINEAR (zero harmonic/IM distortion!) across normal listening range
        val linearSamples = floatArrayOf(-0.77f, -0.45f, -0.12f, 0f, 0.12f, 0.45f, 0.77f)
        for (x in linearSamples) {
            val y = AudioDspPrimitives.transparentLimit(x, threshold, ceiling)
            assertEquals("Expected exact linearity below threshold for x=$x", x, y, 1e-6f)
        }

        // Must asymptotically stay bounded at or below ceiling (well below 1.0 full-scale!) even under extreme overdrive
        val extremeInputs = floatArrayOf(0.85f, 1.5f, 5f, 25f, 100f, -25f, -100f)
        for (x in extremeInputs) {
            val y = AudioDspPrimitives.transparentLimit(x, threshold, ceiling)
            assertTrue("transparentLimit($x)=$y exceeded ceiling $ceiling", abs(y) <= ceiling + 1e-6f)
            assertTrue("transparentLimit($x)=$y dropped below threshold $threshold", abs(y) > threshold)
        }
    }

    @Test
    fun silkHallReverbRemainsStrictlyBoundedAndDecaysSmoothly() {
        val reverb = SilkHallReverb(sampleRate = 48000)
        var maxWet = 0f

        // Feed a 20ms burst then observe 2.5 seconds of decay
        for (i in 0 until 48000 * 2) {
            val input = if (i < 960) sin(2.0 * PI * 440.0 * i / 48000.0).toFloat() * 0.4f else 0f
            reverb.process(input, -input * 0.8f, decayGain = 0.65f)
            val peak = maxOf(abs(reverb.wetL), abs(reverb.wetR))
            assertTrue("Reverb produced NaN/Inf at sample $i", !peak.isNaN() && !peak.isInfinite())
            if (peak > maxWet) maxWet = peak
        }

        assertTrue("Reverb should produce audible diffused tail, maxWet=$maxWet", maxWet > 0.02f)
        assertTrue("Reverb should never blow up, maxWet=$maxWet", maxWet < 1.2f)
        val tailEnd = maxOf(abs(reverb.wetL), abs(reverb.wetR))
        assertTrue("Reverb tail should smoothly decay toward silence, tailEnd=$tailEnd", tailEnd < 0.08f)
    }

    @Test
    fun voiceStormAndThemeTransitionsProduceZeroClicksZeroClippingAndCleanStereo() {
        val engine = PondAudioEngine(context = null, overrideSampleRate = 48000)
        val renderer = engine.createRendererForTest()
        val frames = renderer.frameCount
        val pcm = ShortArray(frames * 2)

        var prevL = 0
        var prevR = 0
        var maxAbsSample = 0
        var maxDelta = 0
        var sumL = 0L
        var sumR = 0L
        var stereoDiffAccum = 0L
        var totalSamples = 0L

        val baseSettings = UserSettings(
            audioMode = AudioMode.MUSIC_AND_EFFECTS,
            musicVolume = 0.85f,
            sfxVolume = 0.90f,
            ambientVolume = 0.75f,
            soundscapeStyle = SoundscapeStyle.SPRING_RAIN,
            acousticEnsemble = AcousticEnsemble.FELT_PIANO
        )

        fun verifyChunk(settings: UserSettings, ctx: MusicContext, silence: Boolean = false) {
            renderer.renderChunk(pcm, settings, ctx, shouldSilence = silence)
            for (f in 0 until frames) {
                val curL = pcm[f * 2].toInt()
                val curR = pcm[f * 2 + 1].toInt()
                val absPeak = maxOf(abs(curL), abs(curR))
                if (absPeak > maxAbsSample) maxAbsSample = absPeak

                val step = maxOf(abs(curL - prevL), abs(curR - prevR))
                if (step > maxDelta) maxDelta = step

                sumL += curL
                sumR += curR
                stereoDiffAccum += abs(curL - curR)
                totalSamples++

                prevL = curL
                prevR = curR
            }
        }

        val twilightCtx = MusicContext(
            theme = PondTheme.TWILIGHT,
            bloomProgress = 0.65f,
            pondActivity = 0.75f,
            harmonicTension = 0.40f
        )

        // 1. Warm up steady acoustic music across 25 chunks (~1.06 seconds)
        repeat(25) { verifyChunk(baseSettings, twilightCtx) }

        // 2. Inject heavy 42-voice overlapping acoustic storm (exceeding 36-slot pool!)
        val kinds = InstrumentKind.entries
        for (i in 0 until 42) {
            renderer.activateVoice(
                kind = kinds[i % kinds.size],
                freqHz = 220f + (i % 8) * 75f,
                durationSec = 0.7f + (i % 4) * 0.45f,
                gain = 0.18f,
                pan = ((i % 7) - 3) * 0.22f,
                delaySec = (i % 5) * 0.004f,
                isMusicLayer = i % 3 == 0
            )
        }
        repeat(35) { verifyChunk(baseSettings, twilightCtx) }

        // 3. Switch themes, ensembles, and soundscapes mid-stream (must crossfade with ZERO clicks!)
        val morningCtx = twilightCtx.copy(theme = PondTheme.MORNING, isCelebration = true)
        val harpSettings = baseSettings.copy(
            acousticEnsemble = AcousticEnsemble.WATER_HARP,
            soundscapeStyle = SoundscapeStyle.BAMBOO_CHIMES
        )
        repeat(25) { verifyChunk(harpSettings, morningCtx) }

        val moonlitCtx = twilightCtx.copy(theme = PondTheme.MOONLIT, isCelebration = false)
        val bowlSettings = baseSettings.copy(
            acousticEnsemble = AcousticEnsemble.SINGING_BOWLS,
            soundscapeStyle = SoundscapeStyle.FROST_HARP
        )
        repeat(25) { verifyChunk(bowlSettings, moonlitCtx) }

        // 4. Smooth pause-silence fade and smooth resume fade-in
        repeat(10) { verifyChunk(bowlSettings, moonlitCtx, silence = true) }
        repeat(15) { verifyChunk(bowlSettings, moonlitCtx, silence = false) }

        val meanL = abs(sumL.toDouble() / totalSamples)
        val meanR = abs(sumR.toDouble() / totalSamples)
        val avgStereoDiff = stereoDiffAccum.toDouble() / totalSamples

        assertTrue("Expected rich audible output, peak=$maxAbsSample", maxAbsSample > 1500)
        assertTrue("Hard clipping detected! maxAbsSample=$maxAbsSample", maxAbsSample < 30600)
        assertTrue("Step click/pop detected! maxDelta=$maxDelta", maxDelta < 4800)
        assertTrue("DC offset drift detected! meanL=$meanL meanR=$meanR", meanL < 140.0 && meanR < 140.0)
        assertTrue("Expected wide stereo soundstage, avgStereoDiff=$avgStereoDiff", avgStereoDiff > 40.0)
    }

    @Test
    fun allGameWorldsProduceDistinctCleanSoundtracksAndSmoothWorldTransitions() {
        val baseSettings = UserSettings(
            audioMode = AudioMode.MUSIC_AND_EFFECTS,
            musicVolume = 0.85f,
            sfxVolume = 0.90f,
            ambientVolume = 0.75f
        )

        val signatures = mutableMapOf<GameWorld, Long>()

        for (world in GameWorld.entries) {
            val engine = PondAudioEngine(context = null, overrideSampleRate = 48000)
            val renderer = engine.createRendererForTest()
            val frames = renderer.frameCount
            val pcm = ShortArray(frames * 2)
            val ctx = MusicContext(
                theme = PondTheme.TWILIGHT,
                gameWorld = world,
                bloomProgress = 0.5f,
                pondActivity = 0.5f,
                isSubdued = false
            )
            var prevL = 0
            var prevR = 0
            var maxAbs = 0
            var maxDelta = 0
            var weightedHash = 0L

            repeat(35) { chunkIdx ->
                renderer.renderChunk(pcm, baseSettings.copy(gameWorld = world), ctx, shouldSilence = false)
                for (f in 0 until frames) {
                    val l = pcm[f * 2].toInt()
                    val r = pcm[f * 2 + 1].toInt()
                    val peak = maxOf(abs(l), abs(r))
                    if (peak > maxAbs) maxAbs = peak
                    val delta = maxOf(abs(l - prevL), abs(r - prevR))
                    if (delta > maxDelta) maxDelta = delta
                    if (chunkIdx in 5..30 && f % 64 == 0) {
                        weightedHash = weightedHash * 31L + (l / 32) + (r / 32) * 7L
                    }
                    prevL = l
                    prevR = r
                }
            }

            assertTrue("World $world too quiet: maxAbs=$maxAbs", maxAbs > 2000)
            assertTrue("World $world clipped: maxAbs=$maxAbs", maxAbs < 30600)
            assertTrue("World $world click/pop detected: maxDelta=$maxDelta", maxDelta < 4800)
            signatures[world] = weightedHash
        }

        // All 5 worlds must render genuinely distinct waveforms
        assertEquals(
            "Expected all 5 GameWorlds to produce distinct soundtracks: $signatures",
            GameWorld.entries.size,
            signatures.values.toSet().size
        )

        // Rapid live switching across all 5 worlds on a single streaming renderer must remain click-free!
        val switchEngine = PondAudioEngine(context = null, overrideSampleRate = 48000)
        val switchRenderer = switchEngine.createRendererForTest()
        val frames = switchRenderer.frameCount
        val pcm = ShortArray(frames * 2)
        var prevL = 0
        var prevR = 0
        var maxSwitchDelta = 0
        for (world in GameWorld.entries) {
            val ctx = MusicContext(theme = PondTheme.TWILIGHT, gameWorld = world, bloomProgress = 0.4f)
            repeat(18) {
                switchRenderer.renderChunk(pcm, baseSettings.copy(gameWorld = world), ctx, shouldSilence = false)
                for (f in 0 until frames) {
                    val l = pcm[f * 2].toInt()
                    val r = pcm[f * 2 + 1].toInt()
                    val delta = maxOf(abs(l - prevL), abs(r - prevR))
                    if (delta > maxSwitchDelta) maxSwitchDelta = delta
                    prevL = l
                    prevR = r
                }
            }
        }
        assertTrue("Click detected during live world switching: maxSwitchDelta=$maxSwitchDelta", maxSwitchDelta < 4800)
    }

    private class FakeAudioOutputTrack(
        override val bufferSizeInFrames: Int = 2048 * 8,
        private val failWithDeadObjectAfterWrites: Int = Int.MAX_VALUE,
        private val failOnPlay: Boolean = false
    ) : AudioOutputTrack {
        val writes = AtomicInteger(0)
        val released = AtomicBoolean(false)
        val pausedAndFlushed = AtomicBoolean(false)
        private val playingState = AtomicBoolean(false)

        override val isPlaying: Boolean
            get() = playingState.get() && !released.get()

        override fun writeBlocking(pcm: ShortArray, offset: Int, size: Int): Int {
            if (released.get()) return AudioTrack.ERROR_DEAD_OBJECT
            val count = writes.incrementAndGet()
            if (count > failWithDeadObjectAfterWrites) {
                return AudioTrack.ERROR_DEAD_OBJECT
            }
            try {
                Thread.sleep(2)
            } catch (_: InterruptedException) {
                return AudioTrack.ERROR_INVALID_OPERATION
            }
            return size
        }

        override fun play() {
            if (failOnPlay) throw IllegalStateException("AudioTrack play failed on dead route")
            playingState.set(true)
        }

        override fun pauseAndFlush() {
            pausedAndFlushed.set(true)
            playingState.set(false)
        }

        override fun stopAndRelease() {
            playingState.set(false)
            released.set(true)
        }
    }

    private fun awaitCondition(timeoutMs: Long = 6000L, predicate: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return true
            Thread.sleep(10)
        }
        return predicate()
    }

    @Test
    fun recoversAutomaticallyFromDeadAudioTrackAndPlayExceptions() {
        val createdTracks = CopyOnWriteArrayList<FakeAudioOutputTrack>()
        val engine = PondAudioEngine(
            context = null,
            overrideSampleRate = 48000,
            trackFactory = { _, _ ->
                val index = createdTracks.size
                val track = when (index) {
                    // Track 0 fails with ERROR_DEAD_OBJECT mid-stream (typical Bluetooth disconnect)
                    0 -> FakeAudioOutputTrack(failWithDeadObjectAfterWrites = 5)
                    // Track 1 throws IllegalStateException on play() (Bluetooth handoff race)
                    1 -> FakeAudioOutputTrack(failOnPlay = true)
                    // Track 2 succeeds and keeps streaming smoothly
                    else -> FakeAudioOutputTrack()
                }
                createdTracks.add(track)
                track
            },
            routeSettleDelayMs = 15L,
            retryBackoffMs = 15L,
            routeFocusReclaimDelayMs = 20L,
            focusRequestOverride = { AudioManager.AUDIOFOCUS_REQUEST_GRANTED }
        )

        try {
            engine.start()
            val recovered = awaitCondition {
                createdTracks.size >= 3 &&
                    createdTracks[0].released.get() &&
                    createdTracks[1].released.get() &&
                    createdTracks[2].isPlaying &&
                    createdTracks[2].writes.get() >= 6
            }
            assertTrue(
                "Engine should release dead/failed tracks and resume streaming on track #3 (created=${createdTracks.size})",
                recovered
            )
        } finally {
            engine.stop()
        }
    }

    @Test
    fun recoversSmoothlyAcrossBluetoothConnectAndDisconnectRouteChanges() {
        val createdTracks = CopyOnWriteArrayList<FakeAudioOutputTrack>()
        val focusRequests = AtomicInteger(0)
        val engine = PondAudioEngine(
            context = null,
            overrideSampleRate = 48000,
            trackFactory = { _, _ ->
                FakeAudioOutputTrack().also { createdTracks.add(it) }
            },
            routeSettleDelayMs = 20L,
            retryBackoffMs = 15L,
            routeFocusReclaimDelayMs = 25L,
            focusRequestOverride = {
                focusRequests.incrementAndGet()
                AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        )

        try {
            engine.start()
            assertTrue(
                "Initial AudioTrack should start playing",
                awaitCondition { createdTracks.size == 1 && createdTracks[0].isPlaying }
            )

            // Simulate Bluetooth connect + spurious transient focus loss during BT handoff
            engine.notifyAudioRouteChanged()
            engine.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)

            assertTrue(
                "Engine should release old speaker track, reclaim focus, and resume on Bluetooth track",
                awaitCondition {
                    createdTracks.size >= 2 &&
                        createdTracks[0].released.get() &&
                        !engine.isFocusPausedForTest &&
                        createdTracks[1].isPlaying &&
                        createdTracks[1].writes.get() >= 5
                }
            )

            // Simulate Bluetooth disconnect back to speaker
            engine.notifyAudioRouteChanged()
            assertTrue(
                "Engine should release Bluetooth track and seamlessly resume on speaker track",
                awaitCondition {
                    createdTracks.size >= 3 &&
                        createdTracks[1].released.get() &&
                        createdTracks[2].isPlaying &&
                        createdTracks[2].writes.get() >= 5
                }
            )

            // Independent focus loss (outside the Bluetooth route-change window) must stay paused until resume/gain
            engine.expireRouteChangeWindowForTest()
            engine.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
            assertTrue("Focus loss should pause playback", engine.isFocusPausedForTest)

            // Returning to foreground (setPaused(false)) when focus is granted must clear focusPaused
            engine.setPaused(false)
            assertFalse("Resuming with granted focus should clear focusPaused", engine.isFocusPausedForTest)
        } finally {
            engine.stop()
        }
    }
}
