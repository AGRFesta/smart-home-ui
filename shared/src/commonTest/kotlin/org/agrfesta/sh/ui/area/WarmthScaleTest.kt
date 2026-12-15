package org.agrfesta.sh.ui.area

import io.kotest.matchers.shouldBe
import kotlin.test.Test

class WarmthScaleTest {

    @Test
    fun `a temperature goes from 0 at the coldest of the week to 1 at the warmest`() {
        // Given
        val scale = WarmthScale(listOf(19.0, 17.0, 21.0, 19.0))

        // When
        val warmth = listOf(17.0, 18.0, 19.0, 21.0).associateWith { scale.of(it) }

        // Then
        warmth shouldBe mapOf(17.0 to 0f, 18.0 to 0.25f, 19.0 to 0.5f, 21.0 to 1f)
    }

    @Test
    fun `a week with a single temperature is in the middle`() {
        // Given
        val scale = WarmthScale(listOf(19.0, 19.0))

        // When
        val warmth = scale.of(19.0)

        // Then
        warmth shouldBe 0.5f
    }
}
