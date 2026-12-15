package org.agrfesta.sh.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.FieldResult.Failure
import org.agrfesta.sh.ui.api.FieldResult.Success
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HumidityMeasurements
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_water_drop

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

/** The measured temperature is known and lower than the target: only then the target is in the colour of heating. */
internal fun HeatingMeasurements.isBelowTarget(): Boolean {
    val current = (currentTemperature as? Success)?.value ?: return false
    val target = (targetTemperature as? Success)?.value ?: return false
    return current < target
}

/**
 * The measured temperature of an area, or the warning in its place. The warning is drawn in [warningStyle]: as tall
 * as the large temperature it would dwarf the other warnings of the row.
 */
@Composable
internal fun CurrentTemperature(
    currentTemperature: FieldResult<Double?>,
    style: TextStyle,
    warningStyle: TextStyle = style,
    modifier: Modifier = Modifier,
) {
    when (currentTemperature) {
        is Failure -> FieldWarning(
            tag = "temperature_warning",
            description = "Temperatura non disponibile",
            style = warningStyle
        )
        is Success -> MeasurementValue(
            name = "Temperatura",
            value = currentTemperature.value?.let { "$it°" },
            style = style,
            modifier = modifier
        )
    }
}

/** The target temperature of an area, or the warning in its place. */
@Composable
internal fun TargetTemperatureValue(
    targetTemperature: FieldResult<Double?>,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    when (targetTemperature) {
        is Failure -> FieldWarning(tag = "target_temperature_warning", description = "Obiettivo non disponibile", style = style)
        is Success -> MeasurementValue(
            name = "Obiettivo",
            value = "${targetTemperature.value}°",
            style = style,
            color = color,
            modifier = modifier
        )
    }
}

/**
 * A value that a screen reader says after its [name], such as "Umidità 45%".
 * A null [value] is absent: the screen shows a dash, and a screen reader says "Umidità assente".
 */
@Composable
private fun MeasurementValue(
    name: String,
    value: String?,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    modifier: Modifier = Modifier,
) {
    Text(
        text = value ?: "─",
        style = style,
        color = color,
        modifier = modifier.semantics { contentDescription = "$name ${value ?: "assente"}" }
    )
}
