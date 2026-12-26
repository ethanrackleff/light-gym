package dev.rackleff.gym.core

import java.time.LocalDate
import java.util.Properties

/** Phone storage and backup entries use the same versioned UTF-8 representation. */
internal object WorkoutFile {
    fun encode(value: Workout): ByteArray {
        val properties = Properties().apply {
            setProperty("version", "2")
            setProperty("day", value.day.toString())
            setProperty("title", value.title)
            setProperty("note", value.note)
            setProperty("exercises", value.exercises.size.toString())
            value.exercises.forEachIndexed { i, exercise ->
                setProperty("$i.name", exercise.name)
                setProperty("$i.note", exercise.note)
                setProperty("$i.sets", exercise.sets.size.toString())
                exercise.sets.forEachIndexed { j, lift ->
                    setProperty("$i.$j", "${lift.unit.name},${lift.weight},${lift.reps},${lift.completed}")
                }
            }
        }
        val output = java.io.StringWriter()
        properties.store(output, null)
        return output.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(id: Long, bytes: ByteArray): Workout {
        val data = Properties()
        bytes.decodeToString(throwOnInvalidSequence = true).reader().use { data.load(it) }
        fun field(key: String) = requireNotNull(data.getProperty(key))
        fun count(key: String) = field(key).toInt().also { require(it in 0..data.size) }
        val version = field("version")
        require(id > 0 && (version == "1" || version == "2"))
        val exercises = List(count("exercises")) { i ->
            val sets = List(count("$i.sets")) { j ->
                val parts = field("$i.$j").split(',')
                // In v1 every saved set represented a completed lift.
                require(parts.size == if (version == "1") 3 else 4)
                val completed = version == "1" || parts[3].toBooleanStrict()
                Lift(parts[1], LoadUnit.valueOf(parts[0]), parts[2].toInt(), completed)
            }
            Exercise(field("$i.name"), field("$i.note"), sets)
        }
        val day = LocalDate.parse(field("day"))
        require(day.year in 1..9999)
        return Workout(id, day, field("title"), field("note"), exercises)
    }
}
