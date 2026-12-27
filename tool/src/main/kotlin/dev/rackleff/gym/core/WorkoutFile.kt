package dev.rackleff.gym.core

import java.time.LocalDate
import java.util.Properties

/** Phone storage and backup entries use the same versioned UTF-8 representation. */
internal object WorkoutFile {
    fun encode(value: Workout): ByteArray {
        // Keep untimed workouts readable by older builds. In v3 each set has a
        // fifth field for seconds. An empty reps or seconds field means unset.
        val timed = value.exercises.any { exercise -> exercise.sets.any { it.durationSeconds != null } }
        val properties = Properties().apply {
            setProperty("version", if (timed) "3" else "2")
            setProperty("day", value.day.toString())
            setProperty("title", value.title)
            setProperty("note", value.note)
            setProperty("exercises", value.exercises.size.toString())
            value.exercises.forEachIndexed { i, exercise ->
                setProperty("$i.name", exercise.name)
                setProperty("$i.note", exercise.note)
                setProperty("$i.sets", exercise.sets.size.toString())
                exercise.sets.forEachIndexed { j, lift ->
                    val record = "${lift.unit.name},${lift.weight},${lift.reps ?: ""},${lift.completed}"
                    setProperty("$i.$j", if (timed) "$record,${lift.durationSeconds ?: ""}" else record)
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
        require(id > 0)
        val fieldsPerSet = when (version) {
            "1" -> 3
            "2" -> 4
            "3" -> 5
            else -> throw IllegalArgumentException("Unknown workout version")
        }
        val exercises = List(count("exercises")) { i ->
            val sets = List(count("$i.sets")) { j ->
                val parts = field("$i.$j").split(',')
                // In v1 every saved set represented a completed lift.
                require(parts.size == fieldsPerSet)
                val completed = version == "1" || parts[3].toBooleanStrict()
                val reps = if (version == "3") optionalNumber(parts[2]) else parts[2].toInt()
                val seconds = if (version == "3") optionalNumber(parts[4]) else null
                Lift(parts[1], LoadUnit.valueOf(parts[0]), reps, completed, seconds)
            }
            Exercise(field("$i.name"), field("$i.note"), sets)
        }
        val day = LocalDate.parse(field("day"))
        require(day.year in 1..9999)
        return Workout(id, day, field("title"), field("note"), exercises)
    }

    private fun optionalNumber(text: String): Int? {
        if (text.isEmpty()) return null
        require(text.length <= 4 && text.all { it in '0'..'9' })
        return text.toInt()
    }
}
