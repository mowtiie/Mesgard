package com.mowtiie.mesgard.data.voice

import com.mowtiie.mesgard.data.attachment.AttachmentVault
import com.mowtiie.mesgard.domain.voice.PlaybackSpeed
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import javax.inject.Provider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultVoicePlayerTest {
    private val engines = mutableListOf<FakePlaybackEngine>()
    private val focus = FakeFocus()
    private val monitor = FakeUnplugMonitor()
    private val vault = mockk<AttachmentVault> { every { readPlain(any()) } returns byteArrayOf(1, 2, 3) }

    @Test
    fun `playing a voice message loads it and starts at normal speed`() = runTest {
        val player = player()

        player.play("a1", "/files/a1")

        val state = player.state.value
        assertEquals("a1", state.attachmentId)
        assertTrue(state.isPlaying)
        assertEquals(PlaybackSpeed.NORMAL.factor, engines.single().startedAt)
        assertTrue(focus.isHeld)
        assertTrue(monitor.isWatching)
    }

    @Test
    fun `the position follows the engine while it plays`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        engines.single().position = POSITION_MS
        advanceTimeBy(POSITION_INTERVAL_MS + 1)

        assertEquals(POSITION_MS, player.state.value.positionMs)
    }

    @Test
    fun `pausing keeps the position and gives the focus back`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")
        engines.single().position = POSITION_MS

        player.pause()

        val state = player.state.value
        assertFalse(state.isPlaying)
        assertEquals(POSITION_MS, state.positionMs)
        assertFalse(focus.isHeld)
        assertFalse(monitor.isWatching)
    }

    @Test
    fun `playing the loaded voice message again continues it without loading it again`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")
        player.pause()

        player.play("a1", "/files/a1")

        assertEquals(1, engines.size)
        assertTrue(player.state.value.isPlaying)
    }

    @Test
    fun `playing another voice message stops the first one`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        player.play("a2", "/files/a2")

        assertTrue(engines.first().isReleased)
        assertEquals("a2", player.state.value.attachmentId)
        assertTrue(player.state.value.isPlaying)
    }

    @Test
    fun `reaching the end stops at the start so that it can be played again`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        engines.single().complete()

        val state = player.state.value
        assertFalse(state.isPlaying)
        assertEquals(0L, state.positionMs)
        assertEquals(0L, engines.single().position)
        assertFalse(focus.isHeld)
    }

    @Test
    fun `seeking moves the position`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        player.seekTo(POSITION_MS)

        assertEquals(POSITION_MS, player.state.value.positionMs)
        assertEquals(POSITION_MS, engines.single().position)
    }

    @Test
    fun `the speed cycles through the three speeds and applies while playing`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        player.cycleSpeed()
        assertEquals(PlaybackSpeed.FAST, player.state.value.speed)
        assertEquals(PlaybackSpeed.FAST.factor, engines.single().speed)

        player.cycleSpeed()
        player.cycleSpeed()
        assertEquals(PlaybackSpeed.NORMAL, player.state.value.speed)
    }

    @Test
    fun `the chosen speed is kept when playback stops and used for the next voice message`() = runTest {
        val player = player()
        player.cycleSpeed()
        player.play("a1", "/files/a1")
        player.stop()

        player.play("a2", "/files/a2")

        assertEquals(PlaybackSpeed.FAST, player.state.value.speed)
        assertEquals(PlaybackSpeed.FAST.factor, engines.last().startedAt)
    }

    @Test
    fun `stopping forgets the voice message and releases the engine`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        player.stop()

        assertNull(player.state.value.attachmentId)
        assertFalse(player.state.value.isPlaying)
        assertTrue(engines.single().isReleased)
    }

    @Test
    fun `another app taking the audio pauses playback`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        focus.lose()

        assertFalse(player.state.value.isPlaying)
    }

    @Test
    fun `unplugging headphones pauses playback`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        monitor.unplug()

        assertFalse(player.state.value.isPlaying)
    }

    @Test
    fun `refused audio focus leaves the voice message paused`() = runTest {
        val player = player()
        focus.isGranted = false

        player.play("a1", "/files/a1")

        assertFalse(player.state.value.isPlaying)
        assertFalse(engines.single().isStarted)
    }

    @Test
    fun `a file that cannot be read is reported as failed`() = runTest {
        every { vault.readPlain(any()) } throws IOException("Missing")
        val player = player()

        player.play("a1", "/files/a1")

        assertTrue(player.state.value.isFailed)
        assertEquals("a1", player.state.value.attachmentId)
        assertTrue(engines.isEmpty())
    }

    @Test
    fun `a recording that cannot be decoded is reported as failed and the engine is released`() = runTest {
        val player = player(prepareFailure = IOException("Bad data"))

        player.play("a1", "/files/a1")

        assertTrue(player.state.value.isFailed)
        assertTrue(engines.single().isReleased)
    }

    @Test
    fun `an engine error while playing is reported as failed`() = runTest {
        val player = player()
        player.play("a1", "/files/a1")

        engines.single().fail()

        assertTrue(player.state.value.isFailed)
        assertFalse(player.state.value.isPlaying)
    }

    private fun TestScope.player(prepareFailure: IOException? = null) = DefaultVoicePlayer(
        engineFactory = Provider { FakePlaybackEngine(prepareFailure).also(engines::add) },
        focus = focus,
        unplugMonitor = monitor,
        vault = vault,
        scope = backgroundScope,
    )

    private companion object {
        const val POSITION_MS = 1_500L
    }
}

private class FakePlaybackEngine(private val prepareFailure: IOException?) : PlaybackEngine {
    var startedAt: Float? = null
    var speed: Float? = null
    var position = 0L
    var isStarted = false
    var isReleased = false
    private var onCompleted: () -> Unit = {}
    private var onError: () -> Unit = {}

    override fun prepare(recording: ByteArray, onCompleted: () -> Unit, onError: () -> Unit) {
        prepareFailure?.let { throw it }
        this.onCompleted = onCompleted
        this.onError = onError
    }

    override fun start(speed: Float) {
        startedAt = speed
        this.speed = speed
        isStarted = true
    }

    override fun pause() {
        isStarted = false
    }

    override fun seekTo(positionMs: Long) {
        position = positionMs
    }

    override fun setSpeed(speed: Float) {
        this.speed = speed
    }

    override fun positionMs() = position

    override fun release() {
        isReleased = true
    }

    fun complete() = onCompleted()

    fun fail() = onError()
}

private class FakeFocus : AudioFocus {
    var isGranted = true
    var isHeld = false
    private var onLost: () -> Unit = {}

    override fun request(onLost: () -> Unit): Boolean {
        this.onLost = onLost
        isHeld = isGranted
        return isGranted
    }

    override fun abandon() {
        isHeld = false
    }

    fun lose() = onLost()
}

private class FakeUnplugMonitor : HeadphoneUnplugMonitor {
    var isWatching = false
    private var onUnplugged: () -> Unit = {}

    override fun start(onUnplugged: () -> Unit) {
        this.onUnplugged = onUnplugged
        isWatching = true
    }

    override fun stop() {
        isWatching = false
    }

    fun unplug() = onUnplugged()
}
