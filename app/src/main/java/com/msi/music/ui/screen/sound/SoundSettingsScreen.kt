package com.msi.music.ui.screen.sound

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ShapeDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msi.music.App
import com.msi.music.R
import com.msi.music.core.model.audiodevice.AudioDevice
import com.msi.music.core.model.audiodevice.BitPerfectState
import com.msi.music.core.model.equalizer.AudioPerformancePreset
import com.msi.music.extensions.hasR
import com.msi.music.ui.component.compose.BottomSheetDialogSurface
import com.msi.music.ui.component.compose.IconifiedSliderTrack
import com.msi.music.ui.component.compose.ShapedText
import com.msi.music.ui.component.compose.TitledCard
import com.msi.music.ui.screen.equalizer.EqualizerViewModel
import com.msi.music.ui.theme.SliderTokens
import org.koin.compose.viewmodel.koinViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SoundSettingsSheet(
    onOpenEqualizer: () -> Unit = {},
    viewModel: EqualizerViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val hapticFeedback = LocalHapticFeedback.current

    val outputDevice by viewModel.audioDevice.collectAsStateWithLifecycle()
    val bitPerfectState by viewModel.bitPerfectState.collectAsStateWithLifecycle()

    val equalizerSettings by viewModel.equalizerSettings.collectAsStateWithLifecycle()
    val soundSettings by viewModel.soundSettings.collectAsStateWithLifecycle()
    val isRestartRequired by viewModel.isAudioRestartRequired.collectAsStateWithLifecycle()

    val volume = soundSettings.volume
    val bitPerfect = soundSettings.bitPerfect
    val audioOffload = soundSettings.audioOffload
    val audioFloatOutput = soundSettings.audioFloatOutput
    val skipSilence = soundSettings.skipSilence
    val balance = soundSettings.balance
    val tempo = soundSettings.tempo

    val activePreset by remember(soundSettings) {
        derivedStateOf { AudioPerformancePreset.fromSoundSettings(soundSettings) }
    }
    val isBitPerfectActuallyActive by remember {
        derivedStateOf { bitPerfect && bitPerfectState.isActive }
    }
    val enableAudioEffects by remember {
        derivedStateOf { audioOffload.not() && isBitPerfectActuallyActive.not() && audioFloatOutput.not() }
    }

    var currentVolume by remember(volume.currentVolume) { mutableFloatStateOf(volume.currentVolume) }
    var centerBalance by remember(balance.center) { mutableFloatStateOf(balance.center) }
    var tempoSpeed by remember(tempo.speed) { mutableFloatStateOf(tempo.speed) }
    var tempoPitch by remember(tempo.actualPitch) { mutableFloatStateOf(tempo.actualPitch) }

    val volumeSliderState = rememberSliderState(currentVolume, trackRange = volume.volumeRange)
    LaunchedEffect(currentVolume) { volumeSliderState.value = currentVolume }

    val balanceSliderState = rememberSliderState(centerBalance, trackRange = balance.range)
    LaunchedEffect(centerBalance) { balanceSliderState.value = centerBalance }

    val tempoSpeedSliderState = rememberSliderState(tempoSpeed, trackRange = tempo.speedRange)
    LaunchedEffect(tempoSpeed) { tempoSpeedSliderState.value = tempoSpeed }

    val tempoPitchSliderState = rememberSliderState(tempoPitch, trackRange = tempo.pitchRange)
    LaunchedEffect(tempoSpeed, tempoPitch) {
        tempoPitchSliderState.value = if (tempo.isFixedPitch) tempoSpeed else tempoPitch
    }

    BottomSheetDialogSurface(
        title = { Text(text = stringResource(R.string.sound_settings)) }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            item(key = "audio_device", contentType = "device_info") {
                AudioDeviceInfo(
                    outputDevice = outputDevice,
                    bitPerfectState = bitPerfectState,
                    onClick = { viewModel.showOutputDeviceSelector(context) }
                )
            }

            item(key = "performance_preset", contentType = "preset_card") {
                AudioPerformancePresetCard(
                    activePreset = activePreset,
                    enabled = bitPerfect.not(),
                    isRestartRequired = isRestartRequired,
                    onSelectPreset = { preset ->
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
                        viewModel.applyAudioPerformancePreset(preset)
                    },
                    onRestartClick = {
                        (context as? Activity)?.let { App.restart(it) }
                    }
                )
            }

            item(key = "eq_quick_link", contentType = "eq_link") {
                val eqState = equalizerSettings.eqState
                val currentProfileName = equalizerSettings.currentProfile.getName(context)
                val dspSubtitle = when {
                    eqState.disableReason != null -> stringResource(
                        R.string.eq_dsp_status_bypassed,
                        stringResource(eqState.disableReason.titleRes)
                    )
                    eqState.isUsable -> stringResource(R.string.eq_dsp_status_active, currentProfileName)
                    else -> stringResource(R.string.eq_dsp_status_off)
                }
                EqualizerQuickLinkCard(
                    subtitle = dspSubtitle,
                    isActive = eqState.isUsable,
                    onClick = onOpenEqualizer
                )
            }

            item(key = "volume_balance", contentType = "volume_card") {
                TitledCard(
                    title = stringResource(R.string.volume_label),
                    titleEndContent = {
                        IconButton(
                            onClick = {
                                hapticFeedback.performHapticFeedback(
                                    HapticFeedbackType.Confirm
                                )
                                viewModel.setVolume(1f)
                                viewModel.setBalance(0f)
                            }
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_restart_alt_24dp),
                                tint = MaterialTheme.colorScheme.secondary,
                                contentDescription = stringResource(R.string.reset_balance),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { cardContentPadding ->
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(cardContentPadding)
                    ) {
                        Slider(
                            state = volumeSliderState,
                            onValueChange = {
                                currentVolume = it
                                viewModel.setVolume(it, apply = false)
                            },
                            onValueChangeFinished = {
                                hapticFeedback.performHapticFeedback(
                                    HapticFeedbackType.SegmentFrequentTick
                                )
                                viewModel.setVolume(currentVolume)
                            },
                            track = { sliderState ->
                                IconifiedSliderTrack(
                                    state = sliderState,
                                    icon = when {
                                        currentVolume > 0.50f -> painterResource(R.drawable.ic_volume_up_24dp)
                                        currentVolume > 0.10f -> painterResource(R.drawable.ic_volume_down_24dp)
                                        else -> painterResource(R.drawable.ic_volume_mute_24dp)
                                    },
                                    disabledIcon = painterResource(R.drawable.ic_volume_off_24dp),
                                    modifier = Modifier.height(SliderTokens.LargeTrackHeight)
                                )
                            },
                            enabled = !bitPerfectState.isActive || !bitPerfectState.isVolumeFixed,
                            modifier = Modifier.fillMaxWidth()
                        )

                        AnimatedVisibility(visible = enableAudioEffects) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Slider(
                                        state = balanceSliderState,
                                        onValueChange = {
                                            centerBalance = it
                                            viewModel.setBalance(it, apply = false)
                                        },
                                        onValueChangeFinished = {
                                            hapticFeedback.performHapticFeedback(
                                                HapticFeedbackType.SegmentFrequentTick
                                            )
                                            viewModel.setBalance(centerBalance)
                                        },
                                        track = {
                                            SliderDefaults.CenteredTrack(
                                                sliderState = it,
                                                trackCornerSize = SliderTokens.TrackCornerSize,
                                                modifier = Modifier.height(SliderTokens.LargeTrackHeight)
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp)

                                    ) {
                                        Text(
                                            text = stringResource(R.string.balance_left),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Start,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )

                                        Text(
                                            text = stringResource(R.string.balance_right),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.End,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "speed_pitch", contentType = "tempo_card") {
                AnimatedVisibility(visible = isBitPerfectActuallyActive.not()) {
                    TitledCard(
                        title = stringResource(R.string.speed_and_pitch_label),
                        titleEndContent = {
                            IconButton(
                                onClick = {
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.Confirm
                                    )
                                    viewModel.setTempo(isFixedPitch = tempo.isFixedPitch.not())
                                }
                            ) {
                                Icon(
                                    painter = if (tempo.isFixedPitch) {
                                        painterResource(R.drawable.ic_lock_24dp)
                                    } else {
                                        painterResource(R.drawable.ic_lock_open_24dp)
                                    },
                                    tint = MaterialTheme.colorScheme.secondary,
                                    contentDescription = stringResource(R.string.unlock_pitch_adjustment),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.Confirm
                                    )
                                    viewModel.setTempo(speed = 1f, pitch = 1f)
                                }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_restart_alt_24dp),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    contentDescription = stringResource(R.string.reset_tempo),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { cardContentPadding ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(cardContentPadding)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Slider(
                                    state = tempoSpeedSliderState,
                                    onValueChange = {
                                        tempoSpeed = it
                                        viewModel.setTempo(speed = it, apply = false)
                                    },
                                    onValueChangeFinished = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.SegmentFrequentTick
                                        )
                                        viewModel.setTempo(speed = tempoSpeed)
                                    },
                                    track = { sliderState ->
                                        IconifiedSliderTrack(
                                            state = sliderState,
                                            icon = painterResource(R.drawable.ic_speed_24dp),
                                            modifier = Modifier.height(SliderTokens.LargeTrackHeight)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                SoundSettingsValueText(
                                    text = "%.2fx".format(Locale.US, tempoSpeed),
                                    modifier = Modifier.widthIn(min = 48.dp)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val sliderValue = if (tempo.isFixedPitch) tempoSpeed else tempoPitch
                                Slider(
                                    state = tempoPitchSliderState,
                                    onValueChange = {
                                        tempoPitch = it
                                        viewModel.setTempo(pitch = it, apply = false)
                                    },
                                    onValueChangeFinished = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.SegmentFrequentTick
                                        )
                                        viewModel.setTempo(pitch = tempoPitch)
                                    },
                                    track = { sliderState ->
                                        IconifiedSliderTrack(
                                            state = sliderState,
                                            icon = painterResource(R.drawable.ic_edit_audio_24dp),
                                            modifier = Modifier.height(SliderTokens.LargeTrackHeight)
                                        )
                                    },
                                    enabled = tempo.isFixedPitch.not(),
                                    modifier = Modifier.weight(1f)
                                )

                                SoundSettingsValueText(
                                    text = "%.2fx".format(Locale.US, sliderValue),
                                    modifier = Modifier.widthIn(min = 48.dp)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        viewModel.setTempo(speed = 0.5f)
                                    },
                                    shape = ButtonGroupDefaults.connectedLeadingButtonShape,
                                    contentPadding = PaddingValues(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.speed_0_5x),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        viewModel.setTempo(speed = 0.8f)
                                    },
                                    shape = ShapeDefaults.Small,
                                    contentPadding = PaddingValues(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.speed_0_8x),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        viewModel.setTempo(speed = 1.0f)
                                    },
                                    shape = ShapeDefaults.Small,
                                    contentPadding = PaddingValues(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.speed_1_0x),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        viewModel.setTempo(speed = 1.2f)
                                    },
                                    shape = ShapeDefaults.Small,
                                    contentPadding = PaddingValues(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.speed_1_2x),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        hapticFeedback.performHapticFeedback(
                                            HapticFeedbackType.ContextClick
                                        )
                                        viewModel.setTempo(speed = 1.5f)
                                    },
                                    shape = ButtonGroupDefaults.connectedTrailingButtonShape,
                                    contentPadding = PaddingValues(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.speed_1_5x),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "advanced_settings", contentType = "advanced_card") {
                TitledCard(
                    title = stringResource(R.string.advanced_settings),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        /*
                        Bit-perfect is temporarily disabled due to incompatibilities
                        experienced by some users. While the necessary fixes are being made,
                        the feature will remain disabled for users.

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            LabeledSwitch(
                                checked = bitPerfect,
                                title = stringResource(R.string.bit_perfect_title),
                                description = stringResource(R.string.bit_perfect_description)
                            ) { checked ->
                                viewModel.setEnableBitPerfect(checked)
                            }
                        }
                         */

                        LabeledSwitch(
                            checked = audioOffload,
                            title = stringResource(R.string.enable_audio_offload_title),
                            description = stringResource(R.string.enable_audio_offload_description),
                            enabled = bitPerfect.not(),
                            modifier = Modifier.testTag("audio_offload_switch")
                        ) { checked ->
                            viewModel.setEnableAudioOffload(checked)
                        }

                        LabeledSwitch(
                            checked = audioFloatOutput,
                            title = stringResource(R.string.enable_audio_float_output_title),
                            description = stringResource(R.string.enable_audio_float_output_description),
                            modifier = Modifier.testTag("audio_float_output_switch")
                        ) { checked ->
                            viewModel.setEnableAudioFloatOutput(checked)
                        }

                        LabeledSwitch(
                            checked = skipSilence,
                            enabled = enableAudioEffects,
                            title = stringResource(R.string.skip_silence_title),
                            description = stringResource(R.string.skip_silence_description),
                            modifier = Modifier.testTag("skip_silence_switch")
                        ) { checked ->
                            viewModel.setEnableSkipSilences(checked)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioPerformancePresetCard(
    activePreset: AudioPerformancePreset?,
    enabled: Boolean,
    isRestartRequired: Boolean,
    onSelectPreset: (AudioPerformancePreset) -> Unit,
    onRestartClick: () -> Unit
) {
    TitledCard(
        title = stringResource(R.string.audio_performance_preset_title),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audio_performance_preset_card")
    ) { cardContentPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardContentPadding)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                modifier = Modifier.fillMaxWidth()
            ) {
                AudioPerformancePreset.entries.forEachIndexed { index, preset ->
                    val isSelected = activePreset == preset
                    val shape = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShape
                        AudioPerformancePreset.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShape
                        else -> ShapeDefaults.Small
                    }
                    if (isSelected) {
                        FilledTonalButton(
                            onClick = { onSelectPreset(preset) },
                            enabled = enabled,
                            shape = shape,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(preset.testTag)
                        ) {
                            Icon(
                                painter = painterResource(preset.iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(preset.titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSelectPreset(preset) },
                            enabled = enabled,
                            shape = shape,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(preset.testTag)
                        ) {
                            Icon(
                                painter = painterResource(preset.iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(preset.titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = activePreset,
                label = "preset_description"
            ) { preset ->
                if (preset != null) {
                    Text(
                        text = stringResource(preset.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isRestartRequired) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.audio_restart_required_message),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRestartClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("audio_restart_button")
                        ) {
                            Text(text = stringResource(R.string.action_restart_app))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AudioDeviceInfo(
    outputDevice: AudioDevice,
    bitPerfectState: BitPerfectState,
    onClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = hasR(), onClick = onClick)
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(outputDevice.type.iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.listening_on),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = outputDevice.getDeviceName(LocalContext.current),
                    style = MaterialTheme.typography.bodyLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                AnimatedVisibility(
                    visible = bitPerfectState.isActive,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    ShapedText(
                        text = stringResource(
                            R.string.bit_perfect_info,
                            bitPerfectState.encodingLabel,
                            bitPerfectState.sampleRateLabel
                        ),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledSwitch(
    checked: Boolean,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onStateChange: (Boolean) -> Unit
) {
    Row(
        modifier = modifier
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = {
                    onStateChange(!checked)
                }
            )
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMediumEmphasized,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = description,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = {
                onStateChange(it)
            },
            thumbContent = {
                if (checked) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            }
        )
    }
}

@Composable
private fun SoundSettingsValueText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondary
) {
    Text(
        text = text,
        color = color,
        maxLines = 1,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

@Composable
private fun EqualizerQuickLinkCard(
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isActive) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_equalizer_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.eq_dsp_pipeline_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = onClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("open_equalizer_button")
            ) {
                Text(text = stringResource(R.string.eq_open_equalizer_action))
            }
        }
    }
}