package com.swaraksha.audio

import android.util.Log
import kotlin.math.*

/**
 * MFCCProcessor
 *
 * Converts raw PCM audio into Mel-Frequency Cepstral Coefficients (MFCC).
 *
 * Pipeline:
 *   Audio → Framing → FFT → Mel Filter Bank → Log → DCT → MFCC
 *
 * Output shape: [1, NUM_MFCC, NUM_FRAMES] = [1, 40, 100]
 */
class MFCCProcessor(
    private val sampleRate: Int = AudioCaptureModule.SAMPLE_RATE,
    private val numMfcc: Int = 40,
    private val numMelFilters: Int = 40,
    private val fftSize: Int = 512,
    private val hopLength: Int = 160,   // 10ms hop at 16kHz
    private val frameLength: Int = 400, // 25ms frame at 16kHz
    private val numFrames: Int = 100
) {

    companion object {
        private const val TAG = "MFCCProcessor"
        private const val MIN_FREQ = 0.0
        private const val MAX_FREQ = 8000.0
    }

    /**
     * Process raw audio samples and return MFCC feature array.
     * @param audioData Raw PCM 16-bit samples
     * @return FloatArray of shape [1 * numMfcc * numFrames]
     */
    fun process(audioData: ShortArray): FloatArray {
        // 1. Normalize audio to [-1.0, 1.0]
        val normalized = normalize(audioData)

        // 2. Pre-emphasis filter
        val preEmphasized = preEmphasis(normalized)

        // 3. Frame the signal
        val frames = frameSignal(preEmphasized)

        // 4. Apply Hamming window
        val windowed = applyHammingWindow(frames)

        // 5. Compute power spectrum via FFT
        val powerSpectrum = computePowerSpectrum(windowed)

        // 6. Apply Mel filter bank
        val melFeatures = applyMelFilterBank(powerSpectrum)

        // 7. Log compression
        val logMel = logCompress(melFeatures)

        // 8. DCT to get MFCCs
        val mfcc = computeDCT(logMel)

        // 9. Flatten to [1, numMfcc, numFrames] shape
        return flattenMFCC(mfcc)
    }

    private fun normalize(audio: ShortArray): FloatArray {
        val maxVal = audio.maxOrNull()?.toFloat()?.coerceAtLeast(1f) ?: 1f
        return FloatArray(audio.size) { i -> audio[i] / 32768.0f }
    }

    private fun preEmphasis(signal: FloatArray, coeff: Float = 0.97f): FloatArray {
        val result = FloatArray(signal.size)
        result[0] = signal[0]
        for (i in 1 until signal.size) {
            result[i] = signal[i] - coeff * signal[i - 1]
        }
        return result
    }

    private fun frameSignal(signal: FloatArray): Array<FloatArray> {
        val frames = mutableListOf<FloatArray>()
        var start = 0
        while (frames.size < numFrames) {
            val frame = FloatArray(frameLength)
            for (i in 0 until frameLength) {
                frame[i] = if (start + i < signal.size) signal[start + i] else 0f
            }
            frames.add(frame)
            start += hopLength
        }
        return frames.toTypedArray()
    }

    private fun applyHammingWindow(frames: Array<FloatArray>): Array<FloatArray> {
        val window = FloatArray(frameLength) { i ->
            (0.54 - 0.46 * cos(2 * PI * i / (frameLength - 1))).toFloat()
        }
        return frames.map { frame ->
            FloatArray(frameLength) { i -> frame[i] * window[i] }
        }.toTypedArray()
    }

    private fun computePowerSpectrum(frames: Array<FloatArray>): Array<FloatArray> {
        return frames.map { frame ->
            val paddedSize = fftSize
            val padded = FloatArray(paddedSize).also { arr ->
                frame.copyInto(arr, 0, 0, minOf(frame.size, paddedSize))
            }
            val (real, imag) = fft(padded)
            val halfSize = paddedSize / 2 + 1
            FloatArray(halfSize) { i ->
                (real[i] * real[i] + imag[i] * imag[i]) / paddedSize
            }
        }.toTypedArray()
    }

    private fun applyMelFilterBank(powerSpectrum: Array<FloatArray>): Array<FloatArray> {
        val halfFftSize = fftSize / 2 + 1
        val filterBank = createMelFilterBank(halfFftSize)
        return powerSpectrum.map { spectrum ->
            FloatArray(numMelFilters) { m ->
                var sum = 0f
                for (k in spectrum.indices) {
                    sum += filterBank[m][k] * spectrum[k]
                }
                sum
            }
        }.toTypedArray()
    }

    private fun createMelFilterBank(numFreqBins: Int): Array<FloatArray> {
        fun hzToMel(hz: Double) = 2595.0 * log10(1.0 + hz / 700.0)
        fun melToHz(mel: Double) = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

        val minMel = hzToMel(MIN_FREQ)
        val maxMel = hzToMel(MAX_FREQ)
        val melPoints = DoubleArray(numMelFilters + 2) { i ->
            minMel + i * (maxMel - minMel) / (numMelFilters + 1)
        }
        val hzPoints = DoubleArray(numMelFilters + 2) { i -> melToHz(melPoints[i]) }
        val binPoints = IntArray(numMelFilters + 2) { i ->
            ((fftSize + 1) * hzPoints[i] / sampleRate).toInt()
        }

        return Array(numMelFilters) { m ->
            FloatArray(numFreqBins) { k ->
                when {
                    k < binPoints[m] -> 0f
                    k <= binPoints[m + 1] ->
                        (k - binPoints[m]).toFloat() / (binPoints[m + 1] - binPoints[m]).toFloat().coerceAtLeast(1f)
                    k <= binPoints[m + 2] ->
                        (binPoints[m + 2] - k).toFloat() / (binPoints[m + 2] - binPoints[m + 1]).toFloat().coerceAtLeast(1f)
                    else -> 0f
                }
            }
        }
    }

    private fun logCompress(melFeatures: Array<FloatArray>): Array<FloatArray> {
        return melFeatures.map { frame ->
            FloatArray(frame.size) { i -> ln(frame[i].coerceAtLeast(1e-10f)) }
        }.toTypedArray()
    }

    private fun computeDCT(logMel: Array<FloatArray>): Array<FloatArray> {
        val N = numMelFilters
        return logMel.map { frame ->
            FloatArray(numMfcc) { n ->
                var sum = 0.0
                for (m in 0 until N) {
                    sum += frame[m] * cos(PI * n * (2 * m + 1) / (2 * N))
                }
                (sum * sqrt(2.0 / N)).toFloat()
            }
        }.toTypedArray()
    }

    private fun flattenMFCC(mfcc: Array<FloatArray>): FloatArray {
        // Transpose to [numMfcc, numFrames] and flatten
        val result = FloatArray(numMfcc * numFrames)
        for (m in 0 until numMfcc) {
            for (t in 0 until numFrames.coerceAtMost(mfcc.size)) {
                result[m * numFrames + t] = if (t < mfcc.size) mfcc[t][m] else 0f
            }
        }
        return result
    }

    /** Cooley-Tukey radix-2 FFT */
    private fun fft(signal: FloatArray): Pair<FloatArray, FloatArray> {
        val n = signal.size
        val real = signal.copyOf()
        val imag = FloatArray(n)

        var len = 2
        while (len <= n) {
            val wRe = cos(2 * PI / len).toFloat()
            val wIm = (-sin(2 * PI / len)).toFloat()
            var i = 0
            while (i < n) {
                var uRe = 1f; var uIm = 0f
                for (j in 0 until len / 2) {
                    val tRe = uRe * real[i + j + len / 2] - uIm * imag[i + j + len / 2]
                    val tIm = uRe * imag[i + j + len / 2] + uIm * real[i + j + len / 2]
                    real[i + j + len / 2] = real[i + j] - tRe
                    imag[i + j + len / 2] = imag[i + j] - tIm
                    real[i + j] += tRe
                    imag[i + j] += tIm
                    val newURe = uRe * wRe - uIm * wIm
                    uIm = uRe * wIm + uIm * wRe
                    uRe = newURe
                }
                i += len
            }
            len *= 2
        }
        return Pair(real, imag)
    }
}
