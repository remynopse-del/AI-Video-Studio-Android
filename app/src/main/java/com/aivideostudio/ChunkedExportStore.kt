package com.aivideostudio

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Base64
import java.util.UUID

/** Thread-safe bounded chunk writer for large files received through the Android WebView bridge. */
class ChunkedExportStore(
    private val directory: File,
    private val maxBytes: Long = 600L * 1024L * 1024L
) {
    private val lock = Any()
    private var activeId: String? = null
    private var partialFile: File? = null
    private var stream: FileOutputStream? = null
    private var expectedBytes = 0L
    private var receivedBytes = 0L
    private var outputName = ""

    fun isActive(): Boolean = synchronized(lock) { activeId != null }

    fun begin(name: String, totalBytes: Long): String? = synchronized(lock) {
        if (activeId != null || totalBytes <= 0L || totalBytes > maxBytes) return@synchronized null
        if (!directory.exists() && !directory.mkdirs()) return@synchronized null
        val id = UUID.randomUUID().toString()
        val file = File(directory, "web-export-$id.part")
        try {
            stream = FileOutputStream(file)
            partialFile = file
            activeId = id
            expectedBytes = totalBytes
            receivedBytes = 0L
            outputName = safeName(name)
            id
        } catch (_: Exception) {
            runCatching { stream?.close() }
            file.delete()
            clearState()
            null
        }
    }

    fun append(id: String, base64: String): Boolean = synchronized(lock) {
        if (id != activeId) return@synchronized false
        try {
            val bytes = Base64.getDecoder().decode(base64)
            if (bytes.isEmpty() || bytes.size.toLong() > expectedBytes - receivedBytes) {
                abortLocked()
                false
            } else {
                stream?.write(bytes) ?: throw IOException("The temporary export stream is closed.")
                receivedBytes += bytes.size
                true
            }
        } catch (_: Exception) {
            abortLocked()
            false
        }
    }

    fun finish(id: String): Pair<File, String>? = synchronized(lock) {
        if (id != activeId) return@synchronized null
        if (receivedBytes != expectedBytes) {
            abortLocked()
            return@synchronized null
        }
        try {
            stream?.flush()
            stream?.fd?.sync()
            stream?.close()
            stream = null
            val partial = partialFile ?: throw IOException("Temporary export is missing.")
            val name = outputName
            val completed = File(directory, "web-export-$id-$name")
            if (!partial.renameTo(completed)) throw IOException("Could not finalize the temporary export.")
            clearState()
            completed to name
        } catch (_: Exception) {
            abortLocked()
            null
        }
    }

    fun abort(id: String) = synchronized(lock) {
        if (id == activeId) abortLocked()
    }

    fun abortActive() = synchronized(lock) { abortLocked() }

    fun cleanupStaleParts(cutoffMillis: Long = System.currentTimeMillis() - 24L * 60L * 60L * 1000L) {
        directory.listFiles()?.filter { it.name.endsWith(".part") && it.lastModified() < cutoffMillis }?.forEach { it.delete() }
    }

    private fun abortLocked() {
        runCatching { stream?.close() }
        partialFile?.delete()
        clearState()
    }

    private fun clearState() {
        activeId = null
        partialFile = null
        stream = null
        expectedBytes = 0L
        receivedBytes = 0L
        outputName = ""
    }

    private fun safeName(name: String): String =
        name.replace('\\', '/').substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "open-media-export" }
}
