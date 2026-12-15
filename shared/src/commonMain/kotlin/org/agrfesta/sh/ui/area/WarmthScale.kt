package org.agrfesta.sh.ui.area

/** Where a temperature stands among the [temperatures] of a week: 0 is the coldest, 1 the warmest. */
class WarmthScale(temperatures: Collection<Double>) {
    private val coldest = temperatures.min()
    private val warmest = temperatures.max()

    fun of(temperature: Double): Float =
        if (warmest == coldest) MIDDLE else ((temperature - coldest) / (warmest - coldest)).toFloat()

    private companion object {
        const val MIDDLE = 0.5f
    }
}
