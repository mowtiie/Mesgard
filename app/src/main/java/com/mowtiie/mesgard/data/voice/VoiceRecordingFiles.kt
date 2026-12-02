package com.mowtiie.mesgard.data.voice

import android.content.Context
import com.mowtiie.mesgard.data.attachment.attachmentDirectory
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject

private const val RECORDING_DIRECTORY = "voice_recordings"
private const val RECORDING_SUFFIX = ".m4a"

/** A recording waits in the cache, which the system may clear, until it is sent. Sending moves it with the others. */
internal class VoiceRecordingFiles @Inject constructor(@ApplicationContext private val context: Context) {
    private val directory get() = File(context.cacheDir, RECORDING_DIRECTORY).also { it.mkdirs() }

    /** Removes recordings left behind by a process that ended while one was waiting. */
    fun newFile(id: String): File {
        directory.listFiles().orEmpty().forEach(File::delete)
        return File(directory, id + RECORDING_SUFFIX)
    }

    fun delete(file: File) {
        file.delete()
    }

    /** Moves the recording next to the other attachments, named by its attachment id like they are. */
    fun adopt(file: File, attachmentId: String): File {
        val target = File(context.attachmentDirectory(), attachmentId)
        Files.move(file.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return target
    }
}
