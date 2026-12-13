package org.agrfesta.sh.ui.platform

import java.time.Clock
import java.time.LocalDateTime
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday

class DesktopWeekClock(private val clock: Clock = Clock.systemDefaultZone()) : WeekClock {
    override fun now(): WeekMoment {
        val now = LocalDateTime.now(clock)
        return WeekMoment(Weekday.valueOf(now.dayOfWeek.name), TimeOfDay(now.hour, now.minute))
    }
}
