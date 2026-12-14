package org.agrfesta.sh.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.FieldResult.Failure
import org.agrfesta.sh.ui.api.FieldResult.Success
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HumidityMeasurements
import org.agrfesta.sh.ui.theme.heating

// Tight enough to keep two temperatures with two decimals on one line in a 160 dp card.
private val ArrowSpacing = 2.dp

@Composable
internal fun HumidityRow(humidity: HumidityMeasurements) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = "💧", style = MaterialTheme.typography.bodyMedium)
        when (val relative = humidity.relative) {
            is Failure -> FieldWarning(tag = "humidity_warning")
            is Success -> Text(
                text = if (relative.value != null) "${(relative.value * 100).roundToInt()}%" else "─",
                style = MaterialTheme.typography.bodyMedium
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
            Text(text = "🌡", style = MaterialTheme.typography.bodyMedium)
            when (val currentTemperature = heating.currentTemperature) {
                is Failure -> FieldWarning(tag = "temperature_warning")
                is Success -> Text(
                    text = currentTemperature.value?.let { "$it°" } ?: "─",
                    style = MaterialTheme.typography.bodyMedium
                )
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
        Text(text = "→", style = MaterialTheme.typography.bodyMedium)
        when (targetTemperature) {
            is Failure -> FieldWarning(tag = "target_temperature_warning")
            is Success -> Text(
                text = "${targetTemperature.value}°",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.heating
            )
        }
    }
}
