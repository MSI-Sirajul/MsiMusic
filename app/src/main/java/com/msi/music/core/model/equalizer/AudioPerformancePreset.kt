package com.msi.music.core.model.equalizer

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.msi.music.R

enum class AudioPerformancePreset(
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    @param:DrawableRes val iconRes: Int,
    val testTag: String
) {
    Battery(
        titleRes = R.string.audio_preset_battery,
        descriptionRes = R.string.audio_preset_battery_description,
        iconRes = R.drawable.ic_battery_saver_24dp,
        testTag = "audio_preset_battery_button"
    ),
    Balanced(
        titleRes = R.string.audio_preset_balanced,
        descriptionRes = R.string.audio_preset_balanced_description,
        iconRes = R.drawable.ic_equalizer_24dp,
        testTag = "audio_preset_balanced_button"
    ),
    Audiophile(
        titleRes = R.string.audio_preset_audiophile,
        descriptionRes = R.string.audio_preset_audiophile_description,
        iconRes = R.drawable.ic_sound_sampler_24dp,
        testTag = "audio_preset_audiophile_button"
    );

    companion object {
        fun fromSoundSettings(settings: SoundSettings): AudioPerformancePreset? {
            if (settings == SoundSettings.Unspecified || settings.bitPerfect) {
                return null
            }
            return when {
                settings.audioFloatOutput && !settings.audioOffload -> Audiophile
                settings.audioOffload && !settings.audioFloatOutput -> Battery
                !settings.audioOffload && !settings.audioFloatOutput -> Balanced
                else -> null
            }
        }
    }
}
