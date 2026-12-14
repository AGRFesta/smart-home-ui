package org.agrfesta.sh.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.outfit_light
import smart_home_ui.shared.generated.resources.outfit_medium
import smart_home_ui.shared.generated.resources.outfit_regular

// One file for each weight: a single variable font needs Android 8, and the app runs from Android 7.
// The license of the font is in composeResources/files.
@Composable
private fun outfit() = FontFamily(
    Font(Res.font.outfit_light, FontWeight.Light),
    Font(Res.font.outfit_regular, FontWeight.Normal),
    Font(Res.font.outfit_medium, FontWeight.Medium),
)

/** The sizes and the weights of Material, with the font of the app. */
@Composable
internal fun pikestaTypography(): Typography {
    val family = outfit()
    // "tnum": all digits are equally wide, so that times and temperatures stay in columns.
    fun TextStyle.inOutfit() = copy(fontFamily = family, fontFeatureSettings = "tnum")
    return with(Typography()) {
        Typography(
            displayLarge = displayLarge.inOutfit().copy(fontWeight = FontWeight.Light),
            displayMedium = displayMedium.inOutfit().copy(fontWeight = FontWeight.Light),
            displaySmall = displaySmall.inOutfit().copy(fontWeight = FontWeight.Light),
            headlineLarge = headlineLarge.inOutfit(),
            headlineMedium = headlineMedium.inOutfit(),
            headlineSmall = headlineSmall.inOutfit(),
            titleLarge = titleLarge.inOutfit(),
            titleMedium = titleMedium.inOutfit(),
            titleSmall = titleSmall.inOutfit(),
            bodyLarge = bodyLarge.inOutfit(),
            bodyMedium = bodyMedium.inOutfit(),
            bodySmall = bodySmall.inOutfit(),
            labelLarge = labelLarge.inOutfit(),
            labelMedium = labelMedium.inOutfit(),
            labelSmall = labelSmall.inOutfit(),
        )
    }
}
