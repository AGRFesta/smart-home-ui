package org.agrfesta.sh.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.FieldResult.Failure
import org.agrfesta.sh.ui.api.FieldResult.Success
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HumidityMeasurements
import org.agrfesta.sh.ui.theme.heating
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_water_drop

// Tight enough to keep two temperatures with two decimals on one line in a 160 dp card.
private val ArrowSpacing = 2.dp

@Composable
internal fun HumidityRow(humidity: HumidityMeasurements) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TextIcon(icon = Res.drawable.ic_water_drop, style = MaterialTheme.typography.bodyMedium)
        when (val relative = humidity.relative) {
            is Failure -> FieldWarning(
                tag = "humidity_warning",
                description = "Umidità non disponibile",
                style = MaterialTheme.typography.bodyMedium
            )
            is Success -> MeasurementValue(
                name = "Umidità",
                value = relative.value?.let { "${(it * 100).roundToInt()}%" }
            )
        }
    }
}

@Composable
internal fun TemperatureRow(heating: HeatingMeasurements, heatingActive: Boolean) {
    // Arrow and target wrap together when the card is too narrow for both temperatures.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ArrowSpacing),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (val currentTemperature = heating.currentTemperature) {
                is Failure -> FieldWarning(
                    tag = "temperature_warning",
                    description = "Temperatura non disponibile",
                    style = MaterialTheme.typography.bodyMedium
                )
                is Success -> MeasurementValue(name = "Temperatura", value = currentTemperature.value?.let { "$it°" })
            }
        }
        if (heatingActive && heating.targetTemperature != Success(null)) {
            TargetTemperature(targetTemperature = heating.targetTemperature)
        }
    }
}

@Composable
private fun TargetTemperature(targetTemperature: FieldResult<Double?>) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ArrowSpacing)
    ) {
        // The value after it names itself: a screen reader has nothing to add for the arrow.
        Text(
            text = "→",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("target_arrow").clearAndSetSemantics {}
        )
        when (targetTemperature) {
            is Failure -> FieldWarning(
                tag = "target_temperature_warning",
                description = "Obiettivo non disponibile",
                style = MaterialTheme.typography.bodyMedium
            )
            is Success -> MeasurementValue(
                name = "Obiettivo",
                value = "${targetTemperature.value}°",
                color = MaterialTheme.colorScheme.heating
            )
        }
    }
}

/**
 * A value that a screen reader says after its [name], such as "Umidità 45%".
 * A null [value] is absent: the screen shows a dash, and a screen reader says "Umidità assente".
 */
@Composable
private fun MeasurementValue(name: String, value: String?, color: Color = Color.Unspecified) {
    Text(
        text = value ?: "─",
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.semantics { contentDescription = "$name ${value ?: "assente"}" }
    )
}
