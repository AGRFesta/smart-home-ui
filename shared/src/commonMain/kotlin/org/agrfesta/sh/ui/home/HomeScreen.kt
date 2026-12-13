package org.agrfesta.sh.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import org.agrfesta.sh.ui.APP_VERSION
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.FieldResult.Failure
import org.agrfesta.sh.ui.api.FieldResult.Success
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.components.AppHeader
import org.agrfesta.sh.ui.theme.HeatingOrange

// Tight enough to keep two temperatures with two decimals on one line in a 160 dp card.
private val ArrowSpacing = 2.dp

private val StrategyOptions = listOf(HeatingStrategy.ECONOMY, HeatingStrategy.COMFORT)

@Composable
fun HomeScreen(viewModel: HomeViewModel) {
    LaunchedEffect(viewModel) {
        viewModel.connectStream()
    }
    val uiState by viewModel.uiState.collectAsState()
    MaterialTheme {
        Surface {
            HomeContent(
                uiState = uiState,
                onHeatingEnabledChange = viewModel::setHeatingEnabled,
                onSwitchOnFailureDismiss = viewModel::dismissSwitchOnFailure,
                onSwitchOffWarningDismiss = viewModel::dismissSwitchOffWarning,
                onStrategyChange = viewModel::setHeatingStrategy,
                onStrategyFailureDismiss = viewModel::dismissStrategyFailure
            )
        }
    }
}

@Composable
private fun FieldWarning(tag: String) {
    Text(
        text = "⚠",
        modifier = Modifier.testTag(tag),
        color = MaterialTheme.colorScheme.error
    )
}

@Composable
private fun GlobalStateBanner(
    uiState: HomeUiState.Success,
    onHeatingEnabledChange: (Boolean) -> Unit,
    onSwitchOnFailureDismiss: () -> Unit,
    onSwitchOffWarningDismiss: () -> Unit,
    onStrategyChange: (HeatingStrategy) -> Unit,
    onStrategyFailureDismiss: () -> Unit,
) {
    val globalState = uiState.data.globalState
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        HeatingRow(
            heatingActive = globalState.heatingActive,
            switchEnabled = uiState.pendingHeatingEnabled == null,
            onEnabledChange = onHeatingEnabledChange
        )
        uiState.pendingHeatingEnabled?.let { enabling ->
            CommandWait(text = if (enabling) "Accensione in corso…" else "Spegnimento in corso…")
        }
        if (globalState.heatingActive == Success(true)) {
            StrategyRow(
                strategy = globalState.strategy,
                changing = uiState.pendingStrategy != null,
                onChange = onStrategyChange
            )
            if (uiState.failedStrategy != null) {
                StrategyFailureMessage(onDismiss = onStrategyFailureDismiss)
            }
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
        Text(text = "🔥", style = MaterialTheme.typography.bodyMedium)
        Text(
            text = "Riscaldamento",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        when (heatingActive) {
            is Failure -> FieldWarning(tag = "heating_active_warning")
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
private fun CommandWait(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium
        )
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
            FieldWarning(tag = "switch_off_warning")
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

@Composable
private fun DismissButton(description: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(text = "✕", modifier = Modifier.semantics { contentDescription = description })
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
private fun StrategyRow(strategy: FieldResult<String?>, changing: Boolean, onChange: (HeatingStrategy) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "📋",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.alignByBaseline()
        )
        when (strategy) {
            is Failure -> FieldWarning(tag = "strategy_warning")
            is Success -> StrategyChoice(
                selected = HeatingStrategy.entries.find { it.name == strategy.value },
                changing = changing,
                onChange = onChange,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

@Composable
private fun StrategyChoice(
    selected: HeatingStrategy?,
    changing: Boolean,
    onChange: (HeatingStrategy) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            StrategyOptions.forEachIndexed { index, strategy ->
                SegmentedButton(
                    selected = strategy == selected,
                    enabled = !changing,
                    onClick = { if (strategy != selected) onChange(strategy) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = StrategyOptions.size),
                    label = { StrategyLabel(text = strategy.label()) }
                )
            }
        }
        if (changing) CommandWait(text = "Cambio in corso…")
        else Text(text = selected.explanation(), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StrategyLabel(text: String) {
    val style = LocalTextStyle.current
    // With a large system font the name shrinks to stay on one line: wrapping would break the word.
    Text(
        text = text,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize)
    )
}

@Composable
private fun StrategyFailureMessage(onDismiss: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FieldWarning(tag = "strategy_failure_warning")
        Text(
            text = "Strategia non modificata",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        DismissButton(description = "Chiudi errore di strategia", onClick = onDismiss)
    }
}

private fun HeatingStrategy.label() = when (this) {
    HeatingStrategy.ECONOMY -> "Risparmio"
    HeatingStrategy.COMFORT -> "Comfort"
}

private fun HeatingStrategy?.explanation() = when (this) {
    HeatingStrategy.COMFORT -> "Scalda appena un'area ne ha bisogno"
    HeatingStrategy.ECONOMY -> "Scalda quando ne hanno bisogno più aree"
    null -> "Nessuna strategia scelta"
}

@Composable
private fun TemperatureRow(heating: HeatingMeasurements, heatingActive: Boolean) {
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
                color = HeatingOrange
            )
        }
    }
}

@Composable
private fun AreaCard(area: Area, heatingActive: Boolean) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = area.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                when (val activeAlerts = area.activeAlerts) {
                    is Failure -> FieldWarning(tag = "area_alerts_warning")
                    is Success -> if (activeAlerts.value.isNotEmpty()) {
                        val count = activeAlerts.value.size
                        Text(
                            text = if (count > 1) "🚨 $count" else "🚨",
                            modifier = Modifier.testTag("area_alert_indicator"),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            area.measurements.humidity?.let { humidity ->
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
            area.measurements.heating?.let { heating ->
                TemperatureRow(heating = heating, heatingActive = heatingActive)
            }
        }
    }
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    onHeatingEnabledChange: (Boolean) -> Unit = {},
    onSwitchOnFailureDismiss: () -> Unit = {},
    onSwitchOffWarningDismiss: () -> Unit = {},
    onStrategyChange: (HeatingStrategy) -> Unit = {},
    onStrategyFailureDismiss: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        AppHeader()
        if (uiState is HomeUiState.Success && uiState.connectionState == ConnectionState.Reconnecting) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reconnecting_indicator")
            )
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
                is HomeUiState.Success -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        GlobalStateBanner(
                            uiState = uiState,
                            onHeatingEnabledChange = onHeatingEnabledChange,
                            onSwitchOnFailureDismiss = onSwitchOnFailureDismiss,
                            onSwitchOffWarningDismiss = onSwitchOffWarningDismiss,
                            onStrategyChange = onStrategyChange,
                            onStrategyFailureDismiss = onStrategyFailureDismiss
                        )
                    }
                    items(uiState.data.areas, key = { it.id }) { area ->
                        AreaCard(
                            area = area,
                            heatingActive = uiState.data.globalState.heatingActive == Success(true)
                        )
                    }
                }
            }
        }
        Text(
            text = "smart-home v$APP_VERSION",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 8.dp)
                .testTag("version_footer")
        )
    }
}
