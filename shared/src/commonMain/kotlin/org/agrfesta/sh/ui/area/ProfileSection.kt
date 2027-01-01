package org.agrfesta.sh.ui.area

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.agrfesta.sh.ui.api.HeatingProfile
import org.agrfesta.sh.ui.components.CommandWait
import org.agrfesta.sh.ui.components.DismissButton
import org.agrfesta.sh.ui.components.TextIcon
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_expand_more

/** The heating profile that the area follows. */
@Composable
internal fun ProfileSection(
    areaName: String,
    profile: ProfileUiState,
    onChoose: (profileId: String?) -> Unit,
    onFailureDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    when (profile) {
        ProfileUiState.Loading -> ProfileRow {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp).testTag("profile_loading_indicator")
            )
        }
        ProfileUiState.Unavailable -> ReadingFailure(text = "Profilo non disponibile", onRetry = onRetry)
        is ProfileUiState.Loaded -> {
            FollowedProfile(areaName = areaName, profile = profile, onChoose = onChoose)
            if (profile.changeFailed) ChangeFailureMessage(onDismiss = onFailureDismiss)
        }
    }
}

@Composable
private fun FollowedProfile(
    areaName: String,
    profile: ProfileUiState.Loaded,
    onChoose: (profileId: String?) -> Unit,
) {
    // Saved with the state of the activity: a rotation leaves the dialog open.
    var openDialog by rememberSaveable { mutableStateOf<ProfileDialog?>(null) }
    when (openDialog) {
        ProfileDialog.CHOICE -> ProfileChoiceDialog(
            areaName = areaName,
            profile = profile,
            onChoose = { chosen ->
                if (chosen == null && profile.followed != null) {
                    openDialog = ProfileDialog.NO_PROFILE_CONFIRMATION
                } else {
                    openDialog = null
                    onChoose(chosen?.id)
                }
            },
            onDismiss = { openDialog = null }
        )
        ProfileDialog.NO_PROFILE_CONFIRMATION -> NoProfileConfirmationDialog(
            onConfirm = {
                openDialog = null
                onChoose(null)
            },
            onDismiss = { openDialog = null }
        )
        null -> Unit
    }
    ProfileRow(
        // TalkBack: "Profilo, Lavoro, tocca due volte per cambiare".
        modifier = Modifier.clickable(
            enabled = !profile.changing,
            onClickLabel = "cambiare",
            role = Role.Button,
            onClick = { openDialog = ProfileDialog.CHOICE }
        )
    ) {
        // A long name goes on more lines, never cut.
        Text(
            text = profile.followed?.name ?: NO_PROFILE,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        if (!profile.changing) {
            TextIcon(
                icon = Res.drawable.ic_expand_more,
                style = MaterialTheme.typography.bodyLarge,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (profile.changing) CommandWait(text = "Cambio in corso…")
}

/** The label at the start, its [value] at the end. */
@Composable
private fun ProfileRow(modifier: Modifier = Modifier, value: @Composable RowScope.() -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Text(text = "Profilo", style = MaterialTheme.typography.bodyLarge)
        value()
    }
}

@Composable
private fun ChangeFailureMessage(onDismiss: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Profilo non modificato",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        DismissButton(description = "Chiudi errore di profilo", onClick = onDismiss)
    }
}

private enum class ProfileDialog { CHOICE, NO_PROFILE_CONFIRMATION }

@Composable
private fun ProfileChoiceDialog(
    areaName: String,
    profile: ProfileUiState.Loaded,
    onChoose: (HeatingProfile?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Profilo di $areaName") },
        text = {
            Column(modifier = Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                (profile.profiles + null).forEach {
                    ProfileOption(
                        name = it?.name ?: NO_PROFILE,
                        selected = it == profile.followed,
                        onClick = { onChoose(it) }
                    )
                }
                if (profile.profiles.isEmpty()) SectionMessage(text = "Non ci sono profili tra cui scegliere")
            }
        },
        // A tap on a profile is already the choice.
        confirmButton = {}
    )
}

/** The name of this choice does not tell that the area stops being heated, not even against the frost. */
@Composable
private fun NoProfileConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Non seguire nessun profilo?") },
        text = { Text(text = "L'area non verrà scaldata finché non scegli un altro profilo.") },
        dismissButton = { TextButton(onClick = onDismiss) { Text(text = "Annulla") } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(text = "Conferma") } }
    )
}

@Composable
private fun ProfileOption(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
    ) {
        // The whole row is the touch target.
        RadioButton(selected = selected, onClick = null)
        Text(text = name, style = MaterialTheme.typography.bodyLarge)
    }
}

private const val NO_PROFILE = "Nessun profilo"
