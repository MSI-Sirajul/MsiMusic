package com.msi.music.core.model.equalizer

import android.content.Context
import com.msi.music.R
import com.msi.music.core.model.audiodevice.AudioDevice
import com.msi.music.core.model.audiodevice.AudioDeviceType
import com.msi.music.extensions.utilities.DEFAULT_INFO_DELIMITER
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EqProfile(
    @SerialName("name")
    val name: String,
    @SerialName("levels")
    val levels: FloatArray,
    @SerialName("associations")
    val associations: Set<AudioDeviceType> = emptySet(),
    @SerialName("device_names")
    val deviceNames: Set<String> = emptySet(),
    val isCustom: Boolean = false,
    val isAutoEq: Boolean = false
) {

    val isValid: Boolean
        get() = name.isNotBlank() && levels.isNotEmpty()

    val numberOfBands: Int
        get() = levels.size

    fun matchesDeviceName(device: AudioDevice): Boolean {
        if (deviceNames.isEmpty()) return false
        val rawKey = deviceKeyFor(device)
        val cleanKey = device.getSuggestedAutoEqQuery()
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        return deviceNames.any { savedName ->
            (rawKey != null && savedName.equals(rawKey, ignoreCase = true)) ||
                (cleanKey != null && savedName.equals(cleanKey, ignoreCase = true))
        }
    }

    fun isLinkedToDevice(device: AudioDevice): Boolean {
        if (device == AudioDevice.Unknown) return false
        val deviceKey = deviceKeyFor(device)
        return if (deviceKey != null) {
            matchesDeviceName(device)
        } else {
            associations.contains(device.type)
        }
    }

    fun getName(context: Context): String {
        if (isCustom && name == CUSTOM_PROFILE_NAME) {
            return context.getString(R.string.custom)
        }
        return name
    }

    fun getDescription(context: Context): String {
        val description = mutableListOf(context.getString(R.string.graphic_eq_band_count, numberOfBands))
        if (isAutoEq) {
            description.add(context.getString(R.string.autoeq_label))
        }
        if (isCustom && name != CUSTOM_PROFILE_NAME) {
            description.add(context.getString(R.string.custom))
        }
        if (deviceNames.isNotEmpty()) {
            description.add(deviceNames.joinToString(", "))
        }
        return description.joinToString(DEFAULT_INFO_DELIMITER)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as EqProfile

        if (name != other.name) return false
        if (!levels.contentEquals(other.levels)) return false
        if (associations != other.associations) return false
        if (deviceNames != other.deviceNames) return false
        if (isCustom != other.isCustom) return false

        return true
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + levels.contentHashCode()
        result = 31 * result + associations.hashCode()
        result = 31 * result + deviceNames.hashCode()
        result = 31 * result + isCustom.hashCode()
        return result
    }

    companion object {
        const val CUSTOM_PROFILE_NAME = "Custom"

        fun deviceKeyFor(device: AudioDevice): String? {
            if (device == AudioDevice.Unknown) return null
            return device.modelQueryName
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        }
    }
}