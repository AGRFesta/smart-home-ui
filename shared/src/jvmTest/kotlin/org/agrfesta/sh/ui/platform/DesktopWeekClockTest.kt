package org.agrfesta.sh.ui.platform

import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test

class DesktopWeekClockTest {

    @Test
    fun `gives the day and the time in the time zone of the device`() {
        // Given
        val saturdayNightInUtc = Instant.parse("2026-12-12T23:30:00Z")
        val sut = DesktopWeekClock(Clock.fixed(saturdayNightInUtc, ZoneId.of("Europe/Rome")))

        // When
        val now = sut.now()

        // Then
        now shouldBe WeekMoment(Weekday.SUNDAY, TimeOfDay(0, 30))
    }
}
