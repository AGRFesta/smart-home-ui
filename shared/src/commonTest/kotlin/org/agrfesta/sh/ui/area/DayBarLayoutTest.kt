package org.agrfesta.sh.ui.area

import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.TimeOfDay
import kotlin.test.Test

class DayBarLayoutTest {

    @Test
    fun `a span shorter than the gap between spans has no width, never a negative one`() {
        // Given
        val shortSpan = ScheduleSpan(TimeOfDay(7, 0), TimeOfDay(7, 10), 21.0)
        val spans = listOf(
            ScheduleSpan(TimeOfDay(0, 0), TimeOfDay(7, 0), 19.0),
            shortSpan,
            ScheduleSpan(TimeOfDay(7, 10), TimeOfDay(24, 0), 19.0)
        )

        // When
        val extents = spanExtents(spans, barWidth = 144f, gap = 2f)

        // Then: 144 px is 10 minutes a pixel, so the span lasts 1 px, less than the 2 px of the gap.
        extents[spans.indexOf(shortSpan)] shouldBe SpanExtent(start = 43f, width = 0f)
    }
}
