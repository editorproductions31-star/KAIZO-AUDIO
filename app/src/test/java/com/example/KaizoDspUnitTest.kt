package com.example

import com.example.audio.FftAnalyzer
import com.example.audio.KaizoDspProcessor
import com.example.model.DspPreset
import com.example.model.DspSettings
import com.example.network.YouTubeRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class KaizoDspUnitTest {

    @Test
    fun `dsp processor outputs active telemetry and respects mute`() {
        val processor = KaizoDspProcessor()
        processor.setSampleRate(48000)

        val frames = 1024
        val pcm = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val s = (sin(2.0 * PI * 440.0 * i / 48000.0) * 16000.0).toInt().toShort()
            pcm[i * 2] = s
            pcm[i * 2 + 1] = s
        }

        val activeTelemetry = processor.processInterleavedPcm16(pcm, pcm.size)
        assertTrue(activeTelemetry.isSignalActive)
        assertTrue(activeTelemetry.vuLeftDb > -40f)
        assertEquals(32, activeTelemetry.rtaBands.size)
        assertEquals(128, activeTelemetry.waveformLeft.size)

        processor.updateSettings(DspSettings(masterMuted = true))
        val mutedPcm = ShortArray(frames * 2) { 10000 }
        val mutedTelemetry = processor.processInterleavedPcm16(mutedPcm, mutedPcm.size)
        assertTrue(mutedTelemetry.peakLeftDb <= -59f)
        assertTrue(mutedTelemetry.peakRightDb <= -59f)
    }

    @Test
    fun `fft analyzer detects strong energy around 1kHz bin`() {
        val fft = FftAnalyzer(fftSize = 1024, bandCount = 32)
        val mono = FloatArray(1024) { i ->
            sin(2.0 * PI * 1000.0 * i / 48000.0).toFloat() * 0.8f
        }
        val bands = fft.computeRtaBands(mono, 48000)
        assertEquals(32, bands.size)
        val maxBandIdx = bands.indices.maxByOrNull { bands[it] } ?: -1
        // 1 kHz lies in the middle logarithmic bands (around band 15..20)
        assertTrue("Expected peak near mid bands, got $maxBandIdx", maxBandIdx in 14..21)
        assertTrue(bands[maxBandIdx] > 0.7f)
    }

    @Test
    fun `dsp presets define 10 bands`() {
        DspPreset.entries.forEach { preset ->
            assertEquals(10, preset.eqGainsDb.size)
        }
    }

    @Test
    fun `youtube id extractor handles urls and raw ids`() {
        assertEquals("jfKfPfyJRdk", YouTubeRepository.extractYouTubeVideoId("jfKfPfyJRdk"))
        assertEquals(
            "jfKfPfyJRdk",
            YouTubeRepository.extractYouTubeVideoId("https://www.youtube.com/watch?v=jfKfPfyJRdk&t=30s")
        )
        assertEquals(
            "4xDzrJKXOOY",
            YouTubeRepository.extractYouTubeVideoId("https://youtu.be/4xDzrJKXOOY?si=abc")
        )
        assertEquals(
            "5qap5aO4i9A",
            YouTubeRepository.extractYouTubeVideoId("https://www.youtube.com/shorts/5qap5aO4i9A")
        )
        assertNull(YouTubeRepository.extractYouTubeVideoId("lofi beats search query"))
    }
}
