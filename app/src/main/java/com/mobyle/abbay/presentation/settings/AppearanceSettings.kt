package com.mobyle.abbay.presentation.settings

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mobyle.abbay.R
import com.mobyle.abbay.presentation.common.widgets.AbbayDropdownMenu
import com.mobyle.abbay.presentation.common.widgets.AbbayMenuItem
import com.mobyle.abbay.presentation.readalong.rememberIsTouchExplorationOn
import com.settings.AppLanguage
import com.settings.AppSettings
import com.settings.ProgressLabels
import com.settings.ThemeMode

@Composable
fun AppearanceSettings(viewModel: SettingsViewModel) {
    val themeMode by viewModel.themeMode.collectAsState()
    val dynamicColor by viewModel.dynamicColor.collectAsState()
    val settings by viewModel.listeningSettings.collectAsState()
    val language by viewModel.language.collectAsState()
    val activity = LocalContext.current as? Activity
    var isRecreationPending by remember { mutableStateOf(false) }

    Column {
        SectionHeader(R.string.settings_appearance)
        ThemeSetting(themeMode, viewModel::changeThemeMode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingItem(text = stringResource(R.string.settings_dynamic_color)) {
                SettingSwitch(dynamicColor, viewModel::changeDynamicColor)
            }
        }
        DisplaySettings(settings, viewModel::changeListeningSettings)
        ChoiceSetting(
            label = stringResource(R.string.settings_language),
            options = AppLanguage.entries,
            selected = language,
            optionLabel = { stringResource(it.labelResource()) },
            onSelect = { chosen ->
                if (chosen != language) {
                    viewModel.changeLanguage(chosen)
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) isRecreationPending = true
                }
            },
        )
        if (isRecreationPending) {
            LaunchedEffect(Unit) {
                withFrameNanos { }
                activity?.recreate()
            }
        }
    }
}

@Composable
fun PrivacySettings(viewModel: SettingsViewModel) {
    val shareDiagnostics by viewModel.shareDiagnostics.collectAsState()
    Column {
        SettingItem(text = stringResource(R.string.settings_share_diagnostics)) {
            SettingSwitch(shareDiagnostics, viewModel::changeShareDiagnostics)
        }
        Text(
            text = stringResource(R.string.settings_privacy_text),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/**
 * Features still being tried out: Read-along. Not drawn while TalkBack runs (as on iOS, where the owner chose not to
 * offer the experimental switch to screen-reader users); the stored setting is left as it is. Turning it off deletes
 * every transcript and speech model it made.
 */
@Composable
fun ExperimentalSettings(viewModel: SettingsViewModel) {
    if (rememberIsTouchExplorationOn()) return
    val isEnabled by viewModel.readAlongEnabled.collectAsState()
    Column {
        SectionHeader(R.string.settings_experimental)
        SwitchSetting(R.string.read_along_toggle, isEnabled, onChange = viewModel::changeReadAlongEnabled)
        Text(
            text = stringResource(R.string.read_along_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun DisplaySettings(settings: AppSettings, change: ((AppSettings) -> AppSettings) -> Unit) {
    SwitchSetting(R.string.settings_cover_on_lock_screen, settings.coverOnLockScreen) { enabled ->
        change { it.copy(coverOnLockScreen = enabled) }
    }
    SwitchSetting(
        R.string.settings_keep_screen_on,
        settings.keepScreenOnWhileCharging,
        info = R.string.settings_info_keep_screen_on,
    ) { enabled ->
        change { it.copy(keepScreenOnWhileCharging = enabled) }
    }
    if (settings.keepScreenOnWhileCharging) StandbySettings(settings, change)
    ChoiceSetting(
        label = stringResource(R.string.settings_progress_labels),
        info = R.string.settings_info_progress_labels,
        options = ProgressLabels.entries,
        selected = settings.progressLabels,
        optionLabel = { labels ->
            stringResource(
                when (labels) {
                    ProgressLabels.ELAPSED_AND_REMAINING -> R.string.progress_elapsed_remaining
                    ProgressLabels.ELAPSED_AND_TOTAL -> R.string.progress_elapsed_total
                }
            )
        },
        onSelect = { labels -> change { it.copy(progressLabels = labels) } },
    )
}

@Composable
private fun StandbySettings(settings: AppSettings, change: ((AppSettings) -> AppSettings) -> Unit) {
    SwitchSetting(R.string.settings_standby, settings.standbyEnabled, info = R.string.settings_info_standby) { enabled ->
        change { it.copy(standbyEnabled = enabled) }
    }
    if (!settings.standbyEnabled) return
    ChoiceSetting(
        label = stringResource(R.string.settings_standby_delay),
        options = STANDBY_DELAY_SECONDS,
        selected = settings.standbyDelaySeconds,
        optionLabel = { seconds ->
            if (seconds < SECONDS_PER_MINUTE) {
                stringResource(R.string.settings_seconds, seconds)
            } else {
                stringResource(R.string.player_minutes, seconds / SECONDS_PER_MINUTE)
            }
        },
        onSelect = { seconds -> change { it.copy(standbyDelaySeconds = seconds) } },
    )
    SwitchSetting(R.string.settings_standby_dim, settings.standbyDim) { enabled ->
        change { it.copy(standbyDim = enabled) }
    }
    SwitchSetting(
        R.string.settings_standby_shift,
        settings.standbyShiftContent,
        info = R.string.settings_info_standby_shift,
    ) { enabled ->
        change { it.copy(standbyShiftContent = enabled) }
    }
}

@Composable
private fun ThemeSetting(themeMode: ThemeMode, onChange: (ThemeMode) -> Unit) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box {
        SettingItem(text = stringResource(R.string.settings_theme), onClick = { isMenuOpen = true }) {
            Text(
                text = stringResource(themeMode.labelResource()),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(end = 16.dp),
            )
        }
        AbbayDropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            ThemeMode.entries.forEach { mode ->
                AbbayMenuItem(
                    text = stringResource(mode.labelResource()),
                    selected = mode == themeMode,
                    onClick = {
                        isMenuOpen = false
                        onChange(mode)
                    },
                )
            }
        }
    }
}

@Composable
internal fun SettingSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.tertiary,
            checkedTrackColor = MaterialTheme.colorScheme.tertiary,
        ),
    )
}

@Composable
internal fun SectionHeader(labelResource: Int) {
    Text(
        text = stringResource(labelResource).uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECTION_HEADER_ALPHA),
        modifier = Modifier
            .padding(start = 16.dp, top = 24.dp, bottom = 6.dp)
            .semantics { heading() },
    )
}

private fun AppLanguage.labelResource(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_system
    AppLanguage.ENGLISH -> R.string.language_english
    AppLanguage.PORTUGUESE -> R.string.language_portuguese
    AppLanguage.SPANISH -> R.string.language_spanish
}

private fun ThemeMode.labelResource(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
    ThemeMode.BLACK -> R.string.theme_black
}

private const val SECTION_HEADER_ALPHA = 0.7f
private const val SECONDS_PER_MINUTE = 60
private val STANDBY_DELAY_SECONDS = listOf(15, 30, 60, 120)
