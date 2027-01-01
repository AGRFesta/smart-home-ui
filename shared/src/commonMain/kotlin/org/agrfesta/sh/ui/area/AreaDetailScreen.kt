package org.agrfesta.sh.ui.area

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.components.CurrentTemperature
import org.agrfesta.sh.ui.components.ErrorLine
import org.agrfesta.sh.ui.components.FieldWarning
import org.agrfesta.sh.ui.components.HeaterOnLine
import org.agrfesta.sh.ui.components.HeaterStateUnavailableLine
import org.agrfesta.sh.ui.components.HumidityRow
import org.agrfesta.sh.ui.components.ReconnectingIndicator
import org.agrfesta.sh.ui.components.TargetTemperatureValue
import org.agrfesta.sh.ui.components.TextIcon
import org.agrfesta.sh.ui.components.isBelowTarget
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.theme.heating
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_arrow_back
import smart_home_ui.shared.generated.resources.ic_expand_more
import smart_home_ui.shared.generated.resources.ic_warning

@Composable
fun AreaDetailScreen(viewModel: AreaDetailViewModel, onBack: () -> Unit) {
    LaunchedEffect(viewModel) {
        // The area no longer exists: the user goes back without a tap.
        viewModel.closeEvent.collect { onBack() }
    }
    val uiState by viewModel.uiState.collectAsState()
    Surface {
        AreaDetailContent(
            uiState = uiState,
            onBack = onBack,
            onScheduleRetry = viewModel::retrySchedule,
            onProfileChoose = viewModel::chooseProfile,
            onProfileFailureDismiss = viewModel::dismissProfileFailure,
            onProfileRetry = viewModel::retryProfile
        )
    }
}

@Composable
fun AreaDetailContent(
    uiState: AreaDetailUiState,
    onBack: () -> Unit = {},
    onScheduleRetry: () -> Unit = {},
    onProfileChoose: (profileId: String?) -> Unit = {},
    onProfileFailureDismiss: () -> Unit = {},
    onProfileRetry: () -> Unit = {},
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
                AreaDetail(uiState = uiState, onScheduleRetry = onScheduleRetry) {
                    ProfileSection(
                        areaName = uiState.area.name,
                        profile = uiState.profile,
                        onChoose = onProfileChoose,
                        onFailureDismiss = onProfileFailureDismiss,
                        onRetry = onProfileRetry
                    )
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun AreaDetail(
    uiState: AreaDetailUiState.Success,
    onScheduleRetry: () -> Unit,
    profileSection: @Composable () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Summary(
            measurements = uiState.area.measurements,
            heatingActive = uiState.heatingActive == FieldResult.Success(true),
            targetUntil = uiState.targetUntil?.let { change ->
                (uiState.schedule as? ScheduleUiState.Loaded)?.let { untilLabel(change, today = it.today.day) }
            }
        )
        // Below the summary: next to the temperature its text would push the target away.
        uiState.area.measurements.heating?.let { HeaterStateUnavailableLine(heaterOn = it.heaterOn) }
        AlertLines(activeAlerts = uiState.area.activeAlerts)
        if (uiState.area.hasHeater()) profileSection()
        ScheduleSection(uiState = uiState, onRetry = onScheduleRetry)
    }
}

/**
 * The measured temperature, large, at the start; the target, until when it lasts and the humidity at the end.
 * The two parts go one below the other when a large system font leaves no room for both.
 */
@Composable
private fun Summary(measurements: AreaMeasurements, heatingActive: Boolean, targetUntil: String?) {
    val heating = measurements.heating
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        heating?.let {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CurrentTemperature(
                    currentTemperature = it.currentTemperature,
                    style = MaterialTheme.typography.displayLarge,
                    warningStyle = MaterialTheme.typography.titleLarge
                )
                HeaterOnLine(heaterOn = it.heaterOn)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (heating != null && heatingActive && heating.targetTemperature != FieldResult.Success(null)) {
                TargetTemperatureValue(
                    targetTemperature = heating.targetTemperature,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (heating.isBelowTarget()) MaterialTheme.colorScheme.heating
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                targetUntil?.let { SectionMessage(text = it) }
            }
            measurements.humidity?.let { HumidityRow(humidity = it) }
        }
    }
}

private fun untilLabel(change: ScheduleChange, today: Weekday): String {
    val time = change.time.label()
    return when (change.daysAhead) {
        0 -> "fino alle $time"
        1 -> "fino a domani alle $time"
        // The schedule repeats every week: the day of the change is today's, a week later.
        7 -> "fino a ${today.label()} ${if (today == Weekday.SUNDAY) "prossima" else "prossimo"} alle $time"
        else -> "fino a ${today.plusDays(change.daysAhead).label()} alle $time"
    }
}

@Composable
private fun AlertLines(activeAlerts: FieldResult<List<String>>) {
    when (activeAlerts) {
        is FieldResult.Failure -> ErrorLine(text = "Allerte non disponibili") {
            FieldWarning(tag = "alerts_warning", description = null, style = MaterialTheme.typography.bodyMedium)
        }
        is FieldResult.Success -> activeAlerts.value.forEach {
            ErrorLine(text = alertLabel(it)) {
                TextIcon(
                    icon = Res.drawable.ic_warning,
                    style = MaterialTheme.typography.bodyMedium,
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun alertLabel(type: String) = when (type) {
    "BATTERY_LOW" -> "Batteria scarica"
    else -> "Altra allerta"
}

@Composable
private fun ScheduleSection(uiState: AreaDetailUiState.Success, onRetry: () -> Unit) {
    val targetTemperature = uiState.area.measurements.heating?.targetTemperature
    if (!uiState.area.hasHeater() || targetTemperature == null || targetTemperature == FieldResult.Success(null)) {
        // The backend answers with a default schedule for an area without one: it would look like a real one.
        SectionMessage(text = "Nessun programma di riscaldamento in uso")
        return
    }
    when (val schedule = uiState.schedule) {
        ScheduleUiState.Loading -> CircularProgressIndicator(modifier = Modifier.testTag("schedule_loading_indicator"))
        ScheduleUiState.Unavailable -> ReadingFailure(text = "Programma non disponibile", onRetry = onRetry)
        is ScheduleUiState.Loaded -> WeekSchedule(schedule = schedule, heatingActive = uiState.heatingActive)
    }
}

@Composable
private fun WeekSchedule(schedule: ScheduleUiState.Loaded, heatingActive: FieldResult<Boolean>) {
    if (heatingActive == FieldResult.Success(false)) {
        SectionMessage(text = "Riscaldamento spento: il programma non è in funzione")
    }
    // Keyed on the days only: `now` changes with every tick of the clock, the week does not.
    val shades = remember(schedule.today, schedule.otherDays) { SpanShades(schedule) }
    val inProgress = schedule.inProgress.takeIf { heatingActive == FieldResult.Success(true) }
    DayName(text = "Oggi, ${schedule.today.day.label()}")
    Box(modifier = Modifier.padding(top = 4.dp).fillMaxWidth().height(TodayBarHeight + MarkerOverhang * 2)) {
        DayBar(
            spans = schedule.today.spans,
            shades = shades,
            inProgress = inProgress,
            modifier = Modifier.align(Alignment.Center).height(TodayBarHeight).testTag("today_bar")
        )
        NowMarker(place = schedule.now.minutes.toFloat() / MINUTES_IN_A_DAY)
    }
    HourLabels()
    Column {
        schedule.today.spans.forEach {
            SpanRow(
                span = it,
                inProgress = it == inProgress,
                shade = shades.of(it),
                modifier = Modifier.heightIn(min = 32.dp).testTag("today_span")
            )
        }
    }
    OtherDays(today = schedule.today.day, days = schedule.otherDays, shades = shades)
}

private val TodayBarHeight = 56.dp
private val OtherDayBarHeight = 14.dp

/** The other days, closed: the user opens one of them at a time. */
@Composable
private fun OtherDays(today: Weekday, days: List<DaySchedule>, shades: SpanShades) {
    // Saved with the state of the activity: a rotation leaves the day open.
    var openDay by rememberSaveable { mutableStateOf<Weekday?>(null) }
    // At midnight the open day can become today: its spans are already in view, and it does not reopen a day later.
    LaunchedEffect(today) { if (openDay == today) openDay = null }
    Column(modifier = Modifier.padding(top = 12.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        days.forEach { (day, spans) ->
            val open = day == openDay
            OtherDayRow(
                day = day,
                spans = spans,
                shades = shades,
                open = open,
                onClick = { openDay = if (open) null else day }
            )
            if (open) {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    spans.forEach {
                        SpanRow(
                            span = it,
                            inProgress = false,
                            shade = shades.of(it),
                            modifier = Modifier.heightIn(min = 28.dp).testTag("other_day_span")
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun OtherDayRow(day: Weekday, spans: List<ScheduleSpan>, shades: SpanShades, open: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            // TalkBack: "Domenica, chiuso, tocca due volte per aprire". The bar says nothing that the spans do not.
            .clickable(onClickLabel = if (open) "chiudere" else "aprire", role = Role.Button, onClick = onClick)
            .semantics { stateDescription = if (open) "aperto" else "chiuso" }
            // The touch target that Android asks for, whatever the system font.
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp)
            .testTag("day_name")
    ) {
        Text(
            text = day.label().replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.widthIn(min = 96.dp)
        )
        DayBar(
            spans = spans,
            shades = shades,
            inProgress = null,
            modifier = Modifier.weight(1f).height(OtherDayBarHeight)
        )
        TextIcon(
            icon = Res.drawable.ic_expand_more,
            style = MaterialTheme.typography.bodyLarge,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (open) 180f else 0f)
        )
    }
}

/**
 * The spans of a day from 00:00 to 24:00, each as wide as it lasts, with a thin gap between two spans. The
 * [inProgress] one is in the colour of heating.
 */
@Composable
private fun DayBar(spans: List<ScheduleSpan>, shades: SpanShades, inProgress: ScheduleSpan?, modifier: Modifier) {
    val colors = spans.map { if (it == inProgress) MaterialTheme.colorScheme.heating else shades.of(it) }
    Canvas(modifier = modifier.fillMaxWidth()) {
        spanExtents(spans, barWidth = size.width, gap = BarGap.toPx()).forEachIndexed { i, extent ->
            drawRect(color = colors[i], topLeft = Offset(extent.start, 0f), size = Size(extent.width, size.height))
        }
    }
}

private val BarGap = 2.dp

private val MarkerWidth = 2.dp
// The edge in the colour of the background keeps the marker visible on a span as dark as the marker.
private val MarkerEdge = 2.dp
private val MarkerOverhang = 5.dp

/** The time of now, at its [place] along the bar of today, from 0 at 00:00 to 1 at 24:00. */
@Composable
private fun NowMarker(place: Float) {
    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val width = (MarkerWidth + MarkerEdge * 2).roundToPx()
                val marker = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val x = (constraints.maxWidth * place - width / 2f).roundToInt()
                    marker.place(x.coerceIn(0, constraints.maxWidth - width), 0)
                }
            }
            .testTag("now_marker")
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = MarkerEdge)
            .background(MaterialTheme.colorScheme.onSurface)
    )
}

/**
 * The hours under the bar of today, at the start, the quarters and the end of the day. Each one is centred on its
 * place on the bar, but never past its edges: 00 starts at the left edge, 24 ends at the right one.
 */
@Composable
private fun HourLabels() {
    val hours = listOf("00", "06", "12", "18", "24")
    Layout(
        content = {
            hours.forEach {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp).clearAndSetSemantics {}
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = constraints.maxWidth
        layout(width, labels.maxOf { it.height }) {
            labels.forEachIndexed { i, label ->
                val centre = width * i / hours.lastIndex
                label.placeRelative(x = (centre - label.width / 2).coerceIn(0, width - label.width), y = 0)
            }
        }
    }
}

/**
 * The grey of each span: the warmer the span, the farther its grey from the background, among the temperatures of
 * the week. Warm spans are dark in the light theme and light in the dark one.
 */
private class SpanShades(schedule: ScheduleUiState.Loaded) {
    private val scale = WarmthScale(
        (listOf(schedule.today) + schedule.otherDays).flatMap { day -> day.spans.map { it.temperature } }
    )

    @Composable
    fun of(span: ScheduleSpan): Color = lerp(
        start = MaterialTheme.colorScheme.surfaceVariant,
        stop = MaterialTheme.colorScheme.onSurface,
        // Never as faint as the background, nor as strong as the text.
        fraction = FAINTEST + (STRONGEST - FAINTEST) * scale.of(span.temperature)
    )

    private companion object {
        const val FAINTEST = 0.15f
        const val STRONGEST = 0.8f
    }
}

@Composable
internal fun SectionMessage(text: String) {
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

/** The square in the [shade] of the span is its legend in the bar: a screen reader has the times and the temperature. */
@Composable
private fun SpanRow(span: ScheduleSpan, inProgress: Boolean, shade: Color, modifier: Modifier = Modifier) {
    val color = if (inProgress) MaterialTheme.colorScheme.heating else Color.Unspecified
    val weight = if (inProgress) FontWeight.Medium else null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        // One node for a screen reader: the times and the temperature are read together.
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    ) {
        Box(
            modifier = Modifier
                .padding(end = 10.dp)
                .size(12.dp)
                .background(if (inProgress) MaterialTheme.colorScheme.heating else shade)
        )
        Text(
            text = "${span.start.label()} – ${span.end.label()}${if (inProgress) ", in corso" else ""}",
            color = color,
            fontWeight = weight,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        // At the end of the row: the temperatures of all the spans are aligned, whatever the system font.
        Text(text = temperatureLabel(span.temperature), color = color, fontWeight = weight)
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
internal fun ReadingFailure(text: String, onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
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
