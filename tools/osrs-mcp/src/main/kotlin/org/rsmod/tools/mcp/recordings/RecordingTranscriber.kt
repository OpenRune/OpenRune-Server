package org.rsmod.tools.mcp.recordings

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPOutputStream

internal sealed interface Transcription {
    data class Ready(val file: Path, val ticks: Int) : Transcription

    data class Failed(val reason: String) : Transcription
}

internal class RecordingTranscriber(dataDir: Path) {
    private val transcripts = dataDir.resolve("transcripts").resolve(VERSION)

    fun transcribe(id: String, bin: Path): Transcription {
        val transcript = transcripts.resolve("$id.txt.gz")
        if (Files.isRegularFile(transcript) &&
            Files.getLastModifiedTime(transcript) >= Files.getLastModifiedTime(bin)
        ) {
            return Transcription.Ready(transcript, ticks = -1)
        }
        return try {
            val decoded = RecordingDecoder.decode(bin)
            Files.createDirectories(transcripts)
            val bytes = ByteArrayOutputStream()
            GZIPOutputStream(bytes).use { gzip -> gzip.write(decoded.transcript.toByteArray()) }
            writeAtomically(transcript, bytes.toByteArray())
            Transcription.Ready(transcript, decoded.ticks)
        } catch (e: Exception) {
            Transcription.Failed(e.message ?: e.toString())
        }
    }

    companion object {
        const val VERSION = "openrune-2"
    }
}
