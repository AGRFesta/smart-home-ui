package org.agrfesta.sh.ui.area

internal const val MINUTES_IN_A_DAY = 24 * 60

/** Where a span is drawn on a bar: from [start], [width] wide. */
data class SpanExtent(val start: Float, val width: Float)

/**
 * Where each of the [spans] of a day is drawn on a bar [barWidth] wide, from 00:00 to 24:00, each as wide as it
 * lasts, with a [gap] between two spans. A span shorter than the gap has no width.
 */
fun spanExtents(spans: List<ScheduleSpan>, barWidth: Float, gap: Float): List<SpanExtent> {
    val halfGap = gap / 2
    return spans.mapIndexed { i, span ->
        val start = barWidth * span.start.minutes / MINUTES_IN_A_DAY + if (i > 0) halfGap else 0f
        val end = barWidth * span.end.minutes / MINUTES_IN_A_DAY - if (i < spans.lastIndex) halfGap else 0f
        SpanExtent(start, (end - start).coerceAtLeast(0f))
    }
}
