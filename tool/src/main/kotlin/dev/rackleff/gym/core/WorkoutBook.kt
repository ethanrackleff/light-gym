package dev.rackleff.gym.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Each workout has its own small file. A failed save leaves the previous version intact. */
internal class WorkoutBook(private val directory: File) {
    private val order = compareByDescending<Workout> { it.day }.thenByDescending { it.id }
    private val staging = File(directory, ".restore-staging")
    private val committed = File(directory, ".restore-ready")
    private var latestId = 0L
    var workouts: List<Workout>
        private set
    var unreadable = 0
        private set

    init {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Workout folder is unavailable")
        // Only a complete, validated import can cross the atomic rename below.
        // A power loss before that point leaves the original log intact.
        if (staging.exists()) staging.deleteRecursively()
        finishRestore()
        val files = directory.listFiles() ?: throw IOException("Cannot read workout folder")
        workouts = files.mapNotNull { file ->
            if (file.extension != "workout") return@mapNotNull null
            val id = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            latestId = maxOf(latestId, id)
            try {
                WorkoutFile.decode(id, file.readBytes())
            } catch (_: Exception) {
                // Isolate a bad record. Leave its file and ID untouched.
                unreadable++
                null
            }
        }.sortedWith(order)
    }

    fun save(workout: Workout): Workout {
        val value = if (workout.id == 0L) workout.copy(id = maxOf(System.currentTimeMillis(), latestId + 1))
            else workout
        if (workout.id != 0L && workouts.none { it.id == workout.id }) throw IOException("Unknown workout")
        val temp = File.createTempFile("writing", ".tmp", directory)
        try {
            write(temp, value)
            Files.move(temp.toPath(), file(value).toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
        latestId = maxOf(latestId, value.id)
        workouts = (workouts.filterNot { it.id == value.id } + value).sortedWith(order)
        return value
    }

    fun delete(workout: Workout) {
        if (workouts.none { it.id == workout.id }) throw IOException("Unknown workout")
        Files.delete(file(workout).toPath())
        workouts = workouts.filterNot { it.id == workout.id }
    }

    data class Restored(val added: Int, val identical: Int, val conflicts: Int)

    /** Add new IDs only. A second import or an older backup can never undo local edits. */
    fun restore(records: List<Workout>): Restored {
        val existing = workouts.associateBy { it.id }
        val missing = records.filter { it.id !in existing && !file(it).exists() }
        val identical = records.count { it == existing[it.id] }
        val result = Restored(missing.size, identical, records.size - missing.size - identical)
        if (missing.isEmpty()) return result
        if (!staging.mkdir()) throw IOException("Cannot stage restore")
        try {
            for (record in missing) write(File(staging, file(record).name), record)
            Files.move(staging.toPath(), committed.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
        finishRestore()
        latestId = maxOf(latestId, missing.maxOf { it.id })
        workouts = (workouts + missing).sortedWith(order)
        return result
    }

    private fun finishRestore() {
        if (!committed.exists()) return
        val pending = committed.listFiles() ?: throw IOException("Cannot reopen restore")
        for (item in pending) {
            // Files here are written by Gym from validated numeric IDs, never archive paths.
            Files.move(item.toPath(), File(directory, item.name).toPath())
        }
        Files.delete(committed.toPath())
    }

    private fun write(target: File, value: Workout) {
        target.outputStream().use { stream ->
            stream.write(WorkoutFile.encode(value))
            stream.fd.sync()
        }
    }

    private fun file(value: Workout) = File(directory, "${value.id}.workout")
}
