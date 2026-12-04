package tools.senko.opencord.ui.screens

import tools.senko.opencord.manager.ThemeMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import android.os.Build
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import org.koin.compose.viewmodel.koinViewModel
import tools.senko.opencord.BuildConfig
import tools.senko.opencord.R
import tools.senko.opencord.manager.AppIcon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.res.colorResource
import tools.senko.opencord.ui.components.OCImage
import tools.senko.opencord.ui.components.OCSize
import tools.senko.opencord.ui.viewmodel.SettingsViewModel
import tools.senko.opencord.util.CrashLog
import tools.senko.opencord.util.AppLanguage
import androidx.compose.foundation.clickable
import tools.senko.opencord.util.GatewayStats
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily

private const val SOURCE_URL = "https://github.com/fidesosu/OpenCord"

@Composable
fun Settings(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    var confirmLogout by remember { mutableStateOf(false) }
    var pickLanguage by remember { mutableStateOf(false) }

    if (pickLanguage) {
        LanguageDialog(onDismiss = { pickLanguage = false })
    }
    var lastCrash by remember { mutableStateOf(CrashLog.read(context)) }
    var showCrash by remember { mutableStateOf(false) }
    var connectionStats by remember { mutableStateOf<String?>(null) }

    connectionStats?.let { stats ->
        val clipboard = LocalClipboardManager.current
        AlertDialog(
            onDismissRequest = { connectionStats = null },
            title = { Text(stringResource(R.string.settings_connection_stats)) },
            text = {
                Text(
                    text = stats,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { clipboard.setText(AnnotatedString(stats)) }) {
                    Text(stringResource(R.string.settings_last_crash_copy))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        GatewayStats.reset()
                        connectionStats = GatewayStats.summary()
                    },
                ) { Text(stringResource(R.string.settings_connection_stats_reset)) }
            },
        )
    }

    val crashText = lastCrash
    if (showCrash && crashText != null) {
        val clipboard = LocalClipboardManager.current
        AlertDialog(
            onDismissRequest = { showCrash = false },
            title = { Text(stringResource(R.string.settings_last_crash)) },
            text = {
                Text(
                    text = crashText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = { clipboard.setText(AnnotatedString(crashText)) }) {
                    Text(stringResource(R.string.settings_last_crash_copy))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        CrashLog.clear(context)
                        lastCrash = null
                        showCrash = false
                    },
                ) { Text(stringResource(R.string.settings_last_crash_clear)) }
            },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.settings_log_out_title)) },
            text = { Text(stringResource(R.string.settings_log_out_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        viewModel.logout()
                    },
                ) { Text(stringResource(R.string.settings_log_out)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = null,
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "account") {
                SettingsSection(title = stringResource(R.string.settings_account)) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val user = viewModel.user
                        if (user != null) {
                            OCImage(
                                url = user.avatarUrl,
                                size = OCSize(100, 100),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user?.displayName ?: "",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = user?.formattedDiscriminator ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider()
                    SettingsRow(
                        title = stringResource(if (viewModel.isLoggingOut) R.string.settings_logging_out else R.string.settings_log_out),
                        titleColor = MaterialTheme.colorScheme.error,
                        enabled = !viewModel.isLoggingOut,
                        onClick = { confirmLogout = true },
                    )
                }
            }

            item(key = "notifications") {
                val notifications by viewModel.notifications.collectAsState()
                SettingsSection(title = stringResource(R.string.settings_notifications)) {
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_notifications_enabled),
                        subtitle = stringResource(R.string.settings_notifications_enabled_desc),
                        checked = notifications.enabled,
                        onCheckedChange = viewModel::setNotificationsEnabled,
                    )
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_notifications_background),
                        subtitle = stringResource(R.string.settings_notifications_background_desc),
                        checked = notifications.background,
                        onCheckedChange = viewModel::setBackgroundConnection,
                    )
                }
            }

            item(key = "appearance") {
                val appearance by viewModel.appearance.collectAsState()
                SettingsSection(title = stringResource(R.string.settings_appearance)) {
                    Text(
                        text = stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp),
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    ) {
                        val modes = ThemeMode.entries
                        modes.forEachIndexed { i, mode ->
                            SegmentedButton(
                                selected = appearance.themeMode == mode,
                                onClick = { viewModel.updateAppearance { it.copy(themeMode = mode) } },
                                shape = SegmentedButtonDefaults.itemShape(index = i, count = modes.size),
                            ) {
                                Text(
                                    stringResource(
                                        when (mode) {
                                            ThemeMode.System -> R.string.settings_theme_system
                                            ThemeMode.Light -> R.string.settings_theme_light
                                            ThemeMode.Dark -> R.string.settings_theme_dark
                                        },
                                    ),
                                )
                            }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.settings_dynamic_color),
                            subtitle = stringResource(R.string.settings_dynamic_color_desc),
                            checked = appearance.dynamicColor,
                            onCheckedChange = { checked -> viewModel.updateAppearance { it.copy(dynamicColor = checked) } },
                        )
                    }
                    HorizontalDivider()
                    SettingsSwitchRow(
                        title = stringResource(R.string.settings_pure_black),
                        subtitle = stringResource(R.string.settings_pure_black_desc),
                        checked = appearance.pureBlack,
                        enabled = appearance.themeMode != ThemeMode.Light,
                        onCheckedChange = { checked -> viewModel.updateAppearance { it.copy(pureBlack = checked) } },
                    )
                }
            }

            item(key = "app_icon") {
                SettingsSection(title = stringResource(R.string.settings_app_icon)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        for (icon in AppIcon.entries) {
                            AppIconOption(
                                icon = icon,
                                selected = icon == viewModel.appIcon,
                                onClick = { viewModel.selectAppIcon(icon) },
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_app_icon_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    )
                }
            }

            item(key = "language") {
                SettingsSection(title = stringResource(R.string.settings_language)) {
                    SettingsRow(
                        title = stringResource(R.string.settings_app_language),
                        subtitle = AppLanguage.current?.let(AppLanguage::displayName)
                            ?: stringResource(R.string.settings_language_system),
                        onClick = { pickLanguage = true },
                    )
                }
            }

            item(key = "about") {
                SettingsSection(title = stringResource(R.string.settings_about)) {
                    SettingsRow(
                        title = "OpenCord ${BuildConfig.VERSION_NAME}",
                        subtitle = stringResource(
                            R.string.settings_discord_version,
                            BuildConfig.DISCORD_VERSION_NAME,
                            BuildConfig.DISCORD_VERSION_CODE.toString(),
                        ),
                    )
                    HorizontalDivider()
                    SettingsRow(
                        title = stringResource(R.string.settings_source_code),
                        subtitle = SOURCE_URL.removePrefix("https://"),
                        onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, SOURCE_URL.toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                    )
                    HorizontalDivider()
                    SettingsRow(
                        title = stringResource(R.string.settings_connection_stats),
                        subtitle = stringResource(R.string.settings_connection_stats_desc),
                        onClick = { connectionStats = GatewayStats.summary() },
                    )
                    if (lastCrash != null) {
                        HorizontalDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_last_crash),
                            subtitle = stringResource(R.string.settings_last_crash_desc),
                            onClick = { showCrash = true },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIconOption(
    icon: AppIcon,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = colorResource(icon.background),
            border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.size(64.dp),
        ) {
            Image(
                painter = painterResource(icon.foreground),
                contentDescription = icon.label,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = icon.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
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

/** Picks the app's language from its translations, or the system's */
@Composable
private fun LanguageDialog(onDismiss: () -> Unit) {
    val current = AppLanguage.current
    // Each named in its own language, so whoever reads it finds theirs
    val choices = remember {
        listOf<String?>(null) + AppLanguage.available.sortedBy { AppLanguage.displayName(it).lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_app_language)) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn {
                items(choices.size) { i ->
                    val tag = choices[i]
                    val selected = if (tag == null) current == null
                        else current != null && java.util.Locale.forLanguageTag(current) == java.util.Locale.forLanguageTag(tag)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                onDismiss()
                                if (tag != current) AppLanguage.set(tag)
                            }
                            .padding(vertical = 4.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 12.dp))
                        Text(
                            text = tag?.let(AppLanguage::displayName) ?: stringResource(R.string.settings_language_system),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = titleColor)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (onClick != null) {
        Surface(onClick = onClick, enabled = enabled, color = androidx.compose.ui.graphics.Color.Transparent) {
            content()
        }
    } else {
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        // The row handles clicks, so the switch is just the visual
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
