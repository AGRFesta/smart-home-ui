package org.agrfesta.sh.ui.platform

import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday

data class WeekMoment(val day: Weekday, val time: TimeOfDay)

/** The current moment of the week, in the time zone of the device. */
fun interface WeekClock {
    fun now(): WeekMoment
}
