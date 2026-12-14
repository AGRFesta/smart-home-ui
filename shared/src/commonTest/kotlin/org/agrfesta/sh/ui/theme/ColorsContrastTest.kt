package org.agrfesta.sh.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.floats.shouldBeGreaterThanOrEqual
import kotlin.test.Test

class ColorsContrastTest {

    @Test
    fun `should keep every text readable on its background in light mode`() {
        // Given
        val colors = LightColors

        // When
        val contrasts = colors.textContrasts()

        // Then
        contrasts.shouldAllBeReadable()
    }

    @Test
    fun `should keep every text readable on its background in dark mode`() {
        // Given
        val colors = DarkColors

        // When
        val contrasts = colors.textContrasts()

        // Then
        contrasts.shouldAllBeReadable()
    }

    /** The contrast of every text with its background, by the name of the text. */
    private fun ColorScheme.textContrasts(): Map<String, Float> {
        val screenAndDialog = mapOf("screen" to surface, "dialog" to surfaceContainerHigh)
        val texts = mapOf(
            "text" to onSurface,
            "secondary text" to onSurfaceVariant,
            "text button" to primary,
            "heating value" to heating,
            "problem" to error
        )
        return buildMap {
            screenAndDialog.forEach { (place, background) ->
                texts.forEach { (text, color) -> put("$text on the $place", contrast(color, background)) }
            }
            put("label of a filled button", contrast(onPrimary, primary))
            put("label on the secondary colour", contrast(onSecondary, secondary))
            put("label on the heating colour", contrast(onTertiary, heating))
            put("label on the problem colour", contrast(onError, error))
            put("text on the neutral container", contrast(onPrimaryContainer, primaryContainer))
            put("text on the secondary container", contrast(onSecondaryContainer, secondaryContainer))
            put("heating value on its container", contrast(onTertiaryContainer, tertiaryContainer))
            put("problem on its container", contrast(onErrorContainer, errorContainer))
            put("secondary text on the neutral surface", contrast(onSurfaceVariant, surfaceVariant))
            put("text on the highest container", contrast(onSurface, surfaceContainerHighest))
            put("text on the inverse surface", contrast(inverseOnSurface, inverseSurface))
        }
    }

    private fun contrast(first: Color, second: Color): Float {
        val (darker, lighter) = listOf(first.luminance(), second.luminance()).sorted()
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun Map<String, Float>.shouldAllBeReadable() = assertSoftly {
        forEach { (text, contrast) -> withClue(text) { contrast shouldBeGreaterThanOrEqual 4.5f } }
    }
}
