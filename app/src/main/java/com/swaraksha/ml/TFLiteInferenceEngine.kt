package com.swaraksha.ml

import android.content.Context
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * TFLiteInferenceEngine
 *
 * Loads and runs the SwaRaksha TFLite binary classification model on-device.
 *
 * Input  : MFCC features [1, 40, 100]
 * Output : [safe_prob, danger_prob]
 *
 * No internet connection required — fully offline inference.
 */
class TFLiteInferenceEngine(private val context: Context) {

    companion object {
        private const val TAG = "TFLiteInferenceEngine"
        private const val MODEL_FILE = "swaraksha_model.tflite"
        private const val NUM_MFCC = 40
        private const val NUM_FRAMES = 100
        private const val NUM_CLASSES = 2  // 0 = Safe, 1 = Danger
    }

    private var interpreter: Interpreter? = null

    /**
     * Initialize the TFLite interpreter by loading the model from assets.
     */
    fun initialize(): Boolean {
        return try {
            val model = loadModelFile()
            val options = Interpreter.Options().apply {
                numThreads = 2
            }
            interpreter = Interpreter(model, options)
            Log.d(TAG, "TFLite model loaded successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load TFLite model: ${e.message}")
            false
        }
    }

    /**
     * Run inference on pre-processed MFCC features.
     *
     * @param mfccFeatures FloatArray of shape [NUM_MFCC * NUM_FRAMES]
     * @return InferenceResult with safe/danger probabilities
     */
    fun runInference(mfccFeatures: FloatArray): InferenceResult {
        val interpreter = this.interpreter
            ?: return InferenceResult(safeProb = 1.0f, dangerProb = 0.0f, isValid = false)

        // Build input buffer: shape [1, NUM_MFCC, NUM_FRAMES]
        val inputBuffer = ByteBuffer.allocateDirect(4 * NUM_MFCC * NUM_FRAMES)
            .order(ByteOrder.nativeOrder())

        mfccFeatures.forEach { value -> inputBuffer.putFloat(value) }
        inputBuffer.rewind()

        // Prepare output buffer: shape [1, NUM_CLASSES]
        val outputBuffer = Array(1) { FloatArray(NUM_CLASSES) }

        return try {
            interpreter.run(inputBuffer, outputBuffer)
            val safeProb = outputBuffer[0][0]
            val dangerProb = outputBuffer[0][1]
            Log.d(TAG, "Inference: safe=$safeProb, danger=$dangerProb")
            InferenceResult(safeProb = safeProb, dangerProb = dangerProb, isValid = true)
        } catch (e: Exception) {
            Log.e(TAG, "Inference failed: ${e.message}")
            InferenceResult(safeProb = 1.0f, dangerProb = 0.0f, isValid = false)
        }
    }

    /**
     * Release interpreter resources.
     */
    fun close() {
        interpreter?.close()
        interpreter = null
        Log.d(TAG, "TFLite interpreter released")
    }

    private fun loadModelFile(): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(MODEL_FILE)
        val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        val startOffset = assetFileDescriptor.startOffset
        val declaredLength = assetFileDescriptor.declaredLength
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
    }
}

/**
 * Result from a single TFLite inference pass.
 */
data class InferenceResult(
    val safeProb: Float,
    val dangerProb: Float,
    val isValid: Boolean
) {
    val isDanger: Boolean get() = isValid && dangerProb > safeProb
}
