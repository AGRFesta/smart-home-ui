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
import org.agrfesta.sh.ui.theme.heating
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_local_fire_department
import smart_home_ui.shared.generated.resources.ic_local_fire_department_error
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
 * The flame of an area where the heating is on right now, or the warning in its place: nothing when the heating is off
 * or the area has no heater.
 */
@Composable
internal fun HeaterOnSign(heaterOn: FieldResult<Boolean?>, style: TextStyle) {
    when (heaterOn) {
        is Failure -> HeaterStateWarning(style = style, description = HeaterStateUnavailable)
        is Success -> if (heaterOn.value == true) Flame(style = style, description = HeaterOnDescription)
    }
}

/** The flame with a text that explains it, only where the heating is on: a screen reader reads the two once. */
@Composable
internal fun HeaterOnLine(heaterOn: FieldResult<Boolean?>) {
    if (heaterOn != Success(true)) return
    val style = MaterialTheme.typography.bodyMedium
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Flame(style = style, description = null)
        Text(
            text = "Acceso ora",
            style = style,
            modifier = Modifier.semantics { contentDescription = HeaterOnDescription }
        )
    }
}

/** The warning with a text that explains it, only when the state of the heater is not known. */
@Composable
internal fun HeaterStateUnavailableLine(heaterOn: FieldResult<Boolean?>) {
    if (heaterOn !is Failure) return
    ErrorLine(text = HeaterStateUnavailable) {
        HeaterStateWarning(style = MaterialTheme.typography.bodyMedium, description = null)
    }
}

private const val HeaterOnDescription = "Riscaldamento acceso"
private const val HeaterStateUnavailable = "Stato del termostato non disponibile"

@Composable
private fun Flame(style: TextStyle, description: String?) {
    TextIcon(
        icon = Res.drawable.ic_local_fire_department,
        style = style,
        tint = MaterialTheme.colorScheme.heating,
        description = description
    )
}

/** A flame with an error mark: the plain warning next to the name of an area stands for its alerts. */
@Composable
private fun HeaterStateWarning(style: TextStyle, description: String?) {
    FieldWarning(
        tag = "heater_on_warning",
        description = description,
        style = style,
        icon = Res.drawable.ic_local_fire_department_error
    )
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
