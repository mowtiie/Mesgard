package com.mowtiie.mesgard.data.local

private const val SEPARATOR = ","

internal fun List<Int>.toStoredWaveform(): String = joinToString(SEPARATOR)

internal fun String.toWaveform(): List<Int> = split(SEPARATOR).mapNotNull { it.toIntOrNull() }
