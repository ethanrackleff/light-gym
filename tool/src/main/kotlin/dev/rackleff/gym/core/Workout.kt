package dev.rackleff.gym.core

import java.text.Normalizer
import java.time.LocalDate

enum class LoadUnit(val label: String) { LB("lb"), KG("kg"), BW("BW") }

const val MAX_DURATION_SECONDS = 99 * 60 + 59

fun formatDuration(seconds: Int): String {
    require(seconds in 0..MAX_DURATION_SECONDS)
    val minutes = (seconds / 60).toString().padStart(2, '0')
    return "$minutes:${(seconds % 60).toString().padStart(2, '0')}"
}

// Store the decimal as entered, without floating point rounding or implicit unit conversions.
data class Lift(
    val weight: String,
    val unit: LoadUnit,
    val reps: Int?,
    val completed: Boolean = false,
    val durationSeconds: Int? = null,
) {
    init {
        require(reps != null || durationSeconds != null)
        require(reps == null || reps in 1..9999)
        require(durationSeconds == null || durationSeconds in 1..MAX_DURATION_SECONDS)
        if (unit == LoadUnit.BW) require(weight.isEmpty())
        else require(number.matches(weight) && weight.toBigDecimal().signum() > 0)
    }

    val load get() = if (unit == LoadUnit.BW) "Bodyweight" else "$weight ${unit.label}"
    val target get() = when {
        durationSeconds == null -> reps.toString()
        reps == null -> formatDuration(durationSeconds)
        else -> "$reps (${formatDuration(durationSeconds)})"
    }
    val description get() = "$load × $target"

    companion object {
        private val number = Regex("[0-9]{1,4}(\\.[0-9]{1,3})?")
    }
}

data class Exercise(val name: String, val note: String = "", val sets: List<Lift> = emptyList()) {
    init { require(name.isNotBlank()) }

    val completed get() = sets.isNotEmpty() && sets.all { it.completed }
    fun withCompleted(done: Boolean) = copy(sets = sets.map { it.copy(completed = done) })

    // Keep the order of warmups and drop sets. Only adjacent equal loads can share a line.
    val summary: String get() = buildString {
        sets.forEachIndexed { i, lift ->
            val last = sets.getOrNull(i - 1)
            if (last?.load == lift.load) append(", ").append(lift.target)
            else {
                if (i > 0) append('\n')
                append(lift.description)
            }
        }
    }

    fun withSet(index: Int, lift: Lift?) = copy(sets = sets.changed(index, lift))

    fun duplicateSet(index: Int) = copy(sets = sets.toMutableList().apply {
        add(index + 1, sets[index].copy(completed = false))
    })
}

data class Workout(
    val id: Long = 0,
    val day: LocalDate = LocalDate.now(),
    val title: String = "",
    val note: String = "",
    val exercises: List<Exercise> = emptyList()
) {
    val preview get() = title.ifBlank {
        exercises.joinToString(", ") { it.name }.ifBlank {
            note.trim().substringBefore('\n').ifBlank { "Untitled workout" }
        }
    }
    fun withExercise(index: Int, exercise: Exercise?) = copy(exercises = exercises.changed(index, exercise))

    fun duplicateExercise(index: Int) = copy(exercises = exercises.toMutableList().apply {
        add(index + 1, exercises[index].withCompleted(false))
    })

    fun lastWeightUnit() = exercises.asReversed().firstNotNullOfOrNull { exercise ->
        exercise.sets.lastOrNull { it.completed && it.unit != LoadUnit.BW }?.unit
    }

    // Keep the plan and both levels of notes. Only the original represents work already done.
    fun duplicateOn(day: LocalDate) = copy(id = 0L, day = day, exercises = exercises.map { it.withCompleted(false) })
}

private fun <T : Any> List<T>.changed(index: Int, value: T?): List<T> = toMutableList().apply {
    when {
        value == null -> removeAt(index)
        index == size -> add(value)
        else -> set(index, value)
    }
}

data class Previous(val day: LocalDate, val exercise: Exercise)

enum class DayProgress { EMPTY, PLANNED, COMPLETE }

fun List<Workout>.dayProgress(day: LocalDate): DayProgress {
    var progress = DayProgress.EMPTY
    for (workout in this) {
        if (workout.day != day) continue
        if (workout.exercises.isEmpty() || workout.exercises.any { !it.completed }) {
            return DayProgress.PLANNED
        }
        progress = DayProgress.COMPLETE
    }
    return progress
}

private val exerciseWhitespace = Regex("[\\s\\p{Z}\\uFEFF]+")

fun String.cleanExerciseName() = replace(exerciseWhitespace, " ").trim()

fun String.exerciseNameKey() = Normalizer.normalize(cleanExerciseName(), Normalizer.Form.NFC).lowercase()

// Keep the first spelling in workout order. A name is reusable before a set is logged.
fun List<Workout>.exerciseNames(): List<String> = asSequence()
    .flatMap { it.exercises.asSequence() }
    .map { it.name.cleanExerciseName() }
    .filter { it.isNotEmpty() }
    .distinctBy { it.exerciseNameKey() }
    .toList()

// History is ordered newest first by the book. Editing a past workout must not suggest future lifts.
fun List<Workout>.recentExercises(current: Workout): List<Previous> = asSequence()
    .filter { it.day < current.day || (it.day == current.day && (current.id == 0L || it.id < current.id)) }
    .flatMap { workout -> workout.exercises.asReversed().asSequence().map { Previous(workout.day, it) } }
    .filter { it.exercise.sets.any { set -> set.completed } }
    .distinctBy { it.exercise.name.exerciseNameKey() }
    .map { it.copy(exercise = it.exercise.copy(sets = it.exercise.sets.filter(Lift::completed))) }
    .toList()
