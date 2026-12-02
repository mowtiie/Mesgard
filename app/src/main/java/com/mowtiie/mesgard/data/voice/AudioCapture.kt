package com.mowtiie.mesgard.data.voice

import java.io.File

/** The microphone and the encoder, kept thin so the recording rules can be tested without Android. */
internal interface AudioCapture {
    /** Starts recording into [file]. Throws [java.io.IOException] or [IllegalStateException] when it cannot. */
    fun start(file: File)

    /** The largest amplitude since the last call, from 0 to 32767. */
    fun maxAmplitude(): Int

    /** Stops and finishes the file. Throws [RuntimeException] when nothing usable was recorded. */
    fun stop()

    fun release()
}

/** Gives the microphone to a call or another app when it asks for it. */
internal interface AudioFocus {
    /** Returns false when the focus is refused. [onLost] runs when another app takes it. */
    fun request(onLost: () -> Unit): Boolean

    fun abandon()
}
