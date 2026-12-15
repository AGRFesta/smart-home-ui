package org.agrfesta.sh.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.agrfesta.sh.ui.APP_VERSION
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.FieldResult.Failure
import org.agrfesta.sh.ui.api.FieldResult.Success
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.components.AppHeader
import org.agrfesta.sh.ui.components.FieldWarning
import org.agrfesta.sh.ui.components.HumidityRow
import org.agrfesta.sh.ui.components.ReconnectingIndicator
import org.agrfesta.sh.ui.components.TemperatureRow
import org.agrfesta.sh.ui.components.TextIcon
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_close
import smart_home_ui.shared.generated.resources.ic_warning

private val StrategyOptions = listOf(HeatingStrategy.ECONOMY, HeatingStrategy.COMFORT)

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
            onStrategyChange = viewModel::setHeatingStrategy,
            onStrategyFailureDismiss = viewModel::dismissStrategyFailure,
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
        Text(
            text = "Riscaldamento",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        when (heatingActive) {
            is Failure -> FieldWarning(
                tag = "heating_active_warning",
                description = "Stato del riscaldamento non disponibile",
                style = MaterialTheme.typography.titleMedium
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

@Composable
private fun DismissButton(description: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        TextIcon(icon = Res.drawable.ic_close, description = description)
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
        when (strategy) {
            is Failure -> FieldWarning(
                tag = "strategy_warning",
                description = "Strategia non disponibile",
                style = MaterialTheme.typography.bodyMedium
            )
            is Success -> StrategyChoice(
                selected = HeatingStrategy.entries.find { it.name == strategy.value },
                changing = changing,
                onChange = onChange
            )
        }
    }
}

@Composable
private fun StrategyChoice(
    selected: HeatingStrategy?,
    changing: Boolean,
    onChange: (HeatingStrategy) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            StrategyOptions.forEachIndexed { index, strategy ->
                SegmentedButton(
                    selected = strategy == selected,
                    enabled = !changing,
                    onClick = { if (strategy != selected) onChange(strategy) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = StrategyOptions.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary
                    ),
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
        FieldWarning(tag = "strategy_failure_warning", description = null, style = MaterialTheme.typography.bodyMedium)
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
private fun AreaCard(area: Area, heatingActive: Boolean, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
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
    onAreaClick: (areaId: String) -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        AppHeader()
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
                            heatingActive = uiState.data.globalState.heatingActive == Success(true),
                            onClick = { onAreaClick(area.id) }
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
