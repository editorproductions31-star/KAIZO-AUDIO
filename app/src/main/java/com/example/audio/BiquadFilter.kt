package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Stereo biquad filter implementing RBJ Audio EQ Cookbook coefficients
 * for peaking EQ, low/high shelves, and 2nd-order crossover filtering.
 */
class StereoBiquad {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    private var x1L = 0.0
    private var x2L = 0.0
    private var y1L = 0.0
    private var y2L = 0.0

    private var x1R = 0.0
    private var x2R = 0.0
    private var y1R = 0.0
    private var y2R = 0.0

    fun reset() {
        x1L = 0.0; x2L = 0.0; y1L = 0.0; y2L = 0.0
        x1R = 0.0; x2R = 0.0; y1R = 0.0; y2R = 0.0
    }

    fun configurePeaking(sampleRate: Double, freqHz: Double, q: Double, gainDb: Double) {
        val safeFreq = freqHz.coerceIn(18.0, sampleRate * 0.45)
        if (kotlin.math.abs(gainDb) < 0.02) {
            b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * safeFreq / sampleRate
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / (2.0 * q)

        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cs) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cs) / a0
        a2 = (1.0 - alpha / a) / a0
    }

    fun configureLowShelf(sampleRate: Double, freqHz: Double, gainDb: Double, slope: Double = 0.9) {
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
        if (kotlin.math.abs(gainDb) < 0.02) {
            b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * safeFreq / sampleRate
        val sn = sin(omega)
        val cs = cos(omega)
        val beta = sqrt((a * a + 1.0) / slope - (a - 1.0) * (a - 1.0)).coerceAtLeast(0.01)

        val a0 = (a + 1.0) + (a - 1.0) * cs + beta * sn
        b0 = (a * ((a + 1.0) - (a - 1.0) * cs + beta * sn)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cs)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cs - beta * sn)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cs)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cs - beta * sn) / a0
    }

    fun configureHighShelf(sampleRate: Double, freqHz: Double, gainDb: Double, slope: Double = 0.9) {
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
        if (kotlin.math.abs(gainDb) < 0.02) {
            b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val omega = 2.0 * PI * safeFreq / sampleRate
        val sn = sin(omega)
        val cs = cos(omega)
        val beta = sqrt((a * a + 1.0) / slope - (a - 1.0) * (a - 1.0)).coerceAtLeast(0.01)

        val a0 = (a + 1.0) - (a - 1.0) * cs + beta * sn
        b0 = (a * ((a + 1.0) + (a - 1.0) * cs + beta * sn)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cs)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cs - beta * sn)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cs)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cs - beta * sn) / a0
    }

    fun configureLowPass(sampleRate: Double, freqHz: Double, q: Double = 0.7071) {
        val safeFreq = freqHz.coerceIn(20.0, sampleRate * 0.45)
        val omega = 2.0 * PI * safeFreq / sampleRate
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / (2.0 * q)

        val a0 = 1.0 + alpha
        b0 = ((1.0 - cs) / 2.0) / a0
        b1 = (1.0 - cs) / a0
        b2 = ((1.0 - cs) / 2.0) / a0
        a1 = (-2.0 * cs) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun processLeft(input: Double): Double {
        val out = b0 * input + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
        x2L = x1L
        x1L = input
        y2L = y1L
        y1L = out
        return out
    }

    fun processRight(input: Double): Double {
        val out = b0 * input + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
        x2R = x1R
        x1R = input
        y2R = y1R
        y1R = out
        return out
    }
}

/**
 * In-place Radix-2 Cooley-Tukey FFT for real-time 32-band logarithmic RTA spectrum analysis.
 */
class FftAnalyzer(val fftSize: Int = 1024, val bandCount: Int = 32) {
    private val real = DoubleArray(fftSize)
    private val imag = DoubleArray(fftSize)
    private val hann = DoubleArray(fftSize) { i ->
        0.5 * (1.0 - cos(2.0 * PI * i / (fftSize - 1)))
    }
    private val cosTable = DoubleArray(fftSize / 2) { i -> cos(-2.0 * PI * i / fftSize) }
    private val sinTable = DoubleArray(fftSize / 2) { i -> sin(-2.0 * PI * i / fftSize) }
    private val bandsOut = FloatArray(bandCount)

    fun computeRtaBands(monoSamples: FloatArray, sampleRateHz: Int): List<Float> {
        val count = min(monoSamples.size, fftSize)
        for (i in 0 until fftSize) {
            real[i] = if (i < count) monoSamples[i] * hann[i] else 0.0
            imag[i] = 0.0
        }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until fftSize) {
            var bit = fftSize shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        // Butterfly stages
        var len = 2
        while (len <= fftSize) {
            val halfLen = len shr 1
            val step = fftSize / len
            var i = 0
            while (i < fftSize) {
                var k = 0
                var tableIdx = 0
                while (k < halfLen) {
                    val c = cosTable[tableIdx]
                    val s = sinTable[tableIdx]
                    val idx1 = i + k
                    val idx2 = idx1 + halfLen
                    val tReal = real[idx2] * c - imag[idx2] * s
                    val tImag = real[idx2] * s + imag[idx2] * c
                    real[idx2] = real[idx1] - tReal
                    imag[idx2] = imag[idx1] - tImag
                    real[idx1] += tReal
                    imag[idx1] += tImag
                    k++
                    tableIdx += step
                }
                i += len
            }
            len = len shl 1
        }

        val minFreq = 30.0
        val maxFreq = min(18000.0, sampleRateHz * 0.45)
        val halfBins = fftSize / 2
        val binHz = sampleRateHz.toDouble() / fftSize

        for (b in 0 until bandCount) {
            val fLow = minFreq * (maxFreq / minFreq).pow(b.toDouble() / bandCount)
            val fHigh = minFreq * (maxFreq / minFreq).pow((b + 1).toDouble() / bandCount)
            val binStart = max(1, (fLow / binHz).toInt())
            val binEnd = min(halfBins - 1, max(binStart, (fHigh / binHz).toInt()))

            var peakMag = 0.0
            for (bin in binStart..binEnd) {
                val mag = hypot(real[bin], imag[bin]) / (fftSize * 0.25)
                if (mag > peakMag) peakMag = mag
            }
            val db = if (peakMag > 1e-6) 20.0 * ln(peakMag) / ln(10.0) else -72.0
            val normalized = ((db + 64.0) / 64.0).toFloat().coerceIn(0f, 1f)
            bandsOut[b] = normalized
        }

        return bandsOut.toList()
    }
}
