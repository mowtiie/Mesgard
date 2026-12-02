package com.mowtiie.mesgard.domain.voice

import kotlin.math.roundToInt
import kotlin.math.sqrt

internal const val MAX_AMPLITUDE = 32_767

/** The square root keeps quiet speech visible next to loud speech. */
internal fun amplitudeToLevel(amplitude: Int): Int {
    val ratio = amplitude.coerceIn(0, MAX_AMPLITUDE).toDouble() / MAX_AMPLITUDE
    return (sqrt(ratio) * WAVEFORM_MAX_LEVEL).roundToInt()
}

/** Reduces the loudness samples to at most [WAVEFORM_SAMPLE_COUNT] levels, each the loudest of its share. */
internal fun reduceToWaveform(amplitudes: List<Int>): List<Int> {
    if (amplitudes.size <= WAVEFORM_SAMPLE_COUNT) return amplitudes.map(::amplitudeToLevel)
    return (0 until WAVEFORM_SAMPLE_COUNT).map { index ->
        val start = index * amplitudes.size / WAVEFORM_SAMPLE_COUNT
        val end = (index + 1) * amplitudes.size / WAVEFORM_SAMPLE_COUNT
        amplitudeToLevel(amplitudes.subList(start, end).max())
    }
}
