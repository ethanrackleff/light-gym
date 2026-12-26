package dev.rackleff.gym.core

import java.io.File
import java.io.InputStream

internal object WorkoutTransfer {
    class InvalidBackup(cause: Exception? = null) : Exception(cause)

    // Snapshot the upload into private storage so it cannot change between validation and use.
    fun readUpload(input: InputStream, directory: File): List<Workout> {
        val copy = File(directory, ".gym-import.tmp")
        try {
            copy.outputStream().use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > WorkoutArchive.MAX_BYTES) throw InvalidBackup()
                    output.write(buffer, 0, count)
                }
            }
            return try {
                WorkoutArchive.read(copy)
            } catch (e: Exception) {
                throw InvalidBackup(e)
            }
        } finally {
            copy.delete()
        }
    }
}
