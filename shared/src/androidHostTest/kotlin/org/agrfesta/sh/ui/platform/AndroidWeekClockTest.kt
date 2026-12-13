package org.agrfesta.sh.ui.platform

import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.test.Test

class AndroidWeekClockTest {

    @Test
    fun `gives each day of the week and the time of the calendar`() {
        // Given
        val fromMonday = (14..20).map { GregorianCalendar(2026, Calendar.DECEMBER, it, 21, 45) }

        // When
        val moments = fromMonday.map { calendar -> AndroidWeekClock { calendar }.now() }

        // Then
        moments shouldBe Weekday.entries.map { WeekMoment(it, TimeOfDay(21, 45)) }
    }
}
