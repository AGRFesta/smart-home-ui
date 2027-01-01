package org.agrfesta.sh.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.agrfesta.sh.ui.APP_VERSION
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.FieldResult.Failure
import org.agrfesta.sh.ui.api.FieldResult.Success
import org.agrfesta.sh.ui.components.AppHeader
import org.agrfesta.sh.ui.components.CommandWait
import org.agrfesta.sh.ui.components.CurrentTemperature
import org.agrfesta.sh.ui.components.DismissButton
import org.agrfesta.sh.ui.components.FieldWarning
import org.agrfesta.sh.ui.components.HeaterOnSign
import org.agrfesta.sh.ui.components.HumidityRow
import org.agrfesta.sh.ui.components.ReconnectingIndicator
import org.agrfesta.sh.ui.components.TargetTemperatureValue
import org.agrfesta.sh.ui.components.TextIcon
import org.agrfesta.sh.ui.components.isBelowTarget
import org.agrfesta.sh.ui.theme.heating
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_warning

private val MaxContentWidth = 600.dp
private val ContentPadding = 16.dp

@Composable
fun HomeScreen(viewModel: HomeViewModel, onAreaClick: (areaId: String) -> Unit = {}) {
    LaunchedEffect(viewModel) {
        viewModel.connectStream()
    }
    val uiState by viewModel.uiState.collectAsState()
    Surface {
        HomeContent(
            uiState = uiState,
            onHeatingEnabledChange = viewModel::setHeatingEnabled,
            onSwitchOnFailureDismiss = viewModel::dismissSwitchOnFailure,
            onSwitchOffWarningDismiss = viewModel::dismissSwitchOffWarning,
            onAreaClick = onAreaClick
        )
    }
}

@Composable
private fun GlobalStateBanner(
    uiState: HomeUiState.Success,
    onHeatingEnabledChange: (Boolean) -> Unit,
    onSwitchOnFailureDismiss: () -> Unit,
    onSwitchOffWarningDismiss: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
    ) {
        HeatingRow(
            heatingActive = uiState.data.globalState.heatingActive,
            switchEnabled = uiState.pendingHeatingEnabled == null,
            onEnabledChange = onHeatingEnabledChange
        )
        uiState.pendingHeatingEnabled?.let { enabling ->
            CommandWait(text = if (enabling) "Accensione in corso…" else "Spegnimento in corso…")
        }
        if (uiState.switchOnFailed) {
            SwitchOnFailureMessage(onDismiss = onSwitchOnFailureDismiss)
        }
        uiState.switchOffWarning?.let {
            SwitchOffWarningMessage(
                warning = it,
                onRetry = { onHeatingEnabledChange(false) },
                retryEnabled = uiState.pendingHeatingEnabled == null,
                onDismiss = onSwitchOffWarningDismiss
            )
        }
    }
}

@Composable
private fun HeatingRow(
    heatingActive: FieldResult<Boolean>,
    switchEnabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
) {
    // The value waiting for the user's confirmation: null when no confirmation is open.
    var requestedValue by rememberSaveable { mutableStateOf<Boolean?>(null) }
    requestedValue?.let { enabled ->
        HeatingConfirmationDialog(
            enabled = enabled,
            onConfirm = {
                requestedValue = null
                onEnabledChange(enabled)
            },
            onDismiss = { requestedValue = null }
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // The title shrinks with a large system font instead of breaking the word.
        val titleStyle = MaterialTheme.typography.headlineSmall
        Text(
            text = "Riscaldamento",
            style = titleStyle,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = titleStyle.fontSize),
            modifier = Modifier.weight(1f)
        )
        when (heatingActive) {
            is Failure -> FieldWarning(
                tag = "heating_active_warning",
                description = "Stato del riscaldamento non disponibile",
                style = MaterialTheme.typography.headlineSmall
            )
            is Success -> Switch(
                checked = heatingActive.value,
                onCheckedChange = { requestedValue = it },
                enabled = switchEnabled,
                modifier = Modifier.testTag("heating_switch").semantics { contentDescription = "Riscaldamento" }
            )
        }
    }
}

@Composable
private fun SwitchOnFailureMessage(onDismiss: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Accensione non riuscita",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        DismissButton(description = "Chiudi errore di accensione", onClick = onDismiss)
    }
}

@Composable
private fun SwitchOffWarningMessage(
    warning: SwitchOffWarning,
    onRetry: () -> Unit,
    retryEnabled: Boolean,
    onDismiss: () -> Unit,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FieldWarning(tag = "switch_off_warning", description = null, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = warning.text(),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(onClick = onRetry, enabled = retryEnabled) { Text(text = "Riprova") }
            DismissButton(description = "Chiudi avviso di spegnimento", onClick = onDismiss)
        }
    }
}

private fun SwitchOffWarning.text() = when (this) {
    is SwitchOffWarning.HeatersNotConfirmed ->
        if (count == 1) "1 termosifone potrebbe essere ancora acceso"
        else "$count termosifoni potrebbero essere ancora accesi"
    SwitchOffWarning.CommandNotConfirmed ->
        "Spegnimento non confermato: i termosifoni potrebbero essere ancora accesi"
}

@Composable
private fun HeatingConfirmationDialog(enabled: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (enabled) "Accendere il riscaldamento?" else "Spegnere il riscaldamento?") },
        text = {
            Text(text = if (enabled) "Ogni area seguirà il suo programma." else "Tutti i termosifoni verranno spenti.")
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = "Annulla") } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(text = if (enabled) "Accendi" else "Spegni") } }
    )
}

@Composable
private fun AreaRow(area: Area, heatingActive: Boolean, onClick: () -> Unit) {
    AreaRowLayout(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        info = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // The signs go below the name when they do not fit next to it: they never take its width.
                FlowRow(
                    itemVerticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = area.name, style = MaterialTheme.typography.titleMedium)
                    area.measurements.heating?.let {
                        HeaterOnSign(heaterOn = it.heaterOn, style = MaterialTheme.typography.titleMedium)
                    }
                    when (val activeAlerts = area.activeAlerts) {
                        is Failure -> FieldWarning(
                            tag = "area_alerts_warning",
                            description = "Allerte non disponibili",
                            style = MaterialTheme.typography.titleMedium
                        )
                        is Success -> if (activeAlerts.value.isNotEmpty()) {
                            AlertIndicator(count = activeAlerts.value.size)
                        }
                    }
                }
                area.measurements.humidity?.let { HumidityRow(humidity = it) }
            }
        },
        values = {
            area.measurements.heating?.let { heating ->
                // The target goes below the temperature only when the two do not fit on one line.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(ValuesSpacing, Alignment.End),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    CurrentTemperature(
                        currentTemperature = heating.currentTemperature,
                        style = MaterialTheme.typography.displaySmall,
                        warningStyle = MaterialTheme.typography.titleMedium
                    )
                    TargetColumn(style = MaterialTheme.typography.titleMedium) { style ->
                        if (heatingActive && heating.targetTemperature != Success(null)) {
                            TargetTemperatureValue(
                                targetTemperature = heating.targetTemperature,
                                style = style,
                                color = if (heating.isBelowTarget()) MaterialTheme.colorScheme.heating
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    )
}

private val ValuesSpacing = 12.dp

/**
 * The [info] of an area at the start and its [values] at the end, side by side when [info] keeps at least
 * its narrowest width (its longest word), else one below the other: a large system font or a narrow screen
 * never cut a value.
 */
@Composable
private fun AreaRowLayout(
    info: @Composable () -> Unit,
    values: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(info, values), modifier = modifier) { (infoMeasurables, valuesMeasurables), constraints ->
        val width = constraints.maxWidth
        val spacing = ValuesSpacing.roundToPx()
        val valuesPlaceables = valuesMeasurables.map { it.measure(Constraints(maxWidth = width)) }
        val valuesWidth = valuesPlaceables.maxOfOrNull { it.width } ?: 0
        val valuesHeight = valuesPlaceables.maxOfOrNull { it.height } ?: 0
        val besideWidth = width - valuesWidth - (if (valuesWidth > 0) spacing else 0)
        val infoMinWidth = infoMeasurables.maxOfOrNull { it.minIntrinsicWidth(Constraints.Infinity) } ?: 0
        if (besideWidth >= infoMinWidth) {
            val infoPlaceables = infoMeasurables.map { it.measure(Constraints(maxWidth = besideWidth)) }
            val infoHeight = infoPlaceables.maxOfOrNull { it.height } ?: 0
            val height = maxOf(infoHeight, valuesHeight)
            layout(width, height) {
                infoPlaceables.forEach { it.placeRelative(0, (height - it.height) / 2) }
                valuesPlaceables.forEach { it.placeRelative(width - it.width, (height - it.height) / 2) }
            }
        } else {
            val infoPlaceables = infoMeasurables.map { it.measure(Constraints(maxWidth = width)) }
            val infoHeight = infoPlaceables.maxOfOrNull { it.height } ?: 0
            layout(width, infoHeight + valuesHeight) {
                infoPlaceables.forEach { it.placeRelative(0, 0) }
                valuesPlaceables.forEach { it.placeRelative(width - it.width, infoHeight) }
            }
        }
    }
}

// The widest target: the font has digits all equally wide.
private const val WidestTarget = "00.00°"

/**
 * The place of the target, as wide as the widest target in [style] even when empty:
 * the measured temperatures of all the areas end at the same point.
 */
@Composable
private fun TargetColumn(style: TextStyle, content: @Composable (TextStyle) -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val width = remember(measurer, style, density) {
        with(density) { measurer.measure(WidestTarget, style).size.width.toDp() }
    }
    Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.width(width)) {
        content(style)
    }
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onHeatingEnabledChange: (Boolean) -> Unit = {},
    onSwitchOnFailureDismiss: () -> Unit = {},
    onSwitchOffWarningDismiss: () -> Unit = {},
    onAreaClick: (areaId: String) -> Unit = {},
) {
    // On a wide screen one narrow column keeps the name of each area close to its temperature.
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Column(modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
            AppHeader(modifier = Modifier.padding(horizontal = ContentPadding))
            if (uiState is HomeUiState.Success && uiState.connectionState == ConnectionState.Reconnecting) {
                ReconnectingIndicator()
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (uiState) {
                    HomeUiState.Loading,
                    HomeUiState.Unauthorized -> CircularProgressIndicator(
                        modifier = Modifier.testTag("home_loading_indicator")
                    )
                    is HomeUiState.Error -> Text(text = uiState.message)
                    is HomeUiState.Success -> LazyColumn(
                        contentPadding = PaddingValues(horizontal = ContentPadding, vertical = 8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            GlobalStateBanner(
                                uiState = uiState,
                                onHeatingEnabledChange = onHeatingEnabledChange,
                                onSwitchOnFailureDismiss = onSwitchOnFailureDismiss,
                                onSwitchOffWarningDismiss = onSwitchOffWarningDismiss
                            )
                        }
                        items(uiState.data.areas, key = { it.id }) { area ->
                            HorizontalDivider()
                            AreaRow(
                                area = area,
                                heatingActive = uiState.data.globalState.heatingActive == Success(true),
                                onClick = { onAreaClick(area.id) }
                            )
                        }
                        if (uiState.data.areas.isNotEmpty()) {
                            item { HorizontalDivider() }
                        }
                    }
                }
            }
            Text(
                text = "smart-home v$APP_VERSION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = ContentPadding, end = ContentPadding, bottom = 8.dp)
                    .testTag("version_footer")
            )
        }
    }
}

/** The alerts of an area: the icon, then their number when there is more than one. */
@Composable
private fun AlertIndicator(count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .testTag("area_alert_indicator")
            .clearAndSetSemantics { contentDescription = if (count > 1) "$count allerte" else "1 allerta" }
    ) {
        val style = MaterialTheme.typography.titleMedium
        TextIcon(icon = Res.drawable.ic_warning, style = style, tint = MaterialTheme.colorScheme.error)
        if (count > 1) Text(text = "$count", style = style, color = MaterialTheme.colorScheme.error)
    }
}
