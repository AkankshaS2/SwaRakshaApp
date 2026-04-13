package com.swaraksha

import com.swaraksha.audio.MFCCProcessor
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class MFCCProcessorTest {

    private lateinit var processor: MFCCProcessor
    private val numMfcc = 40
    private val numFrames = 100

    @Before
    fun setUp() {
        processor = MFCCProcessor()
    }

    @Test
    fun `output has correct size for silent audio`() {
        val silence = ShortArray(16000) { 0 }
        val result = processor.process(silence)
        assertEquals(numMfcc * numFrames, result.size)
    }

    @Test
    fun `output has correct size for random audio`() {
        val random = ShortArray(16000) { (Math.random() * Short.MAX_VALUE).toInt().toShort() }
        val result = processor.process(random)
        assertEquals(numMfcc * numFrames, result.size)
    }

    @Test
    fun `no NaN or Inf values in output`() {
        val audio = ShortArray(16000) { (Math.random() * Short.MAX_VALUE).toInt().toShort() }
        val result = processor.process(audio)
        result.forEach { value ->
            assertFalse("NaN found in MFCC output", value.isNaN())
            assertFalse("Infinite value found in MFCC output", value.isInfinite())
        }
    }

    @Test
    fun `silence produces valid non-null output`() {
        val silence = ShortArray(16000) { 0 }
        val result = processor.process(silence)
        assertNotNull(result)
        assertEquals(numMfcc * numFrames, result.size)
    }

    @Test
    fun `process handles short audio without crash`() {
        val shortAudio = ShortArray(1000) { 100 }
        val result = processor.process(shortAudio)
        assertEquals(numMfcc * numFrames, result.size)
    }
}
