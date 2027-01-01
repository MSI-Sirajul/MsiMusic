@file:SuppressLint("LocalContextGetResourceValueCall")

package com.msi.music.ui.screen.equalizer

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msi.music.R
import com.msi.music.core.model.audiodevice.AudioDevice
import com.msi.music.core.model.equalizer.AudioPerformancePreset
import com.msi.music.core.model.equalizer.EqBand
import com.msi.music.core.model.equalizer.EqProfile
import com.msi.music.core.model.equalizer.EqState
import com.msi.music.extensions.showToast
import com.msi.music.ui.component.compose.BottomSheetDialogSurface
import com.msi.music.ui.component.compose.EqualizerWaveform
import com.msi.music.ui.component.compose.ShapedText
import com.msi.music.ui.component.compose.TitledCard
import org.koin.compose.viewmodel.koinViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QuickEqualizerSheet(
    onOpenFullEqualizer: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    eqViewModel: EqualizerViewModel = koinViewModel()
) {
    val context = LocalContext.current

    val equalizerSettings by eqViewModel.equalizerSettings.collectAsStateWithLifecycle()
    val audioDevice by eqViewModel.audioDevice.collectAsStateWithLifecycle()
    val isBypassedForCompare by eqViewModel.isBypassedForCompare.collectAsStateWithLifecycle()
    val eqProfiles by eqViewModel.eqProfiles.collectAsStateWithLifecycle(emptyList())
    val eqBands by eqViewModel.eqBands.collectAsStateWithLifecycle(emptyList())

    val eqState = equalizerSettings.eqState
    val currentProfile = equalizerSettings.currentProfile
    val bandCapabilities = equalizerSettings.bandCapabilities
    val bassBoost = equalizerSettings.bassBoost
    val virtualizer = equalizerSettings.virtualizer

    val deviceDisplayName = remember(audioDevice) {
        EqProfile.deviceKeyFor(audioDevice) ?: audioDevice.getDeviceName(context)
    }

    val bandResponseValues = remember(eqBands) {
        mutableStateListOf<Float>().apply {
            eqBands.forEach { add(it.value) }
        }
    }

    var expandBands by remember { mutableStateOf(false) }

    val uiEvent by eqViewModel.uiEvent.collectAsStateWithLifecycle(null)
    LaunchedEffect(uiEvent) {
        if (uiEvent is EqualizerUiEvent.Action) {
            val action = uiEvent as EqualizerUiEvent.Action
            if (action.messageRes != 0) {
                context.showToast(action.messageRes)
            }
        }
    }

    BottomSheetDialogSurface(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = stringResource(R.string.eq_quick_title))
                if (eqState.preferredBandCount > 0) {
                    ShapedText(
                        text = stringResource(R.string.graphic_eq_band_count, eqState.preferredBandCount),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            item(key = "quick_eq_header", contentType = "device_header") {
                QuickEqDeviceCard(
                    audioDevice = audioDevice,
                    deviceName = deviceDisplayName,
                    eqState = eqState,
                    isBypassedForCompare = isBypassedForCompare,
                    onToggleEq = { eqViewModel.setEqualizerState(it) },
                    onToggleBypass = { eqViewModel.setBypassForCompare(!isBypassedForCompare) },
                    onToggleAutoApply = { eqViewModel.setAutoApplyDevicePresets(it) }
                )
            }

            if (eqState.isDisabledByReason) {
                eqState.disableReason?.let { reason ->
                    item(key = "quick_eq_disabled", contentType = "disabled_card") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = stringResource(reason.titleRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (reason == EqState.DisableReason.AudioOffload) {
                                        FilledTonalButton(
                                            onClick = {
                                                eqViewModel.applyAudioPerformancePreset(
                                                    AudioPerformancePreset.Balanced
                                                )
                                            },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("quick_eq_balanced_button")
                                        ) {
                                            Text(stringResource(R.string.eq_switch_balanced_mode))
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onOpenSoundSettings,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.sound_settings))
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "quick_eq_presets", contentType = "presets_card") {
                    TitledCard(
                        title = stringResource(R.string.eq_quick_presets_header),
                        icon = painterResource(R.drawable.ic_equalizer_24dp),
                        titleEndContent = {
                            if (eqState.isUsable && bandResponseValues.any { it != 0f }) {
                                TextButton(
                                    onClick = { eqViewModel.resetCustomBandsToFlat() },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("quick_eq_flatten_button")
                                ) {
                                    Text(text = stringResource(R.string.eq_flatten_bands))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { padding ->
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(padding)
                        ) {
                            if (eqBands.isNotEmpty()) {
                                EqualizerWaveform(
                                    bands = bandResponseValues,
                                    valueRange = bandCapabilities.bandRange,
                                    enabled = eqState.isUsable && !isBypassedForCompare,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp)
                                )
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = eqProfiles,
                                    key = { "${it.name}_${it.isCustom}_${it.numberOfBands}" },
                                    contentType = { "quick_eq_preset_chip" }
                                ) { profile ->
                                    val isSelected = profile.name == currentProfile.name &&
                                        profile.isCustom == currentProfile.isCustom
                                    val isLinkedHere = !profile.isCustom && profile.isLinkedToDevice(audioDevice)
                                    FilterChip(
                                        selected = isSelected,
                                        enabled = eqState.isUsable,
                                        onClick = { eqViewModel.setEqualizerProfile(profile) },
                                        leadingIcon = if (isLinkedHere) {
                                            {
                                                Icon(
                                                    painter = painterResource(audioDevice.type.iconRes),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        label = {
                                            Text(
                                                text = profile.getName(context),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            if (eqState.isUsable && audioDevice != AudioDevice.Unknown) {
                                if (!currentProfile.isCustom) {
                                    val isLinked = currentProfile.isLinkedToDevice(audioDevice)
                                    FilledTonalButton(
                                        onClick = { eqViewModel.toggleProfileDeviceLink(currentProfile) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_eq_link_device_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                if (isLinked) R.drawable.ic_check_24dp else audioDevice.type.iconRes
                                            ),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isLinked) {
                                                stringResource(R.string.eq_quick_linked_device, deviceDisplayName)
                                            } else {
                                                stringResource(R.string.eq_quick_link_device, deviceDisplayName)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { eqViewModel.saveCustomProfileForCurrentDevice(deviceDisplayName) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_eq_save_device_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_save_24dp),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.eq_quick_save_for_device, deviceDisplayName),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (eqBands.isNotEmpty() && eqState.supported) {
                    item(key = "quick_eq_bands", contentType = "bands_card") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_graphic_eq_24dp),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.eq_quick_bands_toggle, eqBands.size),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = { expandBands = !expandBands },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("quick_eq_expand_bands_button")
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (expandBands) {
                                                    R.string.eq_quick_bands_hide
                                                } else {
                                                    R.string.eq_quick_bands_show
                                                }
                                            )
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = expandBands) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    ) {
                                        eqBands.forEachIndexed { index, band ->
                                            QuickBandRow(
                                                band = band,
                                                enabled = eqState.isUsable,
                                                onValueChange = { bandResponseValues[index] = it },
                                                onValueChangeFinished = { gain ->
                                                    eqViewModel.setCustomProfileBandGain(band.index, gain)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (bassBoost.supported || virtualizer.supported) {
                    item(key = "quick_eq_enhancements", contentType = "enhancements_card") {
                        TitledCard(
                            title = stringResource(R.string.sound_settings),
                            modifier = Modifier.fillMaxWidth()
                        ) { padding ->
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(padding)
                            ) {
                                if (bassBoost.supported) {
                                    val bassSliderState = rememberSliderState(
                                        value = bassBoost.strength,
                                        steps = 10,
                                        trackRange = bassBoost.strengthRange
                                    )
                                    LaunchedEffect(bassBoost.strength) {
                                        bassSliderState.value = bassBoost.strength
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.bassboost_label),
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(0.32f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Slider(
                                            state = bassSliderState,
                                            onValueChange = { bassSliderState.value = it },
                                            onValueChangeFinished = {
                                                eqViewModel.setBassBoost(
                                                    enabled = bassSliderState.value > 0f,
                                                    strength = bassSliderState.value
                                                )
                                            },
                                            enabled = eqState.isUsable,
                                            modifier = Modifier.weight(0.50f)
                                        )
                                        Text(
                                            text = "${((bassSliderState.value * 100) / bassBoost.strengthRange.endInclusive).toInt()}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.18f)
                                        )
                                    }
                                }

                                if (virtualizer.supported) {
                                    val virtSliderState = rememberSliderState(
                                        value = virtualizer.strength,
                                        steps = 10,
                                        trackRange = virtualizer.strengthRange
                                    )
                                    LaunchedEffect(virtualizer.strength) {
                                        virtSliderState.value = virtualizer.strength
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.virtualizer_label),
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(0.32f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Slider(
                                            state = virtSliderState,
                                            onValueChange = { virtSliderState.value = it },
                                            onValueChangeFinished = {
                                                eqViewModel.setVirtualizer(
                                                    enabled = virtSliderState.value > 0f,
                                                    strength = virtSliderState.value
                                                )
                                            },
                                            enabled = eqState.isUsable,
                                            modifier = Modifier.weight(0.50f)
                                        )
                                        Text(
                                            text = "${((virtSliderState.value * 100) / virtualizer.strengthRange.endInclusive).toInt()}%",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.18f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "quick_eq_actions", contentType = "footer_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onOpenSoundSettings,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_eq_sound_settings_button")
                    ) {
                        Text(
                            text = stringResource(R.string.sound_settings),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenFullEqualizer,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_eq_open_full_button")
                    ) {
                        Text(
                            text = stringResource(R.string.eq_quick_open_full),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickEqDeviceCard(
    audioDevice: AudioDevice,
    deviceName: String,
    eqState: EqState,
    isBypassedForCompare: Boolean,
    onToggleEq: (Boolean) -> Unit,
    onToggleBypass: () -> Unit,
    onToggleAutoApply: (Boolean) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(audioDevice.type.iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_output_device_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = deviceName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = eqState.isUsable,
                    enabled = eqState.supported && !eqState.isDisabledByReason,
                    onCheckedChange = onToggleEq,
                    modifier = Modifier.testTag("quick_eq_master_switch")
                )
            }

            if (eqState.supported && !eqState.isDisabledByReason) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = eqState.autoApplyDevicePresets,
                        onClick = { onToggleAutoApply(!eqState.autoApplyDevicePresets) },
                        leadingIcon = if (eqState.autoApplyDevicePresets) {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check_24dp),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        label = {
                            Text(
                                text = stringResource(R.string.eq_auto_apply_device_presets),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quick_eq_auto_apply_chip")
                    )

                    if (eqState.isUsable) {
                        FilterChip(
                            selected = isBypassedForCompare,
                            onClick = onToggleBypass,
                            label = {
                                Text(
                                    text = stringResource(
                                        if (isBypassedForCompare) R.string.eq_ab_bypass else R.string.eq_ab_active
                                    ),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quick_eq_bypass_chip")
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickBandRow(
    band: EqBand,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit
) {
    val sliderState = rememberSliderState(
        value = band.value,
        trackRange = band.valueRange
    )
    LaunchedEffect(band.value) {
        sliderState.value = band.value
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = band.readableFrequency,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(46.dp)
        )
        Slider(
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onValueChange(it)
            },
            onValueChangeFinished = { onValueChangeFinished(sliderState.value) },
            enabled = enabled,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "%+.1f dB".format(Locale.ROOT, sliderState.value),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(56.dp)
        )
    }
}
