package com.example

import com.example.audio.MusicContext
import com.example.audio.PondAudioEngine
import com.example.model.AudioMode
import com.example.model.PondTheme
import com.example.model.SoundscapeStyle
import com.example.model.UserSettings
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class PondAudioEngineTest {

    @Test
    fun wavetableSineMatchesReferenceSinWithinTolerance() {
        var maxErr = 0.0
        for (i in 0 until 8192) {
            val phaseTable = (i / 8192.0) * PondAudioEngine.TABLE_SIZE_DOUBLE
            val radians = (i / 8192.0) * 2.0 * PI
            val approx = PondAudioEngine.fastSin(phaseTable).toDouble()
            val exact = sin(radians)
            val err = abs(approx - exact)
            if (err > maxErr) maxErr = err
        }
        assertTrue("Wavetable max error too high: $maxErr", maxErr < 0.0002)
    }

    @Test
    fun asymptoticSoftClipNeverHardClipsEvenUnderExtremeOverdrive() {
        val limit = 0.86f
        val extremeInputs = floatArrayOf(0f, 0.25f, 1f, 3f, 10f, 50f, -50f, -100f)
        for (x in extremeInputs) {
            val y = PondAudioEngine.softClip(x, limit)
            assertTrue("softClip($x)=$y exceeded limit $limit", abs(y) < limit)
        }
    }

    @Test
    fun voiceStormMidPlaybackProducesZeroClicksAndZeroHardClipping() {
        val engine = PondAudioEngine()
        val renderer = engine.createRendererForTest()
        val settings = UserSettings(
            audioMode = AudioMode.MUSIC_AND_EFFECTS,
            musicVolume = 0.9f,
            sfxVolume = 0.95f,
            ambientVolume = 0.8f,
            soundscapeStyle = SoundscapeStyle.SPRING_RAIN
        )
        val ctx = MusicContext(
            theme = PondTheme.TWILIGHT,
            bloomProgress = 0.75f,
            pondActivity = 0.85f,
            harmonicTension = 0.4f,
            isCelebration = false,
            isSubdued = false
        )

        val pcm = ShortArray(1024 * 2)
        var prevL = 0
        var prevR = 0
        var maxAbsSample = 0
        var maxDelta = 0

        // Warm up steady music playback for 20 chunks (~464 ms)
        repeat(20) {
            renderer.renderChunk(pcm, settings, ctx, shouldSilence = false)
            prevL = pcm[pcm.size - 2].toInt()
            prevR = pcm[pcm.size - 1].toInt()
        }

        // Inject a heavy burst of 36 overlapping voices mid-stream (exceeding pool size 32!)
        val kinds = PondAudioEngine.VoiceKind.entries
        for (i in 0 until 36) {
            renderer.activateVoice(
                kind = kinds[i % kinds.size],
                baseFreq = 260f + (i % 9) * 85f,
                endFreq = 340f + (i % 9) * 105f,
                duration = 0.8f + (i % 5) * 0.3f,
                gain = 0.22f,
                pan = ((i % 7) - 3) * 0.2f,
                delay = (i % 4) * 0.005f,
                isMusicLayer = i % 3 == 0
            )
        }

        // Render 40 chunks (~928 ms) through the overlapping voice storm
        repeat(40) {
            renderer.renderChunk(pcm, settings, ctx, shouldSilence = false)
            for (f in 0 until 1024) {
                val curL = pcm[f * 2].toInt()
                val curR = pcm[f * 2 + 1].toInt()
                val absPeak = maxOf(abs(curL), abs(curR))
                if (absPeak > maxAbsSample) maxAbsSample = absPeak

                val deltaL = abs(curL - prevL)
                val deltaR = abs(curR - prevR)
                val step = maxOf(deltaL, deltaR)
                if (step > maxDelta) maxDelta = step

                prevL = curL
                prevR = curR
            }
        }

        // Verify audio actually produced rich non-silent signal
        assertTrue("Expected audible output, peak=$maxAbsSample", maxAbsSample > 1200)
        // Strictly below 16-bit full-scale clip (0.86 * 32767 = 28179)
        assertTrue("Hard clipping detected! maxAbsSample=$maxAbsSample", maxAbsSample < 28500)
        // Smooth continuous waveform without step clicks/pops
        assertTrue("Step click/pop detected! maxDelta=$maxDelta", maxDelta < 5500)
    }
}
