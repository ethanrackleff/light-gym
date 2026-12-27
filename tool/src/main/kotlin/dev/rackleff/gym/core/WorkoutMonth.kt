package dev.rackleff.gym.core

import java.time.LocalDate
import java.time.YearMonth

/** Both calendar views show six Sunday-first weeks, with blanks outside this month. */
internal class WorkoutMonth(private val month: YearMonth, workouts: List<Workout>) {
    private val offset = month.atDay(1).dayOfWeek.value % 7
    private val progress = workouts.filter { YearMonth.from(it.day) == month }
        .groupBy { it.day }
        .mapValues { (day, entries) -> entries.dayProgress(day) }

    fun dayAt(week: Int, column: Int): LocalDate? {
        val number = week * 7 + column + 1 - offset
        return if (number in 1..month.lengthOfMonth()) month.atDay(number) else null
    }

    fun progressOn(day: LocalDate) = progress[day] ?: DayProgress.EMPTY
}
