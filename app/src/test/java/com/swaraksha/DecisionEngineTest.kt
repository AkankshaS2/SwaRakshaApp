package com.swaraksha

import com.swaraksha.ml.DecisionEngine
import com.swaraksha.ml.DecisionResult
import com.swaraksha.ml.InferenceResult
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DecisionEngineTest {

    private lateinit var engine: DecisionEngine

    @Before
    fun setUp() {
        engine = DecisionEngine(
            confidenceThreshold = 0.80f,
            requiredConsecutive = 3,
            cooldownMillis = 60_000L
        )
    }

    @Test
    fun `no threat when danger probability below threshold`() {
        val result = InferenceResult(safeProb = 0.9f, dangerProb = 0.1f, isValid = true)
        val decision = engine.evaluate(result)
        assertTrue(decision is DecisionResult.NoThreat)
    }

    @Test
    fun `building state when below required consecutive count`() {
        val result = InferenceResult(safeProb = 0.1f, dangerProb = 0.95f, isValid = true)

        val d1 = engine.evaluate(result)
        assertTrue("Expected Building", d1 is DecisionResult.Building)
        assertEquals(1, (d1 as DecisionResult.Building).current)

        val d2 = engine.evaluate(result)
        assertTrue("Expected Building", d2 is DecisionResult.Building)
        assertEquals(2, (d2 as DecisionResult.Building).current)
    }

    @Test
    fun `alert triggered after required consecutive detections`() {
        val result = InferenceResult(safeProb = 0.05f, dangerProb = 0.95f, isValid = true)

        engine.evaluate(result) // 1
        engine.evaluate(result) // 2
        val decision = engine.evaluate(result) // 3 -> trigger

        assertTrue("Expected AlertTriggered", decision is DecisionResult.AlertTriggered)
    }

    @Test
    fun `consecutive counter resets after safe detection`() {
        val danger = InferenceResult(safeProb = 0.1f, dangerProb = 0.95f, isValid = true)
        val safe = InferenceResult(safeProb = 0.95f, dangerProb = 0.05f, isValid = true)

        engine.evaluate(danger) // 1
        engine.evaluate(danger) // 2
        engine.evaluate(safe)   // reset
        val d = engine.evaluate(danger) // back to 1 → Building

        assertTrue("Expected Building after reset", d is DecisionResult.Building)
        assertEquals(1, (d as DecisionResult.Building).current)
    }

    @Test
    fun `invalid inference result returns no threat`() {
        val invalid = InferenceResult(safeProb = 0f, dangerProb = 0f, isValid = false)
        val decision = engine.evaluate(invalid)
        assertTrue(decision is DecisionResult.NoThreat)
    }

    @Test
    fun `cooldown active after alert triggered`() {
        val danger = InferenceResult(safeProb = 0.05f, dangerProb = 0.95f, isValid = true)

        // Trigger first alert
        repeat(3) { engine.evaluate(danger) }

        // Try triggering again immediately
        repeat(3) { engine.evaluate(danger) }
        val decision = engine.evaluate(danger)

        // Should be in cooldown or building (not another alert)
        assertFalse("Should not fire second alert immediately", decision is DecisionResult.AlertTriggered)
    }
}
