package dev.rackleff.gym.core

import java.io.ByteArrayOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal fun testWorkoutArchive() {
    val file = Files.createTempFile("gym-archive", ".zip").toFile()
    try {
        val exercise = Exercise("Rows", "Left\nRight", listOf(
            Lift("17.50", LoadUnit.KG, 10, completed = true),
            Lift("", LoadUnit.BW, 8),
        ))
        val day = LocalDate.of(2028, 2, 29)
        val first = Workout(17L, day, "Upper body", "  μ = ×\n\t🔥", listOf(exercise))
        val workouts = listOf(first, Workout(15L, day, note = "Evening"))

        fun export(records: List<Workout>): ByteArray {
            val output = object : ByteArrayOutputStream() {
                override fun close() = error("Archive closed the caller's stream")
            }
            WorkoutArchive.write(records, output)
            return output.toByteArray()
        }
        fun reject(bytes: ByteArray) {
            file.writeBytes(bytes)
            check(runCatching { WorkoutArchive.read(file) }.isFailure)
        }
        fun rezip(vararg entries: Pair<String, ByteArray>): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { zip ->
                for ((name, payload) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(payload)
                    zip.closeEntry()
                }
            }
            return out.toByteArray()
        }

        file.writeBytes(export(emptyList()))
        check(WorkoutArchive.read(file).isEmpty())
        val archive = export(workouts)
        file.writeBytes(archive)
        check(WorkoutArchive.read(file) == workouts)
        val (a, b, manifest) = ZipFile(file).use { zip ->
            zip.entries().asSequence().map { entry ->
                entry.name to zip.getInputStream(entry).use { it.readBytes() }
            }.toList()
        }
        check(a.first == "17.workout" && b.first == "15.workout")
        check(manifest.second.toString(Charsets.UTF_8).startsWith("Gym backup 1\n2\n"))
        check(runCatching { export(listOf(first, first)) }.isFailure)
        check(runCatching { export(listOf(first.copy(id = Long.MAX_VALUE))) }.isFailure)
        check(runCatching { export(List(10_001) { first.copy(id = it + 1L) }) }.isFailure)

        reject(byteArrayOf())
        reject(archive.copyOf(archive.size - 1))
        reject(archive.copyOf(archive.size / 2))
        reject(rezip(a, b))
        reject(rezip(a, manifest))
        reject(rezip(a, b, manifest.first to "Gym backup 2\n2\n".toByteArray()))
        reject(rezip(a.first to b.second, b.first to a.second, manifest))
        reject(rezip(a, b, "other" to b.second, manifest))
        reject(rezip(a.first to ByteArray(1024 * 1024), b, manifest))
        for (name in listOf("../17.workout", "/17.workout", "017.workout", "0.workout", "18.workout")) {
            reject(rezip(name to a.second, b, manifest))
        }

        // Rewrite only the local header, leaving the central directory intact.
        reject(archive.clone().apply { this[30] = '9'.code.toByte() })
        // Change a central-directory CRC while leaving all the compressed data intact.
        val central = ByteBuffer.wrap(archive).order(ByteOrder.LITTLE_ENDIAN).getInt(archive.size - 6)
        reject(archive.clone().apply { this[central + 16] = (this[central + 16] + 1).toByte() })
        // Repeated ID in both directory and local headers of a valid two-record archive.
        val duplicate = archive.clone()
        val needle = "15.workout".toByteArray()
        for (i in 0..duplicate.size - needle.size) {
            if (needle.indices.all { duplicate[i + it] == needle[it] }) duplicate[i + 1] = '7'.code.toByte()
        }
        reject(duplicate)
        RandomAccessFile(file, "rw").use { it.setLength(WorkoutArchive.MAX_BYTES + 1) }
        check(runCatching { WorkoutArchive.read(file) }.isFailure)
    } finally {
        file.delete()
    }
}
