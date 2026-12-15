package org.agrfesta.sh.ui.area

import io.kotest.matchers.shouldBe
import kotlin.test.Test
import org.agrfesta.sh.ui.api.HeatingInterval
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.platform.WeekMoment

class ScheduleChangeTest {

    @Test
    fun `a schedule without intervals never changes`() {
        // Given
        val schedule = HeatingSchedule(defaultTemperature = 19.0, intervals = emptyList())

        // When
        val change = schedule.nextChangeAfter(WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)))

        // Then
        change shouldBe null
    }

    @Test
    fun `the next change is the end of the span in progress, on the same day`() {
        // Given
        val now = WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15))

        // When
        val change = aWeekendSchedule.nextChangeAfter(now)

        // Then
        change shouldBe ScheduleChange(daysAhead = 0, time = TimeOfDay(11, 0))
    }

    @Test
    fun `a span that goes on after midnight at the same temperature is not a change`() {
        // Given
        val now = WeekMoment(Weekday.SATURDAY, TimeOfDay(12, 0))

        // When
        val change = aWeekendSchedule.nextChangeAfter(now)

        // Then
        change shouldBe ScheduleChange(daysAhead = 1, time = TimeOfDay(8, 30))
    }

    @Test
    fun `the next change can be several days ahead`() {
        // Given
        val now = WeekMoment(Weekday.SUNDAY, TimeOfDay(12, 0))

        // When
        val change = aWeekendSchedule.nextChangeAfter(now)

        // Then
        change shouldBe ScheduleChange(daysAhead = 5, time = TimeOfDay(23, 0))
    }

    @Test
    fun `the next change can be on the same day of the next week`() {
        // Given
        val saturdayMorning = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(HeatingInterval(21.0, TimeOfDay(8, 30), TimeOfDay(11, 0), listOf(Weekday.SATURDAY)))
        )
        val now = WeekMoment(Weekday.SATURDAY, TimeOfDay(12, 0))

        // When
        val change = saturdayMorning.nextChangeAfter(now)

        // Then
        change shouldBe ScheduleChange(daysAhead = 7, time = TimeOfDay(8, 30))
    }

    // 17° on Friday from 23:00 to 07:00, 21° on Saturday and Sunday from 08:30 to 11:00, 19° otherwise.
    private val aWeekendSchedule = HeatingSchedule(
        defaultTemperature = 19.0,
        intervals = listOf(
            HeatingInterval(17.0, TimeOfDay(23, 0), TimeOfDay(7, 0), listOf(Weekday.FRIDAY)),
            HeatingInterval(21.0, TimeOfDay(8, 30), TimeOfDay(11, 0), listOf(Weekday.SATURDAY, Weekday.SUNDAY))
        )
    )
}
