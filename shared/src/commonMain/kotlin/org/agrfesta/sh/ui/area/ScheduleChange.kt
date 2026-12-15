package org.agrfesta.sh.ui.area

import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.platform.WeekMoment

/** The moment the schedule changes temperature: [daysAhead] days after today, at [time]. */
data class ScheduleChange(val daysAhead: Int, val time: TimeOfDay)

/**
 * The first moment after [now] at which the temperature of the schedule differs from the one in progress, or null
 * when it never does. The search goes up to the same day of the next week, as the schedule repeats every week.
 */
fun HeatingSchedule.nextChangeAfter(now: WeekMoment): ScheduleChange? {
    val temperature = spansOf(now.day).first { now.time in it }.temperature
    return (0..DAYS_IN_A_WEEK).firstNotNullOfOrNull { daysAhead ->
        spansOf(now.day.plusDays(daysAhead))
            .filter { daysAhead > 0 || it.start > now.time }
            .firstOrNull { it.temperature != temperature }
            ?.let { ScheduleChange(daysAhead = daysAhead, time = it.start) }
    }
}

private const val DAYS_IN_A_WEEK = 7
