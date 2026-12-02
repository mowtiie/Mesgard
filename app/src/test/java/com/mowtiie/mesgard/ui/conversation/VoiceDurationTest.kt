package com.mowtiie.mesgard.ui.conversation

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceDurationTest {
    @Test
    fun `less than a second shows zero`() = assertEquals("0:00", formatDuration(999))

    @Test
    fun `seconds are padded to two digits`() = assertEquals("0:07", formatDuration(7_400))

    @Test
    fun `a minute rolls over`() = assertEquals("1:00", formatDuration(60_000))

    @Test
    fun `the maximum length is five minutes`() = assertEquals("5:00", formatDuration(300_000))

    @Test
    fun `a negative duration shows zero`() = assertEquals("0:00", formatDuration(-5))
}
