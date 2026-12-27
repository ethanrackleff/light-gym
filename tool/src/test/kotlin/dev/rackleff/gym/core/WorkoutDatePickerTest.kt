package dev.rackleff.gym.core

import java.nio.file.Files
import java.time.LocalDate
import java.time.YearMonth

internal fun testWorkoutDatePicker() {
    // A complete Gregorian cycle covers every weekday offset and leap-year rule.
    for (year in 2000..2399) for (month in 1..12) {
        val visible = YearMonth.of(year, month)
        val grid = WorkoutMonth(visible, emptyList())
        var next = 1
        for (week in 0..5) for (column in 0..6) {
            val day = grid.dayAt(week, column) ?: continue
            check(day == visible.atDay(next++))
            check(day.dayOfWeek.value % 7 == column)
        }
        check(next == visible.lengthOfMonth() + 1)
    }

    val dir = Files.createTempDirectory("gym-dates").toFile()
    try {
        testDateChange(WorkoutBook(dir)) { WorkoutBook(dir).workouts }
    } finally {
        dir.deleteRecursively()
    }
}

private fun testDateChange(book: WorkoutBook, reopen: () -> List<Workout>) {
    val saved = book.save(Workout(
        day = LocalDate.of(2028, 2, 29), title = "Core", note = "Mat",
        exercises = listOf(Exercise("Plank", sets = listOf(
            Lift("", LoadUnit.BW, reps = null, completed = true, durationSeconds = 60),
        ))),
    ))
    val leapMonth = WorkoutMonth(YearMonth.from(saved.day), reopen())
    check(leapMonth.dayAt(0, 0) == null)
    check(leapMonth.dayAt(4, 2) == saved.day)
    check(leapMonth.dayAt(4, 3) == null)
    check(leapMonth.progressOn(saved.day) == DayProgress.COMPLETE)

    // Tapping a sixth-row day already containing a planned workout can move the original there.
    val target = LocalDate.of(2028, 12, 31)
    val other = book.save(saved.duplicateOn(target))
    val december = WorkoutMonth(YearMonth.from(target), reopen())
    val picked = checkNotNull(december.dayAt(5, 0))
    check(picked == target && december.dayAt(5, 1) == null)
    check(december.progressOn(picked) == DayProgress.PLANNED)
    check(reopen() == listOf(other, saved))
    book.save(saved.copy(day = picked))
    val after = reopen()
    check(after.size == 2 && other in after)
    check(after.single { it.id == saved.id } == saved.copy(day = target))
    check(WorkoutMonth(YearMonth.from(saved.day), after).progressOn(saved.day) == DayProgress.EMPTY)
    check(WorkoutMonth(YearMonth.from(target), after).progressOn(target) == DayProgress.PLANNED)
    check(WorkoutMonth(YearMonth.of(2029, 1), after).dayAt(0, 1) == target.plusDays(1))
}
