package dev.rackleff.gym.core

import java.time.LocalDate

private val day = LocalDate.of(2026, 12, 25)
private val eight = Lift("135", LoadUnit.LB, 8, completed = true)
private val six = eight.copy(reps = 6)
private val light = Lift("62.5", LoadUnit.KG, 5, completed = true)
private val pullup = Lift("", LoadUnit.BW, 10, completed = true)

private fun workoutEdits() {
    val press = Exercise("Bench press", "Pause", listOf(eight, eight, six, light, eight))
    check(press.summary == "135 lb × 8, 8, 6\n62.5 kg × 5\n135 lb × 8")
    check(press.withSet(3, null).summary == "135 lb × 8, 8, 6, 8")
    check(press.withSet(0, six).sets.first() == six && press.sets.first() == eight)
    check(press.withSet(5, light).sets.size == 6)
    val pullups = Exercise("Pull-ups", sets = listOf(pullup, pullup))
    check(pullups.summary == "Bodyweight × 10, 10")
    val workout = Workout(1, day, note = "Notes first\nSecond line")
    check(workout.preview == "Notes first")
    val added = workout.withExercise(0, press).withExercise(1, pullups)
    check(added.preview == "Bench press, Pull-ups")
    check(added.withExercise(0, null).exercises == listOf(pullups))
    check(added.withExercise(1, press).exercises == listOf(press, press))
}

private fun duplicationAndChecks() {
    val planned = light.copy(completed = false)
    val press = Exercise("Bench press", "Pause", listOf(eight, six, planned))
    val pullups = Exercise("Pull-ups", sets = listOf(pullup))
    val empty = Exercise("Rows")
    val original = Workout(1, day, "Upper body", "Slow", listOf(press, pullups, empty))
    val copy = original.duplicateOn(day.plusDays(1))
    check(copy.id == 0L && copy.day == day.plusDays(1))
    check(copy.title == original.title && copy.note == original.note)
    check(copy.exercises == listOf(
        Exercise("Bench press", "Pause", listOf(eight.copy(completed = false), six.copy(completed = false), planned)),
        Exercise("Pull-ups", sets = listOf(pullup.copy(completed = false))),
        empty
    ))
    check(copy.lastWeightUnit() == null && original.lastWeightUnit() == LoadUnit.LB)
    check(copy.exercises.none { it.completed } && !empty.withCompleted(true).completed)
    val first = copy.exercises.first()
    val partial = first.withSet(0, first.sets.first().copy(completed = true))
    check(!partial.completed && partial.sets.map { it.completed } == listOf(true, false, false))
    check(partial.summary == first.summary)
    check(press.duplicateSet(1).sets == listOf(eight, six, six.copy(completed = false), planned))
    check(press.duplicateSet(2).sets == listOf(eight, six, planned, planned))
    check(original.duplicateExercise(0).exercises == listOf(press, first, pullups, empty))
    check(original.duplicateExercise(1).exercises == listOf(press, pullups, copy.exercises[1], empty))
    check(original.duplicateExercise(2).exercises == listOf(press, pullups, empty, empty))
    val done = partial.withCompleted(true)
    check(done.completed && done.sets == listOf(eight, six, light))
    check(done.withCompleted(false) == first)
    val changed = copy.withExercise(0, done.withSet(1, six.copy(completed = false)))
    check(!changed.exercises.first().completed && changed.lastWeightUnit() == LoadUnit.KG)
    check(changed.duplicateOn(copy.day) == copy)
    check(original.exercises.first().sets == listOf(eight, six, planned))
    check(original.exercises[1].completed)
    check(parseLift(planned.weight, planned.unit, "7", planned.completed) == planned.copy(reps = 7))
}

private fun calendar() {
    val done = Exercise("Row", sets = listOf(eight, six))
    val morning = Workout(1, day, exercises = listOf(done))
    val evening = Workout(2, day, exercises = listOf(done, done))
    val tomorrow = morning.duplicateOn(day.plusDays(1))
    check(emptyList<Workout>().dayProgress(day) == DayProgress.EMPTY)
    check(listOf(tomorrow).dayProgress(day) == DayProgress.EMPTY)
    check(listOf(morning, evening, tomorrow).dayProgress(day) == DayProgress.COMPLETE)
    check(listOf(morning, evening, tomorrow).dayProgress(tomorrow.day) == DayProgress.PLANNED)
    val unfinished = listOf(
        evening.copy(exercises = emptyList(), note = "Plan"),
        evening.withExercise(1, Exercise("Pull-ups")),
        evening.withExercise(0, done.withCompleted(false)),
        evening.withExercise(1, done.duplicateSet(0)),
        evening.duplicateExercise(1),
    )
    for (workout in unfinished) {
        check(listOf(morning, workout).dayProgress(day) == DayProgress.PLANNED)
        check(listOf(workout, morning).dayProgress(day) == DayProgress.PLANNED)
    }
}

private fun exercisePicker() {
    val older = Workout(1, day.minusDays(2), exercises = listOf(
        Exercise("Back squat", sets = listOf(eight)), Exercise("Café press", sets = listOf(light))
    ))
    val prior = Workout(2, day.minusDays(1), exercises = listOf(
        Exercise(" BACK\tsquat ", sets = listOf(six)),
        Exercise("Cafe\u0301   Press", sets = listOf(eight)),
        Exercise("back\u00A0squat", sets = listOf(eight, light.copy(completed = false)))
    ))
    val current = Workout(3, day, exercises = listOf(
        Exercise("  Back  Squat "), Exercise("Dips", sets = listOf(Lift("", LoadUnit.BW, 8)))
    ))
    val all = listOf(current, prior, older)
    check(all.exerciseNames() == listOf("Back Squat", "Dips", "Cafe\u0301 Press"))
    check(current.exercises.none { it.completed })
    check(" Café  PRESS ".exerciseNameKey() == "cafe\u0301\npress".exerciseNameKey())
    val previous = all.recentExercises(current)
    check(previous.size == 2)
    check(previous.first().exercise.name.exerciseNameKey() == current.exercises.first().name.exerciseNameKey())
    check(previous.all { it.day == prior.day && it.exercise.sets == listOf(eight) })
}

private fun history() {
    val press = Exercise("Bench", sets = listOf(eight))
    val older = Workout(1, day.minusDays(1), exercises = listOf(press, Exercise("Rows", sets = listOf(light))))
    val earlier = Workout(2, day, exercises = listOf(press.copy(name = "bench", sets = listOf(six))))
    val now = Workout(3, day, exercises = listOf(press, Exercise("New")))
    val later = Workout(4, day, exercises = listOf(Exercise("Future", sets = listOf(light))))
    val all = listOf(later, now, earlier, older)
    val previous = all.recentExercises(now)
    check(previous.map { it.exercise.name } == listOf("bench", "Rows"))
    check(previous.first().exercise.sets == listOf(six))
    check(all.recentExercises(Workout(day = day)).first().exercise.name == "Future")
    check(all.recentExercises(older).isEmpty())
    check(all.recentExercises(earlier).map { it.day } == listOf(older.day, older.day))
    // A plan does not hide the last completed lifts. Partial sessions contribute only checked sets.
    val plan = earlier.duplicateOn(day).copy(id = 3L)
    check(listOf(plan, earlier, older).recentExercises(later) == previous)
    val partial = plan.withExercise(0, press.copy(sets = listOf(
        light.copy(completed = false), eight, six.copy(completed = false)
    )))
    check(listOf(partial, earlier, older).recentExercises(later).first().exercise == press)
}

private fun timedSets() {
    check(formatDuration(0) == "00:00" && formatDuration(1) == "00:01")
    check(formatDuration(59) == "00:59" && formatDuration(60) == "01:00")
    check(formatDuration(3600) == "60:00" && formatDuration(5999) == "99:59")
    val plank = checkNotNull(parseLift("", LoadUnit.BW, "", true, 60))
    val hang = checkNotNull(parseLift(" 12,50 ", LoadUnit.KG, " ", true, 45))
    val weighted = checkNotNull(parseLift("135", LoadUnit.LB, "8", true, 90))
    check(plank.description == "Bodyweight × 01:00" && plank.reps == null && plank.completed)
    check(hang.description == "12.5 kg × 00:45" && hang.reps == null && hang.completed)
    check(weighted.description == "135 lb × 8 (01:30)")
    check(parseLift("", LoadUnit.BW, "", false, 1) == plank.copy(completed = false, durationSeconds = 1))
    check(parseLift("", LoadUnit.BW, "", true, 5999) == plank.copy(durationSeconds = 5999))
    check(parseLift("135", LoadUnit.LB, "8", weighted.completed, null) == eight)
    check(parseLift("", LoadUnit.BW, "", true, null) == null)
    check(parseLift("", LoadUnit.LB, "", true, 60) == null)
    for (seconds in listOf(-1, 0, 6000, Int.MAX_VALUE)) {
        check(parseLift("", LoadUnit.BW, "8", true, seconds) == null)
        check(runCatching { plank.copy(durationSeconds = seconds) }.isFailure)
    }
    for (invalid in listOf("0", "-1", "3.5", "10000", "abc")) {
        check(parseLift("", LoadUnit.BW, invalid, false, 30) == null)
    }
    check(runCatching { plank.copy(durationSeconds = null) }.isFailure)

    val holds = Exercise("Hangs", sets = listOf(plank, plank.copy(durationSeconds = 30), hang, weighted, eight))
    check(holds.summary == "Bodyweight × 01:00, 00:30\n12.5 kg × 00:45\n135 lb × 8 (01:30), 8")
    val partial = holds.duplicateSet(2)
    check(partial.sets[3] == hang.copy(completed = false))
    check(partial.summary == partial.withCompleted(true).summary)
    val original = Workout(1, day, exercises = listOf(partial))
    val plan = original.duplicateOn(day.plusDays(1))
    check(plan.exercises.single() == partial.withCompleted(false))
    check(original.duplicateExercise(0).exercises.last() == plan.exercises.single())
    check(listOf(original).recentExercises(plan).single().exercise == holds)
    check(listOf(plan).dayProgress(plan.day) == DayProgress.PLANNED)
}

private fun setEntry() {
    check(parseLift(" 135.000 ", LoadUnit.LB, "08 ", true) == eight)
    check(parseLift("62,50", LoadUnit.KG, "5", true) == light)
    check(parseLift(".5", LoadUnit.KG, "5", false) == light.copy(weight = "0.5", completed = false))
    check(parseLift("9999.999", LoadUnit.LB, "9999", false) == Lift("9999.999", LoadUnit.LB, 9999))
    check(parseLift("135.", LoadUnit.LB, "6", true) == six)
    check(parseLift("", LoadUnit.BW, "10", true) == pullup)
    check(parseLift("not used", LoadUnit.BW, "10", false) == pullup.copy(completed = false))
    for (weight in listOf("", "0", "-1", ".", ".0", "0000.000", "10000", "3.0001", "3.4.5", "1e3", "+2", "NaN")) {
        check(parseLift(weight, LoadUnit.KG, "8", true) == null)
    }
    for (reps in listOf("", "0", "00", "-1", "1.5", "+2", "10000", "1e2", "NaN")) {
        check(parseLift("135", LoadUnit.LB, reps, true) == null)
        check(parseLift("", LoadUnit.BW, reps, true) == null)
    }
    check(runCatching { eight.copy(reps = 0) }.isFailure)
    check(runCatching { light.copy(weight = "-10") }.isFailure)
    check(runCatching { light.copy(weight = "NaN") }.isFailure)
    check(runCatching { pullup.copy(weight = "10") }.isFailure)
}

fun main() {
    workoutEdits()
    duplicationAndChecks()
    calendar()
    testWorkoutDatePicker()
    exercisePicker()
    history()
    setEntry()
    testDurationEntry()
    timedSets()
    testWorkoutBook()
    testWorkoutArchive()
    testWorkoutTransfer()
    println("Gym tests passed: workouts, duplication, completion, calendar, workout dates, exercise picker, history, set entry, timed sets, storage, backup and restore.")
}
