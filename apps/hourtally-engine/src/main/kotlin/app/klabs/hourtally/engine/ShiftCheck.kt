package app.klabs.hourtally.engine

import java.time.Instant

enum class ShiftProblem { END_NOT_AFTER_START, BREAK_TOO_LONG, LONGER_THAN_24H, OVERLAPS_ANOTHER }

object ShiftCheck {
    /** [others] are the start and end times of the same job's other shifts. */
    fun problems(shift: WorkShift, others: List<Pair<Instant, Instant>>): List<ShiftProblem> = buildList {
        if (!shift.end.isAfter(shift.start)) {
            add(ShiftProblem.END_NOT_AFTER_START)
            return@buildList
        }
        val elapsed = PayEngine.elapsedMinutes(shift)
        if (shift.breakMinutes >= elapsed.coerceAtLeast(1)) add(ShiftProblem.BREAK_TOO_LONG)
        if (elapsed > 24 * 60) add(ShiftProblem.LONGER_THAN_24H)
        if (others.any { (s, e) -> s < shift.end && e > shift.start }) add(ShiftProblem.OVERLAPS_ANOTHER)
    }
}
