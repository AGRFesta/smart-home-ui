package org.agrfesta.sh.ui.area

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.components.FieldWarning
import org.agrfesta.sh.ui.components.HumidityRow
import org.agrfesta.sh.ui.components.ReconnectingIndicator
import org.agrfesta.sh.ui.components.TemperatureRow
import org.agrfesta.sh.ui.components.TextIcon
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.theme.heating
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_arrow_back
import smart_home_ui.shared.generated.resources.ic_warning

@Composable
fun AreaDetailScreen(viewModel: AreaDetailViewModel, onBack: () -> Unit) {
    LaunchedEffect(viewModel) {
        // The area no longer exists: the user goes back without a tap.
        viewModel.closeEvent.collect { onBack() }
    }
    val uiState by viewModel.uiState.collectAsState()
    Surface {
        AreaDetailContent(uiState = uiState, onBack = onBack, onScheduleRetry = viewModel::retrySchedule)
    }
}

@Composable
fun AreaDetailContent(
    uiState: AreaDetailUiState,
    onBack: () -> Unit = {},
    onScheduleRetry: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        TitleBar(title = (uiState as? AreaDetailUiState.Success)?.area?.name.orEmpty(), onBack = onBack)
        when (uiState) {
            AreaDetailUiState.Loading -> Centered {
                CircularProgressIndicator(modifier = Modifier.testTag("area_loading_indicator"))
            }
            is AreaDetailUiState.Error -> Centered { Text(text = uiState.message) }
            is AreaDetailUiState.Success -> {
                if (uiState.connectionState == ConnectionState.Reconnecting) ReconnectingIndicator()
                AreaDetail(uiState = uiState, onScheduleRetry = onScheduleRetry)
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun AreaDetail(uiState: AreaDetailUiState.Success, onScheduleRetry: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        MeasurementsRow(
            measurements = uiState.area.measurements,
            heatingActive = uiState.heatingActive == FieldResult.Success(true)
        )
        AlertLines(activeAlerts = uiState.area.activeAlerts)
        ScheduleSection(uiState = uiState, onRetry = onScheduleRetry)
    }
}

@Composable
private fun MeasurementsRow(measurements: AreaMeasurements, heatingActive: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        measurements.humidity?.let { HumidityRow(humidity = it) }
        measurements.heating?.let { TemperatureRow(heating = it, heatingActive = heatingActive) }
    }
}

@Composable
private fun AlertLines(activeAlerts: FieldResult<List<String>>) {
    when (activeAlerts) {
        is FieldResult.Failure -> AlertLine(text = "Allerte non disponibili") {
            FieldWarning(tag = "alerts_warning", description = null, style = MaterialTheme.typography.bodyMedium)
        }
        is FieldResult.Success -> activeAlerts.value.forEach {
            AlertLine(text = alertLabel(it)) {
                TextIcon(
                    icon = Res.drawable.ic_warning,
                    style = MaterialTheme.typography.bodyMedium,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/** The [sign] says nothing to a screen reader: the text next to it already says it. */
@Composable
private fun AlertLine(text: String, sign: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        sign()
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

private fun alertLabel(type: String) = when (type) {
    "BATTERY_LOW" -> "Batteria scarica"
    else -> "Altra allerta"
}

@Composable
private fun ScheduleSection(uiState: AreaDetailUiState.Success, onRetry: () -> Unit) {
    val targetTemperature = uiState.area.measurements.heating?.targetTemperature
    if (targetTemperature == null || targetTemperature == FieldResult.Success(null)) {
        // The backend answers with a default schedule for an area without one: it would look like a real one.
        SectionMessage(text = "Nessun programma di riscaldamento in uso")
        return
    }
    when (val schedule = uiState.schedule) {
        ScheduleUiState.Loading -> CircularProgressIndicator(modifier = Modifier.testTag("schedule_loading_indicator"))
        ScheduleUiState.Unavailable -> ScheduleFailure(onRetry = onRetry)
        is ScheduleUiState.Loaded -> WeekSchedule(schedule = schedule, heatingActive = uiState.heatingActive)
    }
}

@Composable
private fun WeekSchedule(schedule: ScheduleUiState.Loaded, heatingActive: FieldResult<Boolean>) {
    if (heatingActive == FieldResult.Success(false)) {
        SectionMessage(text = "Riscaldamento spento: il programma non è in funzione")
    }
    DayName(text = "Oggi, ${schedule.today.day.label()}")
    schedule.today.spans.forEach {
        SpanRow(
            span = it,
            inProgress = it == schedule.inProgress && heatingActive == FieldResult.Success(true),
            modifier = Modifier.testTag("today_span")
        )
    }
    schedule.otherDays.forEach { (day, spans) ->
        DayName(text = day.label().replaceFirstChar { it.uppercase() })
        spans.forEach { SpanRow(span = it, inProgress = false, modifier = Modifier.testTag("other_day_span")) }
    }
}

@Composable
private fun SectionMessage(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DayName(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp).testTag("day_name").semantics { heading() }
    )
}

@Composable
private fun SpanRow(span: ScheduleSpan, inProgress: Boolean, modifier: Modifier = Modifier) {
    val color = if (inProgress) MaterialTheme.colorScheme.heating else Color.Unspecified
    Row(
        // One node for a screen reader: the marker, the times and the temperature are read together.
        modifier = modifier.semantics(mergeDescendants = true) { if (inProgress) contentDescription = "In corso" }
    ) {
        Box(modifier = Modifier.width(24.dp)) {
            if (inProgress) Text(text = "▶", color = color, modifier = Modifier.clearAndSetSemantics {})
        }
        Text(
            text = "${span.start.label()} – ${span.end.label()}",
            color = color,
            // The same width on every row, as all digits are equally wide: it grows with a large system font.
            modifier = Modifier.widthIn(min = 140.dp).padding(end = 8.dp)
        )
        Text(text = temperatureLabel(span.temperature), color = color)
    }
}

private fun TimeOfDay.label() =
    "${(minutes / 60).toString().padStart(2, '0')}:${(minutes % 60).toString().padStart(2, '0')}"

/** The temperatures of a schedule are mostly whole degrees: the decimal part is shown only when there is one. */
private fun temperatureLabel(temperature: Double) = "${temperature.toString().removeSuffix(".0")}°"

private fun Weekday.label() = when (this) {
    Weekday.MONDAY -> "lunedì"
    Weekday.TUESDAY -> "martedì"
    Weekday.WEDNESDAY -> "mercoledì"
    Weekday.THURSDAY -> "giovedì"
    Weekday.FRIDAY -> "venerdì"
    Weekday.SATURDAY -> "sabato"
    Weekday.SUNDAY -> "domenica"
}

@Composable
private fun ScheduleFailure(onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Programma non disponibile",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
        TextButton(onClick = onRetry) { Text(text = "Riprova") }
    }
}

@Composable
private fun TitleBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) {
            TextIcon(icon = Res.drawable.ic_arrow_back, style = MaterialTheme.typography.titleLarge, description = "Indietro")
        }
        Text(text = title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
    }
}
