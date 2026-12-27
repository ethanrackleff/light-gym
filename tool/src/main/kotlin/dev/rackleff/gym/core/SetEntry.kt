package dev.rackleff.gym.core

private val repCount = Regex("[0-9]{1,4}")
private val decimalWeight = Regex("[0-9]{1,4}(\\.[0-9]{0,3})?|\\.[0-9]{1,3}")

/** Validate text from the SDK editor without rounding small plates or changing a planned set's status. */
fun parseLift(
    weight: String,
    unit: LoadUnit,
    reps: String,
    completed: Boolean,
    durationSeconds: Int? = null,
): Lift? {
    if (durationSeconds != null && durationSeconds !in 1..MAX_DURATION_SECONDS) return null
    val count = if (reps.isBlank() && durationSeconds != null) null
        else reps.trim().takeIf(repCount::matches)?.toInt() ?: return null
    if (count == 0) return null
    if (unit == LoadUnit.BW) return Lift("", unit, count, completed, durationSeconds)

    val decimal = weight.trim().replace(',', '.')
    if (!decimalWeight.matches(decimal)) return null
    val value = decimal.toBigDecimal()
    if (value.signum() <= 0) return null
    return Lift(value.stripTrailingZeros().toPlainString(), unit, count, completed, durationSeconds)
}
