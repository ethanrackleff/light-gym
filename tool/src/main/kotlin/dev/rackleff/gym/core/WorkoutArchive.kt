package dev.rackleff.gym.core

import java.io.DataInputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Portable ZIP of Gym's native records. No archive path is ever extracted to disk. */
internal object WorkoutArchive {
    const val MAX_BYTES = 20L * 1024 * 1024
    private const val MAX_PAYLOAD = 12 * 1024 * 1024
    private const val MAX_RECORD = 512 * 1024
    private const val MAX_WORKOUTS = 10_000
    private const val MANIFEST = "gym-manifest.txt"

    // ZIP checksums cover file contents but not names. Bind each ID to its record
    // so a missing, renamed or swapped workout invalidates the entire backup.
    private class Manifest(count: Int) {
        private val text = StringBuilder("Gym backup 1\n$count\n")
        private val ids = mutableSetOf<Long>()
        private var total = 0

        fun add(id: Long, bytes: ByteArray) {
            // IDs are epoch milliseconds. Bound them to the last day of year 9999.
            require(id in 1L..253402300799999L && ids.add(id))
            require(bytes.size in 1..MAX_RECORD)
            total += bytes.size
            require(total <= MAX_PAYLOAD)
            val crc = CRC32().apply { update(bytes) }.value
            text.append("$id ${bytes.size} $crc\n")
        }

        fun bytes() = text.toString().toByteArray()
    }

    fun write(workouts: List<Workout>, output: OutputStream) {
        require(workouts.size <= MAX_WORKOUTS)
        val manifest = Manifest(workouts.size)
        // Release the ZIP compressor, leaving the caller's stream open for fsync.
        val sink = object : FilterOutputStream(output) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() = flush()
        }
        ZipOutputStream(sink).use { zip ->
            for (workout in workouts) {
                val bytes = WorkoutFile.encode(workout)
                manifest.add(workout.id, bytes)
                zip.putNextEntry(ZipEntry("${workout.id}.workout"))
                zip.write(bytes)
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest.bytes())
            zip.closeEntry()
        }
    }

    fun read(file: File): List<Workout> {
        require(file.length() in 1..MAX_BYTES)
        // ZipFile requires an intact central directory. ZipInputStream also checks
        // the local headers and the CRC as each record is read to its end.
        ZipFile(file).use { directory ->
            val count = directory.size() - 1
            require(count in 0..MAX_WORKOUTS)
            val manifest = Manifest(count)
            val entries = directory.entries()
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                val workouts = List(count) {
                    val entry = entries.nextElement()
                    val id = entry.name.removeSuffix(".workout").toLong()
                    require(entry.name == "$id.workout")
                    val bytes = zip.readEntry(entry)
                    manifest.add(id, bytes)
                    WorkoutFile.decode(id, bytes)
                }
                val last = entries.nextElement()
                require(last.name == MANIFEST && zip.readEntry(last).contentEquals(manifest.bytes()))
                require(zip.nextEntry == null)
                return workouts
            }
        }
    }

    private fun ZipInputStream.readEntry(expected: ZipEntry): ByteArray {
        val local = requireNotNull(nextEntry)
        require(local.name == expected.name && local.method == expected.method)
        require(expected.size in 1L..MAX_RECORD.toLong())
        // Never allocate or inflate an unbounded amount from an uploaded file.
        val bytes = ByteArray(expected.size.toInt())
        DataInputStream(this).readFully(bytes)
        require(read() == -1 && local.crc == expected.crc && local.compressedSize == expected.compressedSize)
        return bytes
    }
}
