package org.agrfesta.sh.ui.area

import org.agrfesta.sh.ui.api.HeatingInterval
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday

private val StartOfDay = TimeOfDay(0, 0)
private val EndOfDay = TimeOfDay(24, 0)

/** A part of one day with the same temperature: [start] is included, [end] is excluded. */
data class ScheduleSpan(val start: TimeOfDay, val end: TimeOfDay, val temperature: Double) {
    operator fun contains(time: TimeOfDay): Boolean = time >= start && time < end
}

data class DaySchedule(val day: Weekday, val spans: List<ScheduleSpan>)

/** The spans of the [day], which cover it from 00:00 to 24:00 without gaps. */
fun HeatingSchedule.spansOf(day: Weekday): List<ScheduleSpan> {
    // The backend orders the intervals by their first day of the week, not by the time they have on this day.
    val active = (nightContinuingInto(day) + startingOn(day)).sortedBy { it.start }
    return buildList {
        var covered = StartOfDay
        active.forEach { span ->
            if (covered < span.start) add(ScheduleSpan(covered, span.start, defaultTemperature))
            add(span)
            covered = span.end
        }
        if (covered < EndOfDay) add(ScheduleSpan(covered, EndOfDay, defaultTemperature))
    }
}

private fun HeatingSchedule.startingOn(day: Weekday) = intervals
    .filter { day in it.days }
    .map { ScheduleSpan(it.startTime, if (it.crossesMidnight()) EndOfDay else it.endTime, it.temperature) }

private fun HeatingSchedule.nightContinuingInto(day: Weekday) = intervals
    .filter { it.crossesMidnight() && it.endTime > StartOfDay && day.previous() in it.days }
    .map { ScheduleSpan(StartOfDay, it.endTime, it.temperature) }

private fun HeatingInterval.crossesMidnight() = endTime < startTime

internal fun Weekday.plusDays(days: Int) = Weekday.entries[(ordinal + days) % 7]

/** The other six days of the week, starting from the day after this one. */
fun Weekday.otherDays(): List<Weekday> = (1..6).map { plusDays(it) }

private fun Weekday.previous() = plusDays(6)
