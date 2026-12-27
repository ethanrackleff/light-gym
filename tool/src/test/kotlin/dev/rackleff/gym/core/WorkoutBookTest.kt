package dev.rackleff.gym.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDate

private fun testUpgradeAndCompletion(dir: File) {
    dir.mkdir()
    val legacy = """
        version=1
        day=2026-12-24
        title=Upper body
        note=Take it slow
        exercises=1
        0.name=Pull-ups
        0.note=Full extension
        0.sets=2
        0.0=BW,,10
        0.1=KG,2.5,8
    """.trimIndent()
    val file = File(dir, "1.workout")
    file.writeText(legacy)
    val incomplete = legacy.replace("version=1", "version=2")
    val damaged = incomplete.replace("BW,,10", "BW,,10,maybe").replace("KG,2.5,8", "KG,2.5,8,true")
    File(dir, "2.workout").writeText(incomplete)
    File(dir, "3.workout").writeText(damaged)
    File(dir, "4.workout").writeText(legacy.replace("version=1", "version=4"))
    val book = WorkoutBook(dir)
    check(book.unreadable == 3)
    val original = book.workouts.single()
    val exercise = original.exercises.single()
    check(exercise.completed && exercise.sets == listOf(
        Lift("", LoadUnit.BW, 10, completed = true), Lift("2.5", LoadUnit.KG, 8, completed = true)
    ))
    check(book.workouts.dayProgress(original.day) == DayProgress.COMPLETE)

    val plan = book.save(original.duplicateOn(original.day.plusDays(1)))
    check(plan.id != original.id && plan.exercises.single().sets.none { it.completed })
    check(WorkoutBook(dir).workouts == listOf(plan, original))
    val partial = plan.exercises.single().withSet(0, exercise.sets.first())
    val checked = book.save(plan.withExercise(0, partial))
    check(WorkoutBook(dir).workouts == listOf(checked, original))
    check(file.readText() == legacy)
    val updated = book.save(original.withExercise(0, exercise.withCompleted(false)))
    check(WorkoutBook(dir).workouts == listOf(checked, updated))
    check(file.readText().contains("version=2"))
    check(File(dir, "3.workout").readText() == damaged)

    // Adding a duration upgrades only the edited record. Clearing the final
    // duration leaves an ordinary, backwards-compatible reps-only workout.
    val timed = exercise.withSet(0, exercise.sets.first().copy(reps = null, durationSeconds = 60))
    val saved = book.save(updated.withExercise(0, timed))
    check(file.readText().contains("version=3"))
    check(WorkoutBook(dir).workouts == listOf(checked, saved))
    val encoded = file.readText()
    val hold = "BW,,,true,60"
    check(hold in encoded)
    for (invalid in listOf(
        "BW,,,true,", "BW,,1,true,0", "BW,,,true,6000", "BW,,,true,no", "BW,,,true,+1",
        "BW,,x,true,30", "BW,,,bad,30", "BW,,10,true", "BW,,10,true,1,2"
    )) {
        check(runCatching { WorkoutFile.decode(1, encoded.replace(hold, invalid).toByteArray()) }.isFailure)
    }
    book.save(updated)
    check(file.readText().contains("version=2") && WorkoutBook(dir).workouts == listOf(checked, updated))
}

private fun testCalendarAfterEdits(dir: File) {
    val day = LocalDate.of(2028, 2, 29)
    val rows = Exercise("Rows", "Pause", listOf(Lift("32", LoadUnit.KG, 6, completed = true)))
    val book = WorkoutBook(dir)
    val first = book.save(Workout(day = day, exercises = listOf(rows)))
    val second = book.save(first.duplicateOn(day))
    fun reopened() = WorkoutBook(dir).workouts
    check(reopened().dayProgress(day) == DayProgress.PLANNED)
    book.save(second.withExercise(0, rows))
    check(reopened().dayProgress(day) == DayProgress.COMPLETE)
    val edited = book.save(first.duplicateExercise(0).withExercise(0, rows.duplicateSet(0)))
    check(reopened().single { it.id == first.id } == edited)
    check(reopened().exerciseNames() == listOf("Rows"))
    check(reopened().dayProgress(day) == DayProgress.PLANNED)
    val moved = book.save(edited.copy(day = day.plusDays(1)))
    check(reopened().dayProgress(day) == DayProgress.COMPLETE)
    check(reopened().dayProgress(moved.day) == DayProgress.PLANNED)
    book.delete(moved)
    check(reopened().dayProgress(moved.day) == DayProgress.EMPTY)
}

internal fun testWorkoutBook() {
    val temp = Files.createTempDirectory("gym-test").toFile()
    try {
        testUpgradeAndCompletion(File(temp, "legacy"))
        testCalendarAfterEdits(File(temp, "calendar"))
        val dir = File(temp, "workouts")
        val book = WorkoutBook(dir)
        val day = LocalDate.of(2026, 12, 25)
        val exercise = Exercise("Pull-ups", "Slow eccentric", listOf(
            Lift("", LoadUnit.BW, 12), Lift("12.125", LoadUnit.KG, 6), Lift("30", LoadUnit.LB, 5)
        ))
        val first = book.save(Workout(day = day, title = "Legs", note = "  line 1\n=:#λ\\\n\t2 × 8",
            exercises = listOf(exercise, Exercise("Air squats"))))
        val other = book.save(Workout(day = day, title = "Second"))
        val earlier = book.save(Workout(day = day.minusDays(1)))
        check(first.id > 0 && other.id > first.id)
        check(WorkoutBook(dir).workouts == listOf(other, first, earlier))
        val edited = book.save(first.copy(day = day.plusDays(1), title = "Back"))
        check(edited.id == first.id)
        check(WorkoutBook(dir).workouts == listOf(edited, other, earlier))
        book.delete(other)
        check(WorkoutBook(dir).workouts == listOf(edited, earlier))
        check(runCatching { book.save(other) }.exceptionOrNull() is IOException)
        val bad = File(dir, "${earlier.id + 1}.workout")
        bad.writeText("bad")
        File(dir, "writing.tmp").writeText("incomplete")
        val reopened = WorkoutBook(dir)
        check(reopened.unreadable == 1 && reopened.workouts == listOf(edited, earlier))
        val next = reopened.save(Workout(day = day))
        check(next.id > earlier.id + 1 && bad.readText() == "bad")
        // Simulate an unavailable storage directory. Never show a failed update as saved.
        val moved = File(temp, "moved")
        check(dir.renameTo(moved))
        check(runCatching { reopened.save(edited.copy(title = "Lost")) }.exceptionOrNull() is IOException)
        check(runCatching { reopened.delete(edited) }.exceptionOrNull() is IOException)
        check(reopened.workouts == WorkoutBook(moved).workouts)
        check(reopened.workouts.first() == edited)
    } finally {
        temp.deleteRecursively()
    }
}
