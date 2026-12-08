package com.example.audio

import com.example.model.DspSettings
import com.example.model.EQ_FREQUENCIES_HZ
import com.example.model.MeterTelemetry
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Schroeder-style stereo reverb using 4 parallel comb filters + 2 series allpass filters per channel.
 */
private class StereoReverb {
    private val combDelaysL = intArrayOf(1116, 1188, 1277, 1356)
    private val combDelaysR = intArrayOf(1139, 1211, 1300, 1379)
    private val allpassDelays = intArrayOf(556, 441)

    private val combsL = combDelaysL.map { DoubleArray(it) }
    private val combsR = combDelaysR.map { DoubleArray(it) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)

    private val allpassL = allpassDelays.map { DoubleArray(it) }
    private val allpassR = allpassDelays.map { DoubleArray(it) }
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    fun reset() {
        combsL.forEach { it.fill(0.0) }
        combsR.forEach { it.fill(0.0) }
        allpassL.forEach { it.fill(0.0) }
        allpassR.forEach { it.fill(0.0) }
    }

    fun process(inL: Double, inR: Double, roomSize: Float, mix: Float): Pair<Double, Double> {
        val feedback = (0.70 + roomSize.coerceIn(0.1f, 0.95f) * 0.25)
        val monoInput = (inL + inR) * 0.35

        var wetL = 0.0
        var wetR = 0.0
        for (i in 0 until 4) {
            val bufL = combsL[i]
            val idxL = combIdxL[i]
            val outL = bufL[idxL]
            bufL[idxL] = monoInput + outL * feedback
            combIdxL[i] = (idxL + 1) % bufL.size
            wetL += outL

            val bufR = combsR[i]
            val idxR = combIdxR[i]
            val outR = bufR[idxR]
            bufR[idxR] = monoInput + outR * feedback
            combIdxR[i] = (idxR + 1) % bufR.size
            wetR += outR
        }
        wetL *= 0.25
        wetR *= 0.25

        for (i in 0 until 2) {
            val apBufL = allpassL[i]
            val idxL = apIdxL[i]
            val bufOutL = apBufL[idxL]
            val newValL = wetL + bufOutL * 0.5
            apBufL[idxL] = newValL
            wetL = bufOutL - wetL * 0.5
            apIdxL[i] = (idxL + 1) % apBufL.size

            val apBufR = allpassR[i]
            val idxR = apIdxR[i]
            val bufOutR = apBufR[idxR]
            val newValR = wetR + bufOutR * 0.5
            apBufR[idxR] = newValR
            wetR = bufOutR - wetR * 0.5
            apIdxR[i] = (idxR + 1) % apBufR.size
        }

        val wetMix = mix.coerceIn(0f, 1f).toDouble()
        val dryMix = 1.0 - wetMix * 0.45
        return (inL * dryMix + wetL * wetMix) to (inR * dryMix + wetR * wetMix)
    }
}

/**
 * Complete real-time stereo PCM DSP engine:
 * 10-band EQ -> Bass Boost & Treble Shelf -> 4-band Complementary Crossover Mixer ->
 * Stereo Enhancer (M/S) -> Reverb -> Compressor -> Master Bus -> Brickwall Limiter ->
 * Real-time VU, Peak, RMS, RTA Spectrum & Waveform telemetry.
 */
class KaizoDspProcessor {
    private var sampleRate = 48000.0
    @Volatile
    private var settings = DspSettings()
    @Volatile
    private var peakHoldDurationSec = 1.8f
    @Volatile
    private var configDirty = true

    private val eqFilters = Array(10) { StereoBiquad() }
    private val bassShelf = StereoBiquad()
    private val trebleShelf = StereoBiquad()
    private val xoverSubLp = StereoBiquad()
    private val xoverLowLp = StereoBiquad()
    private val xoverMidLp = StereoBiquad()
    private val reverb = StereoReverb()
    private val fftAnalyzer = FftAnalyzer(1024, 32)

    // Dynamics envelope state
    private var compEnvelope = 0.0
    private var lastGainReductionDb = 0f

    // Metering ballistic state
    private var vuEnvL = 0.0
    private var vuEnvR = 0.0
    private var peakHoldL = -60f
    private var peakHoldR = -60f
    private var peakHoldSamplesL = 0
    private var peakHoldSamplesR = 0
    private val rtaPeaks = FloatArray(32) { 0f }

    // Ring buffer for FFT
    private val fftMonoRing = FloatArray(1024)
    private var fftWritePos = 0

    // Waveform snapshot buffer
    private val waveL = FloatArray(128)
    private val waveR = FloatArray(128)
    private var wavePos = 0

    fun updateSettings(newSettings: DspSettings) {
        settings = newSettings
        configDirty = true
    }

    fun setPeakHoldSeconds(seconds: Float) {
        peakHoldDurationSec = seconds.coerceIn(0.4f, 5.0f)
    }

    fun setSampleRate(rateHz: Int) {
        if (rateHz > 8000 && abs(sampleRate - rateHz) > 1.0) {
            sampleRate = rateHz.toDouble()
            resetState()
            configDirty = true
        }
    }

    fun resetState() {
        eqFilters.forEach { it.reset() }
        bassShelf.reset()
        trebleShelf.reset()
        xoverSubLp.reset()
        xoverLowLp.reset()
        xoverMidLp.reset()
        reverb.reset()
        compEnvelope = 0.0
        vuEnvL = 0.0
        vuEnvR = 0.0
        peakHoldL = -60f
        peakHoldR = -60f
        rtaPeaks.fill(0f)
    }

    private fun syncFilterCoefficients(cfg: DspSettings) {
        for (i in 0 until 10) {
            val gain = if (cfg.eqEnabled) cfg.eqBandsDb.getOrElse(i) { 0f }.toDouble() else 0.0
            eqFilters[i].configurePeaking(sampleRate, EQ_FREQUENCIES_HZ[i].toDouble(), q = 1.41, gainDb = gain)
        }
        val bassDb = (cfg.bassBoostPercent.coerceIn(0f, 100f) / 100f) * 12.0
        bassShelf.configureLowShelf(sampleRate, 85.0, bassDb)
        trebleShelf.configureHighShelf(sampleRate, 8000.0, cfg.trebleGainDb.toDouble())

        val subHz = cfg.crossover.subLowHz.coerceIn(40f, 200f).toDouble()
        val lowMidHz = cfg.crossover.lowMidHz.coerceIn(subHz.toFloat() + 40f, 1000f).toDouble()
        val midHighHz = cfg.crossover.midHighHz.coerceIn(lowMidHz.toFloat() + 200f, 10000f).toDouble()

        xoverSubLp.configureLowPass(sampleRate, subHz, q = 0.7071)
        xoverLowLp.configureLowPass(sampleRate, lowMidHz, q = 0.7071)
        xoverMidLp.configureLowPass(sampleRate, midHighHz, q = 0.7071)
        configDirty = false
    }

    private fun dbToLinear(db: Float, muted: Boolean): Double {
        if (muted || db <= -59.5f) return 0.0
        return 10.0.pow(db / 20.0)
    }

    private fun linearToDb(linear: Double): Float {
        if (linear <= 1e-6) return -60f
        return (20.0 * ln(linear) / ln(10.0)).toFloat().coerceIn(-60f, 3f)
    }

    /**
     * Processes interleaved stereo 16-bit PCM in place and returns current MeterTelemetry.
     */
    fun processInterleavedPcm16(pcmBuffer: ShortArray, sampleCount: Int): MeterTelemetry {
        val cfg = settings
        if (configDirty) {
            syncFilterCoefficients(cfg)
        }

        val anyBandSolo = cfg.subSolo || cfg.lowSolo || cfg.midSolo || cfg.highSolo
        val subGain = dbToLinear(cfg.subGainDb, cfg.subMuted || (anyBandSolo && !cfg.subSolo))
        val lowGain = dbToLinear(cfg.lowGainDb, cfg.lowMuted || (anyBandSolo && !cfg.lowSolo))
        val midGain = dbToLinear(cfg.midGainDb, cfg.midMuted || (anyBandSolo && !cfg.midSolo))
        val highGain = dbToLinear(cfg.highGainDb, cfg.highMuted || (anyBandSolo && !cfg.highSolo))

        val leftChGain = dbToLinear(cfg.leftGainDb, cfg.leftMuted)
        val rightChGain = dbToLinear(cfg.rightGainDb, cfg.rightMuted)
        val masterGain = dbToLinear(cfg.masterGainDb, cfg.masterMuted)

        val width = if (cfg.stereoEnhancerEnabled) (cfg.stereoWidthPercent / 100.0).coerceIn(0.0, 2.0) else 1.0
        val compThreshLin = 10.0.pow(cfg.compressorThresholdDb / 20.0)
        val compRatio = cfg.compressorRatio.coerceIn(1f, 16f).toDouble()
        val attackCoeff = exp(-1.0 / (0.008 * sampleRate))
        val releaseCoeff = exp(-1.0 / (0.090 * sampleRate))
        val vuAttack = exp(-1.0 / (0.060 * sampleRate))
        val vuRelease = exp(-1.0 / (0.280 * sampleRate))
        val ceilingLin = 10.0.pow(cfg.limiterCeilingDb.coerceIn(-6f, 0f) / 20.0)

        var blockPeakL = 0.0
        var blockPeakR = 0.0
        var blockSumSqL = 0.0
        var blockSumSqR = 0.0
        var maxGainRedDb = 0f
        var clipped = false

        val frames = sampleCount / 2
        if (frames <= 0) return MeterTelemetry(sampleRateHz = sampleRate.toInt())

        val waveStride = max(1, frames / 64)

        for (f in 0 until frames) {
            val idx = f * 2
            var l = pcmBuffer[idx] / 32768.0
            var r = pcmBuffer[idx + 1] / 32768.0

            // 1. 10-Band Graphic EQ
            if (cfg.eqEnabled) {
                for (b in 0 until 10) {
                    l = eqFilters[b].processLeft(l)
                    r = eqFilters[b].processRight(r)
                }
            }

            // 2. Bass Boost & Treble Shelves
            if (cfg.bassBoostPercent > 0.5f) {
                l = bassShelf.processLeft(l)
                r = bassShelf.processRight(r)
            }
            if (abs(cfg.trebleGainDb) > 0.05f) {
                l = trebleShelf.processLeft(l)
                r = trebleShelf.processRight(r)
            }

            // 3. Complementary 4-band Crossover + Channel Faders (SUB / LOW / MID / HIGH)
            val lpSubL = xoverSubLp.processLeft(l)
            val lpSubR = xoverSubLp.processRight(r)
            val lpLowL = xoverLowLp.processLeft(l)
            val lpLowR = xoverLowLp.processRight(r)
            val lpMidL = xoverMidLp.processLeft(l)
            val lpMidR = xoverMidLp.processRight(r)

            val subL = lpSubL
            val subR = lpSubR
            val lowL = lpLowL - lpSubL
            val lowR = lpLowR - lpSubR
            val midL = lpMidL - lpLowL
            val midR = lpMidR - lpLowR
            val highL = l - lpMidL
            val highR = r - lpMidR

            l = (subL * subGain + lowL * lowGain + midL * midGain + highL * highGain) * leftChGain
            r = (subR * subGain + lowR * lowGain + midR * midGain + highR * highGain) * rightChGain

            // 4. Stereo Enhancer (M/S Matrix)
            if (cfg.stereoEnhancerEnabled && abs(width - 1.0) > 0.01) {
                val mid = (l + r) * 0.5
                val side = (l - r) * 0.5 * width
                l = mid + side
                r = mid - side
            }

            // 5. Stereo Reverb
            if (cfg.reverbEnabled && cfg.reverbMixPercent > 0.5f) {
                val revPair = reverb.process(l, r, cfg.reverbRoomSize, cfg.reverbMixPercent / 100f)
                l = revPair.first
                r = revPair.second
            }

            // 6. Dynamics Compressor
            if (cfg.compressorEnabled) {
                val det = max(abs(l), abs(r))
                compEnvelope = if (det > compEnvelope) {
                    attackCoeff * compEnvelope + (1.0 - attackCoeff) * det
                } else {
                    releaseCoeff * compEnvelope + (1.0 - releaseCoeff) * det
                }
                if (compEnvelope > compThreshLin && compEnvelope > 1e-6) {
                    val overDb = 20.0 * ln(compEnvelope / compThreshLin) / ln(10.0)
                    val targetRedDb = overDb * (1.0 - 1.0 / compRatio)
                    val compGain = 10.0.pow(-targetRedDb / 20.0)
                    l *= compGain
                    r *= compGain
                    if (-targetRedDb.toFloat() < maxGainRedDb) {
                        maxGainRedDb = -targetRedDb.toFloat()
                    }
                }
            }

            // 7. Master Bus
            l *= masterGain
            r *= masterGain

            // 8. Limiter / Soft-clip Guard
            if (cfg.limiterEnabled) {
                val peak = max(abs(l), abs(r))
                if (peak > ceilingLin) {
                    val scale = ceilingLin * tanh(peak / ceilingLin) / peak
                    l *= scale
                    r *= scale
                }
            } else if (abs(l) >= 0.995 || abs(r) >= 0.995) {
                clipped = true
            }

            val outL = l.coerceIn(-1.0, 1.0)
            val outR = r.coerceIn(-1.0, 1.0)

            pcmBuffer[idx] = (outL * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            pcmBuffer[idx + 1] = (outR * 32767.0).toInt().coerceIn(-32768, 32767).toShort()

            // Metering accumulation
            val absL = abs(outL)
            val absR = abs(outR)
            if (absL > blockPeakL) blockPeakL = absL
            if (absR > blockPeakR) blockPeakR = absR
            blockSumSqL += outL * outL
            blockSumSqR += outR * outR

            vuEnvL = if (absL > vuEnvL) vuAttack * vuEnvL + (1.0 - vuAttack) * absL else vuRelease * vuEnvL + (1.0 - vuRelease) * absL
            vuEnvR = if (absR > vuEnvR) vuAttack * vuEnvR + (1.0 - vuAttack) * absR else vuRelease * vuEnvR + (1.0 - vuRelease) * absR

            fftMonoRing[fftWritePos] = ((outL + outR) * 0.5).toFloat()
            fftWritePos = (fftWritePos + 1) % fftMonoRing.size

            if (f % waveStride == 0) {
                waveL[wavePos] = outL.toFloat()
                waveR[wavePos] = outR.toFloat()
                wavePos = (wavePos + 1) % waveL.size
            }
        }

        lastGainReductionDb = maxGainRedDb

        val rmsL = sqrt(blockSumSqL / frames)
        val rmsR = sqrt(blockSumSqR / frames)
        val peakLDb = linearToDb(blockPeakL)
        val peakRDb = linearToDb(blockPeakR)

        val holdLimitSamples = (peakHoldDurationSec * sampleRate).toInt()
        if (peakLDb >= peakHoldL) {
            peakHoldL = peakLDb
            peakHoldSamplesL = 0
        } else {
            peakHoldSamplesL += frames
            if (peakHoldSamplesL > holdLimitSamples) {
                peakHoldL = max(peakLDb, peakHoldL - 1.2f)
            }
        }

        if (peakRDb >= peakHoldR) {
            peakHoldR = peakRDb
            peakHoldSamplesR = 0
        } else {
            peakHoldSamplesR += frames
            if (peakHoldSamplesR > holdLimitSamples) {
                peakHoldR = max(peakRDb, peakHoldR - 1.2f)
            }
        }

        // Assemble ordered FFT window
        val orderedMono = FloatArray(1024)
        for (i in 0 until 1024) {
            orderedMono[i] = fftMonoRing[(fftWritePos + i) % 1024]
        }
        val rta = fftAnalyzer.computeRtaBands(orderedMono, sampleRate.toInt())
        for (i in 0 until 32) {
            if (rta[i] >= rtaPeaks[i]) {
                rtaPeaks[i] = rta[i]
            } else {
                rtaPeaks[i] = max(rta[i], rtaPeaks[i] - 0.018f)
            }
        }

        // Assemble ordered waveform
        val orderedWaveL = ArrayList<Float>(128)
        val orderedWaveR = ArrayList<Float>(128)
        for (i in 0 until 128) {
            val p = (wavePos + i) % 128
            orderedWaveL.add(waveL[p])
            orderedWaveR.add(waveR[p])
        }

        return MeterTelemetry(
            vuLeftDb = linearToDb(vuEnvL * 1.35),
            vuRightDb = linearToDb(vuEnvR * 1.35),
            peakLeftDb = peakLDb,
            peakRightDb = peakRDb,
            peakHoldLeftDb = peakHoldL,
            peakHoldRightDb = peakHoldR,
            rmsLeftDb = linearToDb(rmsL),
            rmsRightDb = linearToDb(rmsR),
            gainReductionDb = lastGainReductionDb,
            isClipping = clipped || peakLDb >= -0.1f || peakRDb >= -0.1f,
            rtaBands = rta,
            rtaPeaks = rtaPeaks.toList(),
            waveformLeft = orderedWaveL,
            waveformRight = orderedWaveR,
            sampleRateHz = sampleRate.toInt(),
            isSignalActive = true
        )
    }
}
