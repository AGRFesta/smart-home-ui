package org.agrfesta.sh.ui.platform

import java.util.Calendar
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday

// java.time needs Android 8, while the app supports Android 7.
class AndroidWeekClock(private val calendar: () -> Calendar = Calendar::getInstance) : WeekClock {
    override fun now(): WeekMoment {
        val now = calendar()
        // A calendar counts the days from Sunday, which is 1.
        val day = Weekday.entries[(now.get(Calendar.DAY_OF_WEEK) + 5) % 7]
        return WeekMoment(day, TimeOfDay(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)))
    }
}
