package dev.rackleff.gym.core

/** Zero is the cleared draft. A cancelled screen never returns a draft. */
internal data class DurationEntry(val totalSeconds: Int = 0) {
    init { require(totalSeconds in 0..MAX_DURATION_SECONDS) }

    val minutes get() = totalSeconds / 60
    val seconds get() = totalSeconds % 60
    val durationSeconds get() = totalSeconds.takeIf { it > 0 }

    // Change only the selected row, including when it wraps.
    fun stepMinutes(delta: Int) = DurationEntry((minutes + delta).mod(MAX_DURATION_SECONDS / 60 + 1) * 60 + seconds)
    fun stepSeconds(delta: Int) = DurationEntry(minutes * 60 + (seconds + delta).mod(60))
}
