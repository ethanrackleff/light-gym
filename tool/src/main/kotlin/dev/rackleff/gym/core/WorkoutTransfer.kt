package dev.rackleff.gym.core

import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

internal object WorkoutTransfer {
    const val BACKUP_NAME = "Gym-workouts.zip"

    class InvalidBackup(cause: Exception? = null) : Exception(cause)

    // Snapshot the upload into private storage so it cannot change between validation and use.
    fun readUpload(input: InputStream, directory: File): List<Workout> {
        val copy = File(directory, ".gym-import.tmp")
        try {
            copyBounded(input, copy, WorkoutArchive.MAX_BYTES)
            return try {
                readDownload(copy)
            } catch (e: Exception) {
                throw InvalidBackup(e)
            }
        } finally {
            copy.delete()
        }
    }

    // Tool Manager can wrap a single download in files_<timestamp>.zip. Accept
    // exactly one layer, never use an entry name as a path, and validate both ZIPs.
    private fun readDownload(copy: File): List<Workout> {
        val entry = ZipFile(copy).use { zip ->
            if (zip.size() == 1) zip.entries().nextElement() else null
        }
        if (entry == null || entry.name != BACKUP_NAME) return WorkoutArchive.read(copy)
        require(entry.size in 1L..WorkoutArchive.MAX_BYTES)
        val backup = File(copy.parentFile, ".gym-backup.tmp")
        try {
            ZipInputStream(copy.inputStream().buffered()).use { zip ->
                val local = requireNotNull(zip.nextEntry)
                require(local.name == entry.name && local.method == entry.method)
                require(copyBounded(zip, backup, entry.size) == entry.size)
                require(local.crc == entry.crc && local.compressedSize == entry.compressedSize)
                require(zip.nextEntry == null)
            }
            return WorkoutArchive.read(backup)
        } finally {
            backup.delete()
        }
    }

    private fun copyBounded(input: InputStream, file: File, limit: Long): Long {
        var total = 0L
        file.outputStream().use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > limit) throw InvalidBackup()
                output.write(buffer, 0, count)
            }
        }
        return total
    }
}
