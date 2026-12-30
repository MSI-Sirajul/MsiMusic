/*
 * Copyright (c) 2024 MSi Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.msi.music.core.model.audiodevice

import android.content.Context
import android.os.Build

/**
 * @author MSi M. A. (Sirajul)
 */
data class AudioDevice(
    val type: AudioDeviceType,
    private val productName: String?,
    val isPending: Boolean = false
) {

    val modelQueryName: String?
        get() = if (type.isProduct) productName?.trim()?.takeIf { it.isNotEmpty() } else null

    fun getSuggestedAutoEqQuery(): String? {
        val raw = modelQueryName ?: return null
        val cleaned = raw
            .replace(Regex("""\s*\((LE|Hands-Free|HFP|A2DP|Stereo)\)\s*""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s*-\s*(LE|Hands-Free|Audio|Stereo)\s*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned.ifEmpty { raw }
    }

    fun getDeviceName(context: Context, renameDeviceOutput: Boolean = true): String {
        if (type.isProduct && !productName.isNullOrEmpty()) {
            return productName
        }
        if (type.isThisDeviceOutput && renameDeviceOutput) {
            return "${Build.MANUFACTURER} ${Build.MODEL}"
        }
        return context.getString(type.nameRes)
    }

    companion object {
        /**
         * Constant describing an unknown audio device.
         */
        val Unknown = AudioDevice(AudioDeviceType.Unknown, null)
    }
}