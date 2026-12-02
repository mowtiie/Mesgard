package com.mowtiie.mesgard.domain.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaveformReducerTest {
    @Test
    fun `silence is level zero and the loudest sound is the maximum level`() {
        assertEquals(0, amplitudeToLevel(0))
        assertEquals(WAVEFORM_MAX_LEVEL, amplitudeToLevel(MAX_AMPLITUDE))
    }

    @Test
    fun `an amplitude out of range is limited to the range`() {
        assertEquals(0, amplitudeToLevel(-1))
        assertEquals(WAVEFORM_MAX_LEVEL, amplitudeToLevel(MAX_AMPLITUDE * 2))
    }

    @Test
    fun `quiet sound is lifted so that it stays visible`() {
        val quarter = amplitudeToLevel(MAX_AMPLITUDE / 4)

        assertTrue("A quarter of the amplitude is $quarter", quarter > WAVEFORM_MAX_LEVEL / 4)
    }

    @Test
    fun `fewer samples than the waveform size keep one level each`() {
        val levels = reduceToWaveform(listOf(0, MAX_AMPLITUDE, 0))

        assertEquals(listOf(0, WAVEFORM_MAX_LEVEL, 0), levels)
    }

    @Test
    fun `no samples give an empty waveform`() {
        assertTrue(reduceToWaveform(emptyList()).isEmpty())
    }

    @Test
    fun `more samples than the waveform size are reduced to the waveform size`() {
        val levels = reduceToWaveform(List(WAVEFORM_SAMPLE_COUNT * 10) { 1_000 })

        assertEquals(WAVEFORM_SAMPLE_COUNT, levels.size)
    }

    @Test
    fun `each level is the loudest of its share of the samples`() {
        val samples = List(WAVEFORM_SAMPLE_COUNT * 2) { index -> if (index == 1) MAX_AMPLITUDE else 0 }

        val levels = reduceToWaveform(samples)

        assertEquals(WAVEFORM_MAX_LEVEL, levels.first())
        assertEquals(0, levels[1])
    }

    @Test
    fun `every level stays within the range the server accepts`() {
        val levels = reduceToWaveform(List(1_000) { it * 100 })

        assertTrue(levels.all { it in 0..WAVEFORM_MAX_LEVEL })
    }
}
