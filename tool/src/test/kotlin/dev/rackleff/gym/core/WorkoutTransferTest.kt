package dev.rackleff.gym.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal fun testWorkoutTransfer() {
    val root = Files.createTempDirectory("gym-transfer").toFile()
    try {
        val day = LocalDate.of(2026, 12, 25)
        val source = WorkoutBook(File(root, "development"))
        val row = Exercise("Row", "Slow\nnegative", listOf(
            Lift("45", LoadUnit.LB, 8, true), Lift("42.5", LoadUnit.KG, 6),
        ))
        val plank = Exercise("Plank", sets = listOf(Lift("", LoadUnit.BW, null, true, 60)))
        val hangs = Exercise("Hangs", sets = listOf(
            Lift("25", LoadUnit.LB, null, true, 40), Lift("10", LoadUnit.KG, 3, false, 20),
        ))
        val a = source.save(Workout(day = day, title = "AM", note = " λ = \n", exercises = listOf(row, plank, hangs)))
        val b = source.save(a.duplicateOn(day).copy(title = "PM"))
        source.save(Workout(day = day.minusDays(1), exercises = listOf(
            Exercise("Pull-ups", sets = listOf(Lift("", LoadUnit.BW, 8, true)))
        )))
        val archive = ByteArrayOutputStream().also { WorkoutArchive.write(source.workouts, it) }.toByteArray()
        // Tool Manager's download action packs the selected file in files_<timestamp>.zip.
        fun download(payload: ByteArray, name: String = "Gym-workouts.zip", extra: Boolean = false): ByteArray {
            val output = ByteArrayOutputStream()
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(payload)
                zip.closeEntry()
                if (extra) {
                    zip.putNextEntry(ZipEntry("second.zip"))
                    zip.write(archive)
                    zip.closeEntry()
                }
            }
            return output.toByteArray()
        }
        val wrapped = download(archive)
        val downloaded = WorkoutTransfer.readUpload(wrapped.inputStream(), root)
        check(downloaded == source.workouts)
        val fresh = File(root, "clean-install")
        val log = WorkoutBook(fresh)
        fun restore(input: InputStream) = log.restore(WorkoutTransfer.readUpload(input, root))
        check(restore(archive.inputStream()) == WorkoutBook.Restored(3, 0, 0))
        check(log.workouts == source.workouts && WorkoutBook(fresh).workouts == source.workouts)
        check(log.workouts.dayProgress(day) == DayProgress.PLANNED)
        check(log.workouts.dayProgress(day.minusDays(1)) == DayProgress.COMPLETE)
        check(restore(wrapped.inputStream()) == WorkoutBook.Restored(0, 3, 0))

        val edited = log.save(a.copy(note = "Newer local note"))
        log.delete(b)
        val extra = log.save(Workout(day = day.plusDays(1), title = "Next week"))
        check(restore(wrapped.inputStream()) == WorkoutBook.Restored(1, 1, 1))
        check(log.workouts.size == 4 && log.workouts.containsAll(listOf(edited, b, extra)))
        check(log.workouts == WorkoutBook(fresh).workouts)
        val before = log.workouts
        fun reject(bytes: ByteArray) {
            check(runCatching { restore(bytes.inputStream()) }.exceptionOrNull() is WorkoutTransfer.InvalidBackup)
            check(root.listFiles()!!.none { it.isFile })
            check(WorkoutBook(fresh).workouts == before)
        }
        val truncated = archive.copyOf(archive.size - 10)
        reject(truncated)
        reject(download(truncated))
        reject(wrapped.copyOf(wrapped.size - 10))
        reject(download(wrapped))
        reject(download(archive, extra = true))
        reject(download(archive, "../Gym-workouts.zip"))
        reject(download(archive, "other.zip"))
        reject(download(ByteArray(WorkoutArchive.MAX_BYTES.toInt() + 1)))
        val central = ByteBuffer.wrap(wrapped).order(ByteOrder.LITTLE_ENDIAN).getInt(wrapped.size - 6)
        reject(wrapped.clone().apply { this[central + 16] = (this[central + 16] + 1).toByte() })
        reject(wrapped.clone().apply { this[30] = 'X'.code.toByte() })
        val oversized = object : InputStream() {
            override fun read(): Int = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int = len
        }
        check(runCatching { restore(oversized) }.exceptionOrNull() is WorkoutTransfer.InvalidBackup)
        check(!File(root, ".gym-import.tmp").exists())
        check(WorkoutBook(fresh).workouts == before)

        // Simulate a killed process, once before committing a restore and again midway through promotion.
        val interrupted = File(root, "interrupted").apply { mkdir() }
        fun writeRecord(folder: File, value: Workout) =
            File(folder, "${value.id}.workout").writeBytes(WorkoutFile.encode(value))
        writeRecord(interrupted, a)
        val staging = File(interrupted, ".restore-staging").apply { mkdir() }
        writeRecord(staging, b)
        check(WorkoutBook(interrupted).workouts == listOf(a) && !staging.exists())
        val pending = File(interrupted, ".restore-ready").apply { mkdir() }
        writeRecord(pending, b)
        check(WorkoutBook(interrupted).workouts == listOf(b, a) && !pending.exists())
        check(WorkoutBook(interrupted).workouts == listOf(b, a))

        // An unreadable file with a matching ID remains untouched for later recovery.
        val bad = File(interrupted, "${a.id}.workout").apply { writeText("damaged") }
        val damaged = WorkoutBook(interrupted)
        check(damaged.restore(listOf(a, b)) == WorkoutBook.Restored(0, 1, 1))
        check(bad.readText() == "damaged" && damaged.unreadable == 1)
    } finally {
        root.deleteRecursively()
    }
}
