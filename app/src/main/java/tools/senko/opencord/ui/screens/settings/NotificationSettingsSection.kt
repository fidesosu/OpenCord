package tools.senko.opencord.ui.screens.settings

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import tools.senko.opencord.R
import tools.senko.opencord.notifications.BackgroundMode
import tools.senko.opencord.notifications.BackgroundNotifications
import tools.senko.opencord.notifications.NotificationLevel
import tools.senko.opencord.ui.viewmodel.SettingsViewModel

/**
 * Notifications: on or off, how they arrive while the app is closed (not at all, a live
 * connection, or a periodic check), which messages notify, and a warning with a way out when
 * battery optimisation may stop them
 */
@Composable
fun NotificationSettingsSection(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val settings by viewModel.notifications.collectAsState()
    var offerExemption by rememberSaveable { mutableStateOf(false) }

    // The user may come back from the system's battery settings
    LifecycleResumeEffect(Unit) {
        viewModel.refreshBatteryRestricted()
        onPauseOrDispose {}
    }

    val askForExemption: () -> Unit = {
        try {
            context.startActivity(BackgroundNotifications.batteryExemptionIntent(context))
        } catch (_: ActivityNotFoundException) {
            // Some phones leave out the dialog; their list of apps is the next best thing
            runCatching { context.startActivity(BackgroundNotifications.batterySettingsIntent()) }
        }
    }

    Section(title = stringResource(R.string.settings_notifications)) {
        SwitchRow(
            title = stringResource(R.string.settings_notifications_enabled),
            subtitle = stringResource(R.string.settings_notifications_enabled_desc),
            checked = settings.enabled,
            onCheckedChange = viewModel::setNotificationsEnabled,
        )

        HorizontalDivider()
        Heading(stringResource(R.string.settings_notifications_closed), enabled = settings.enabled)
        val modes = listOf(
            Triple(BackgroundMode.Off, R.string.settings_notifications_mode_off, R.string.settings_notifications_mode_off_desc),
            Triple(BackgroundMode.Live, R.string.settings_notifications_mode_live, R.string.settings_notifications_mode_live_desc),
            Triple(BackgroundMode.Periodic, R.string.settings_notifications_mode_periodic, R.string.settings_notifications_mode_periodic_desc),
        )
        for ((mode, title, subtitle) in modes) {
            RadioRow(
                title = stringResource(title),
                subtitle = stringResource(subtitle),
                selected = settings.background == mode,
                enabled = settings.enabled,
                onClick = {
                    val wasOff = settings.background == BackgroundMode.Off
                    viewModel.setBackgroundMode(mode)
                    // Right when background notifications are turned on is when it matters
                    if (wasOff && mode != BackgroundMode.Off && viewModel.batteryRestricted) offerExemption = true
                },
            )
        }

        if (settings.enabled && settings.background != BackgroundMode.Off && viewModel.batteryRestricted) {
            HorizontalDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_notifications_battery),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = stringResource(R.string.settings_notifications_battery_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(onClick = askForExemption) {
                    Text(stringResource(R.string.settings_notifications_battery_allow))
                }
            }
        }

        HorizontalDivider()
        Heading(stringResource(R.string.settings_notifications_level), enabled = settings.enabled)
        val levels = listOf(
            Triple(NotificationLevel.Everything, R.string.settings_notifications_level_everything, R.string.settings_notifications_level_everything_desc),
            Triple(NotificationLevel.MentionsAndDms, R.string.settings_notifications_level_mentions, R.string.settings_notifications_level_mentions_desc),
            Triple(NotificationLevel.DmsOnly, R.string.settings_notifications_level_dms, R.string.settings_notifications_level_dms_desc),
        )
        for ((level, title, subtitle) in levels) {
            RadioRow(
                title = stringResource(title),
                subtitle = stringResource(subtitle),
                selected = settings.level == level,
                enabled = settings.enabled,
                onClick = { viewModel.setNotificationLevel(level) },
            )
        }
    }

    if (offerExemption) {
        AlertDialog(
            onDismissRequest = { offerExemption = false },
            title = { Text(stringResource(R.string.settings_notifications_battery_dialog_title)) },
            text = { Text(stringResource(R.string.settings_notifications_battery_dialog_text)) },
            confirmButton = {
                TextButton(onClick = {
                    offerExemption = false
                    askForExemption()
                }) { Text(stringResource(R.string.settings_notifications_battery_allow)) }
            },
            dismissButton = {
                TextButton(onClick = { offerExemption = false }) {
                    Text(stringResource(R.string.settings_notifications_battery_dialog_later))
                }
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun Heading(text: String, enabled: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)
            .alpha(if (enabled) 1f else 0.38f),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        RowText(title, subtitle, Modifier.weight(1f))
        // The row handles clicks, so the switch is just the visual
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun RadioRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(end = 16.dp, top = 10.dp, bottom = 10.dp)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(horizontal = 12.dp))
        RowText(title, subtitle, Modifier.weight(1f))
    }
}

@Composable
private fun RowText(title: String, subtitle: String?, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
