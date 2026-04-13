package com.swaraksha.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * AudioCaptureModule
 *
 * Continuously captures real-time audio using Android's AudioRecord API.
 * Configuration:
 *   - Sample Rate : 16,000 Hz
 *   - Channel     : Mono
 *   - Encoding    : PCM 16-bit
 *   - Chunk size  : ~1 second of audio
 */
class AudioCaptureModule(
    private val onChunkReady: (ShortArray) -> Unit
) {
    companion object {
        private const val TAG = "AudioCaptureModule"
        const val SAMPLE_RATE = 16000       // 16 kHz
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        const val CHUNK_DURATION_SECONDS = 1
        val CHUNK_SIZE = SAMPLE_RATE * CHUNK_DURATION_SECONDS  // 16000 samples/sec
    }

    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    /**
     * Start continuous audio capture.
     * Each 1-second audio chunk is delivered via [onChunkReady].
     */
    fun start() {
        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        val bufferSize = maxOf(minBufferSize, CHUNK_SIZE * 2)

        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            bufferSize
        )

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            return
        }

        audioRecord?.startRecording()
        Log.d(TAG, "Audio capture started")

        captureJob = scope.launch {
            val buffer = ShortArray(CHUNK_SIZE)
            while (isActive) {
                val read = audioRecord?.read(buffer, 0, CHUNK_SIZE) ?: 0
                if (read > 0) {
                    onChunkReady(buffer.copyOf(read))
                }
            }
        }
    }

    /**
     * Stop audio capture and release resources.
     */
    fun stop() {
        captureJob?.cancel()
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        Log.d(TAG, "Audio capture stopped")
    }

    fun isRecording(): Boolean = audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING
}
