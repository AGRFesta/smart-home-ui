package org.agrfesta.sh.ui.area

import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.HeatingInterval
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import kotlin.test.Test

class DayScheduleTest {

    @Test
    fun `a day without intervals is one span at the default temperature`() {
        // Given
        val schedule = HeatingSchedule(defaultTemperature = 19.0, intervals = emptyList())

        // When
        val spans = schedule.spansOf(Weekday.SATURDAY)

        // Then
        spans shouldBe listOf(span("00:00", "24:00", 19.0))
    }

    @Test
    fun `an interval splits its day, with the default before and after`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(interval("08:30", "11:00", 21.0, Weekday.SATURDAY))
        )

        // When
        val spans = schedule.spansOf(Weekday.SATURDAY)

        // Then
        spans shouldBe listOf(
            span("00:00", "08:30", 19.0),
            span("08:30", "11:00", 21.0),
            span("11:00", "24:00", 19.0)
        )
    }

    @Test
    fun `an interval does not appear on a day it does not declare`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(interval("08:30", "11:00", 21.0, Weekday.SATURDAY, Weekday.SUNDAY))
        )

        // When
        val spans = schedule.spansOf(Weekday.WEDNESDAY)

        // Then
        spans shouldBe listOf(span("00:00", "24:00", 19.0))
    }

    @Test
    fun `an interval that crosses midnight ends at 24 on the day it starts`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(interval("23:00", "07:00", 17.0, Weekday.FRIDAY))
        )

        // When
        val spans = schedule.spansOf(Weekday.FRIDAY)

        // Then
        spans shouldBe listOf(
            span("00:00", "23:00", 19.0),
            span("23:00", "24:00", 17.0)
        )
    }

    @Test
    fun `a night started the day before covers the morning`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(
                interval("23:00", "07:00", 17.0, Weekday.FRIDAY),
                interval("08:30", "11:00", 21.0, Weekday.SATURDAY, Weekday.SUNDAY)
            )
        )

        // When
        val spans = schedule.spansOf(Weekday.SATURDAY)

        // Then
        spans shouldBe listOf(
            span("00:00", "07:00", 17.0),
            span("07:00", "08:30", 19.0),
            span("08:30", "11:00", 21.0),
            span("11:00", "24:00", 19.0)
        )
    }

    @Test
    fun `an interval that ends at 00 does not continue into the day after`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(interval("22:00", "00:00", 17.0, Weekday.FRIDAY))
        )

        // When
        val friday = schedule.spansOf(Weekday.FRIDAY)
        val saturday = schedule.spansOf(Weekday.SATURDAY)

        // Then
        friday shouldBe listOf(
            span("00:00", "22:00", 19.0),
            span("22:00", "24:00", 17.0)
        )
        saturday shouldBe listOf(span("00:00", "24:00", 19.0))
    }

    @Test
    fun `a Sunday night covers the morning of Monday`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(interval("23:00", "07:00", 17.0, Weekday.SUNDAY))
        )

        // When
        val spans = schedule.spansOf(Weekday.MONDAY)

        // Then
        spans shouldBe listOf(
            span("00:00", "07:00", 17.0),
            span("07:00", "24:00", 19.0)
        )
    }

    @Test
    fun `the intervals of a day are in time order, even when the schedule lists them by their first day`() {
        // Given
        val schedule = HeatingSchedule(
            defaultTemperature = 19.0,
            intervals = listOf(
                interval("18:00", "22:00", 20.0, Weekday.MONDAY, Weekday.SATURDAY),
                interval("08:30", "11:00", 21.0, Weekday.SATURDAY)
            )
        )

        // When
        val spans = schedule.spansOf(Weekday.SATURDAY)

        // Then
        spans shouldBe listOf(
            span("00:00", "08:30", 19.0),
            span("08:30", "11:00", 21.0),
            span("11:00", "18:00", 19.0),
            span("18:00", "22:00", 20.0),
            span("22:00", "24:00", 19.0)
        )
    }

    @Test
    fun `the other days start from tomorrow and go on past Sunday`() {
        // Given
        val today = Weekday.SATURDAY

        // When
        val days = today.otherDays()

        // Then
        days shouldBe listOf(
            Weekday.SUNDAY,
            Weekday.MONDAY,
            Weekday.TUESDAY,
            Weekday.WEDNESDAY,
            Weekday.THURSDAY,
            Weekday.FRIDAY
        )
    }

    @Test
    fun `a span is in progress from its start, included, to its end, excluded`() {
        // Given
        val span = span("08:30", "11:00", 21.0)

        // When
        val inProgress = listOf("08:29", "08:30", "09:15", "10:59", "11:00").associateWith { time(it) in span }

        // Then
        inProgress shouldBe mapOf(
            "08:29" to false,
            "08:30" to true,
            "09:15" to true,
            "10:59" to true,
            "11:00" to false
        )
    }

    private fun interval(start: String, end: String, temperature: Double, vararg days: Weekday) = HeatingInterval(
        temperature = temperature,
        startTime = time(start),
        endTime = time(end),
        days = days.toList()
    )

    private fun span(start: String, end: String, temperature: Double) =
        ScheduleSpan(start = time(start), end = time(end), temperature = temperature)

    private fun time(text: String) = text.split(":").let { (hour, minute) -> TimeOfDay(hour.toInt(), minute.toInt()) }
}
