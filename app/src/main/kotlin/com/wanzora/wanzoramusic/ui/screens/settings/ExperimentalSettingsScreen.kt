package com.wanzora.wanzoramusic.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import com.wanzora.wanzoramusic.ui.component.AppSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.wanzora.wanzoramusic.R
import com.wanzora.wanzoramusic.constants.CrossmixTestToolsKey
import com.wanzora.wanzoramusic.constants.ForcePlaybackKey
import com.wanzora.wanzoramusic.constants.ShowStreamSourceToastKey
import com.wanzora.wanzoramusic.constants.ForceYtBackdropBlur1500Key
import com.wanzora.wanzoramusic.constants.HapticFocus
import com.wanzora.wanzoramusic.constants.HapticFocusKey
import com.wanzora.wanzoramusic.constants.HapticSensitivity
import com.wanzora.wanzoramusic.constants.MusicHapticsEnabledKey
import com.wanzora.wanzoramusic.constants.MusicHapticsSensitivityKey
import com.wanzora.wanzoramusic.constants.SetupCompletedKey
import com.wanzora.wanzoramusic.ui.component.LocalBottomSheetPageState
import com.wanzora.wanzoramusic.ui.component.SettingsGroup
import com.wanzora.wanzoramusic.ui.component.SettingsGroupStyle
import com.wanzora.wanzoramusic.ui.component.SubSettingsScaffold
import com.wanzora.wanzoramusic.ui.component.SettingsItem
import com.wanzora.wanzoramusic.ui.screens.recap.showRewarpStory
import com.wanzora.wanzoramusic.utils.dataStore
import com.wanzora.wanzoramusic.utils.rememberEnumPreference
import com.wanzora.wanzoramusic.utils.rememberPreference
import com.wanzora.wanzoramusic.constants.SimulateForkKey
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentalSettingsScreen(navController: NavController) {
    val (musicHapticsEnabled, onMusicHapticsEnabledChange) = rememberPreference(MusicHapticsEnabledKey, defaultValue = false)
    val (musicHapticsSensitivity, onMusicHapticsSensitivityChange) = rememberEnumPreference(MusicHapticsSensitivityKey, defaultValue = HapticSensitivity.MEDIUM)
    val (hapticFocus, onHapticFocusChange) = rememberEnumPreference(HapticFocusKey, defaultValue = HapticFocus.VIBE)
    val (showBigDiscStyles, onShowBigDiscStylesChange) = rememberPreference(
        com.wanzora.wanzoramusic.constants.ShowBigDiscStylesKey,
        defaultValue = false,
    )
    val (forceRecap, onForceRecapChange) = rememberPreference(
        com.wanzora.wanzoramusic.constants.ForceMonthlyRecapKey,
        defaultValue = false,
    )
    val (forceYtBackdropBlur1500, onForceYtBackdropBlur1500Change) = rememberPreference(
        ForceYtBackdropBlur1500Key,
        defaultValue = false,
    )

    val (crossmixTestTools, onCrossmixTestToolsChange) = rememberPreference(
        CrossmixTestToolsKey,
        defaultValue = false,
    )
    val crossmixTools = crossmixTestItems(isVisible = crossmixTestTools)
    val (sourceBanner, onSourceBannerChange) = rememberPreference(ShowStreamSourceToastKey, defaultValue = false)
    val (forcePlayback, onForcePlaybackChange) = rememberPreference(ForcePlaybackKey, defaultValue = false)
    val (simulateFork, onSimulateForkChange) = rememberPreference(SimulateForkKey, defaultValue = false)
    val (streamBackend, onStreamBackendChange) = rememberEnumPreference(
        com.wanzora.wanzoramusic.constants.StreamBackendKey,
        defaultValue = com.wanzora.wanzoramusic.constants.StreamBackend.INNERTUBEX,
    )
    val streamBackendTitle = stringResource(R.string.experimental_stream_backend)
    // off by default: the whole app stays upright until the wide layout is ready
    val (landscapeUnlocked, onLandscapeUnlockedChange) = rememberPreference(
        com.wanzora.wanzoramusic.constants.LandscapeUnlockedKey,
        defaultValue = false,
    )
    val unlockLandscapeTitle = stringResource(R.string.experimental_unlock_landscape)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = LocalBottomSheetPageState.current

    SubSettingsScaffold(
        title = stringResource(R.string.experimental_settings_title),
        onBack = { navController.navigateUp() },
    ) {
            SettingsGroup(
                style = SettingsGroupStyle.Grouped,
                items = buildList {
                    add(
                        SettingsItem(
                            title = { Text(unlockLandscapeTitle) },
                            highlightKey = unlockLandscapeTitle,
                            icon = painterResource(R.drawable.screen_rotation),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onLandscapeUnlockedChange(!landscapeUnlocked) },
                            trailingContent = {
                                AppSwitch(checked = landscapeUnlocked, onCheckedChange = onLandscapeUnlockedChange)
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_import_sync_title)) },
                            highlightKey = "Import & sync",
                            icon = painterResource(R.drawable.sync),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { navController.navigate(com.wanzora.wanzoramusic.ui.screens.settings.importsync.ImportSyncRoute) }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_crossmix_tools_title)) },
                            highlightKey = "Crossmix test tools",
                            icon = painterResource(R.drawable.graphic_eq),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onCrossmixTestToolsChange(!crossmixTestTools) },
                            trailingContent = {
                                AppSwitch(
                                    checked = crossmixTestTools,
                                    onCheckedChange = onCrossmixTestToolsChange,
                                )
                            }
                        )
                    )
                    crossmixTools.forEach { add(it.copy(isSubOption = true)) }
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_show_stream_source_title)) },
                            highlightKey = "Show where songs play from",
                            icon = painterResource(R.drawable.info),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onSourceBannerChange(!sourceBanner) },
                            trailingContent = {
                                AppSwitch(checked = sourceBanner, onCheckedChange = onSourceBannerChange)
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(streamBackendTitle) },
                            highlightKey = streamBackendTitle,
                            description = {
                                Text(
                                    stringResource(
                                        when (streamBackend) {
                                            com.wanzora.wanzoramusic.constants.StreamBackend.INNERTUBEX -> R.string.experimental_stream_backend_innertubex
                                            com.wanzora.wanzoramusic.constants.StreamBackend.CLASSIC -> R.string.experimental_stream_backend_classic
                                        }
                                    )
                                )
                            },
                            icon = painterResource(R.drawable.key),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = {
                                onStreamBackendChange(
                                    when (streamBackend) {
                                        com.wanzora.wanzoramusic.constants.StreamBackend.INNERTUBEX -> com.wanzora.wanzoramusic.constants.StreamBackend.CLASSIC
                                        com.wanzora.wanzoramusic.constants.StreamBackend.CLASSIC -> com.wanzora.wanzoramusic.constants.StreamBackend.INNERTUBEX
                                    }
                                )
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_force_playback_title)) },
                            highlightKey = "Force playback",
                            icon = painterResource(R.drawable.play),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onForcePlaybackChange(!forcePlayback) },
                            trailingContent = {
                                AppSwitch(checked = forcePlayback, onCheckedChange = onForcePlaybackChange)
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_simulate_fork_title)) },
                            highlightKey = "Pretend to be a fork",
                            icon = painterResource(R.drawable.lock),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onSimulateForkChange(!simulateFork) },
                            trailingContent = {
                                AppSwitch(checked = simulateFork, onCheckedChange = onSimulateForkChange)
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_force_yt_blur_title)) },
                            highlightKey = "Force 1500 px YouTube blur",
                            icon = painterResource(R.drawable.tune),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onForceYtBackdropBlur1500Change(!forceYtBackdropBlur1500) },
                            trailingContent = {
                                AppSwitch(
                                    checked = forceYtBackdropBlur1500,
                                    onCheckedChange = onForceYtBackdropBlur1500Change,
                                )
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_force_recap_title)) },
                            highlightKey = "Force show monthly recap",
                            icon = painterResource(R.drawable.history),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onForceRecapChange(!forceRecap) },
                            trailingContent = {
                                AppSwitch(
                                    checked = forceRecap,
                                    onCheckedChange = onForceRecapChange,
                                )
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_rewarp_title)) },
                            highlightKey = "Rewarp",
                            icon = painterResource(R.drawable.ic_mochy_mark),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { sheetState.showRewarpStory(anytime = true) },
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_big_disc_title)) },
                            highlightKey = "Big disc cover styles",
                            icon = painterResource(R.drawable.album),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onShowBigDiscStylesChange(!showBigDiscStyles) },
                            trailingContent = {
                                AppSwitch(
                                    checked = showBigDiscStyles,
                                    onCheckedChange = onShowBigDiscStylesChange,
                                )
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_music_haptics_title)) },
                            highlightKey = "Music haptics",
                            icon = painterResource(R.drawable.music_note),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { onMusicHapticsEnabledChange(!musicHapticsEnabled) },
                            trailingContent = {
                                AppSwitch(checked = musicHapticsEnabled, onCheckedChange = onMusicHapticsEnabledChange)
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_haptic_sensitivity_title)) },
                            description = {
                                Text(
                                    when (musicHapticsSensitivity) {
                                        HapticSensitivity.LOW -> stringResource(R.string.experimental_haptic_sensitivity_low)
                                        HapticSensitivity.MEDIUM -> stringResource(R.string.experimental_haptic_sensitivity_medium)
                                        HapticSensitivity.HIGH -> stringResource(R.string.experimental_haptic_sensitivity_high)
                                    }
                                )
                            },
                            icon = painterResource(R.drawable.sliders),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            enabled = musicHapticsEnabled,
                            onClick = {
                                onMusicHapticsSensitivityChange(
                                    when (musicHapticsSensitivity) {
                                        HapticSensitivity.LOW -> HapticSensitivity.MEDIUM
                                        HapticSensitivity.MEDIUM -> HapticSensitivity.HIGH
                                        HapticSensitivity.HIGH -> HapticSensitivity.LOW
                                    }
                                )
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_haptic_focus_title)) },
                            description = {
                                Text(
                                    when (hapticFocus) {
                                        HapticFocus.BALANCE -> stringResource(R.string.experimental_haptic_focus_balance)
                                        HapticFocus.VOCAL -> stringResource(R.string.experimental_haptic_focus_vocal)
                                        HapticFocus.VIBE -> stringResource(R.string.experimental_haptic_focus_vibe)
                                        HapticFocus.BASS -> stringResource(R.string.experimental_haptic_focus_bass)
                                    }
                                )
                            },
                            icon = painterResource(R.drawable.equalizer),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            enabled = musicHapticsEnabled,
                            onClick = {
                                onHapticFocusChange(
                                    when (hapticFocus) {
                                        HapticFocus.BALANCE -> HapticFocus.VOCAL
                                        HapticFocus.VOCAL -> HapticFocus.VIBE
                                        HapticFocus.VIBE -> HapticFocus.BASS
                                        HapticFocus.BASS -> HapticFocus.BALANCE
                                    }
                                )
                            }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_cipher_title)) },
                            highlightKey = "Cipher",
                            icon = painterResource(R.drawable.key),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { navController.navigate("cipher_settings") }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_playback_diagnostics_title)) },
                            highlightKey = "Playback diagnostics",
                            icon = painterResource(R.drawable.info),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = { navController.navigate("playback_diagnostics") }
                        )
                    )
                    add(
                        SettingsItem(
                            title = { Text(stringResource(R.string.experimental_repeat_setup_title)) },
                            highlightKey = "Repeat initial setup",
                            icon = painterResource(R.drawable.restore),
                            iconShape = com.wanzora.wanzoramusic.ui.theme.CircleShape,
                            onClick = {
                                coroutineScope.launch {
                                    context.dataStore.updateData { prefs ->
                                        prefs.toMutablePreferences().apply {
                                            set(SetupCompletedKey, false)
                                        }
                                    }
                                }
                            }
                        )
                    )
                }
            )
    }
}
