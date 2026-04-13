package com.swaraksha.ml

import android.util.Log

/**
 * DecisionEngine
 *
 * Applies multiple safeguards to minimize false positives before triggering alerts.
 *
 * Safeguards:
 *   1. Confidence threshold  — danger probability must exceed [confidenceThreshold]
 *   2. Consecutive detections — danger must be detected [requiredConsecutive] times in a row
 *   3. Cooldown period       — minimum time between successive alerts
 */
class DecisionEngine(
    private val confidenceThreshold: Float = 0.80f,
    private val requiredConsecutive: Int = 3,
    private val cooldownMillis: Long = 60_000L  // 60 seconds
) {
    companion object {
        private const val TAG = "DecisionEngine"
    }

    private var consecutiveDetections = 0
    private var lastAlertTimestamp = 0L

    /**
     * Evaluate an inference result and decide whether to trigger an alert.
     *
     * @param result Latest [InferenceResult] from [TFLiteInferenceEngine]
     * @return [DecisionResult] indicating whether an alert should be triggered
     */
    fun evaluate(result: InferenceResult): DecisionResult {
        if (!result.isValid) {
            resetConsecutive()
            return DecisionResult.NoThreat
        }

        val dangerProb = result.dangerProb
        Log.d(TAG, "Evaluating: dangerProb=$dangerProb, consecutive=$consecutiveDetections")

        if (dangerProb < confidenceThreshold) {
            resetConsecutive()
            return DecisionResult.NoThreat
        }

        consecutiveDetections++
        Log.d(TAG, "Danger detected ($consecutiveDetections/$requiredConsecutive)")

        if (consecutiveDetections < requiredConsecutive) {
            return DecisionResult.Building(consecutiveDetections, requiredConsecutive, dangerProb)
        }

        // Check cooldown
        val now = System.currentTimeMillis()
        if (now - lastAlertTimestamp < cooldownMillis) {
            val remainingCooldown = cooldownMillis - (now - lastAlertTimestamp)
            Log.d(TAG, "In cooldown, ${remainingCooldown}ms remaining")
            resetConsecutive()
            return DecisionResult.CooldownActive(remainingCooldown)
        }

        // All checks passed — trigger alert
        lastAlertTimestamp = now
        resetConsecutive()
        Log.w(TAG, "🚨 DANGER CONFIRMED — Alert triggered! dangerProb=$dangerProb")
        return DecisionResult.AlertTriggered(dangerProb)
    }

    /**
     * Manually reset state (e.g., when user cancels an alert countdown).
     */
    fun reset() {
        resetConsecutive()
        lastAlertTimestamp = 0L
    }

    private fun resetConsecutive() {
        consecutiveDetections = 0
    }
}

/**
 * Sealed class representing possible outcomes from the DecisionEngine.
 */
sealed class DecisionResult {
    /** No threat detected. */
    object NoThreat : DecisionResult()

    /** Danger building up — not enough consecutive detections yet. */
    data class Building(
        val current: Int,
        val required: Int,
        val confidence: Float
    ) : DecisionResult()

    /** Alert was triggered — danger confirmed. */
    data class AlertTriggered(val confidence: Float) : DecisionResult()

    /** Alert suppressed due to cooldown. */
    data class CooldownActive(val remainingMillis: Long) : DecisionResult()
}
