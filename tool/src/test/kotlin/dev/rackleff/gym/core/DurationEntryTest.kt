package dev.rackleff.gym.core

internal fun testDurationEntry() {
    val blank = DurationEntry()
    check(blank.durationSeconds == null)
    check(blank.stepMinutes(1).durationSeconds == 60)
    check(blank.stepSeconds(-1).durationSeconds == 59)
    check(blank.stepMinutes(-1).stepSeconds(-1).totalSeconds == MAX_DURATION_SECONDS)
    check(DurationEntry(119).stepSeconds(1).totalSeconds == 60)
    check(DurationEntry(5999).stepMinutes(1).totalSeconds == 59)
    val saved = DurationEntry(61)
    val cleared = saved.stepMinutes(-1).stepSeconds(-1)
    check(cleared.durationSeconds == null)
    check(saved.durationSeconds == 61)
    check(formatDuration(60) == "01:00")
    check(formatDuration(MAX_DURATION_SECONDS) == "99:59")
    for (seconds in 0..MAX_DURATION_SECONDS) {
        val draft = DurationEntry(seconds)
        check(draft.minutes * 60 + draft.seconds == seconds)
        check(draft.durationSeconds == seconds.takeIf { it > 0 })
        check(draft.stepMinutes(-1).stepMinutes(1) == draft)
        check(draft.stepSeconds(1).stepSeconds(-1) == draft)
    }
}
