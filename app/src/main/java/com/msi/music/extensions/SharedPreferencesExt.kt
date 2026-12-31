/*
 * Copyright (c) 2026 MSi Martínez Alvarado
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

package com.msi.music.extensions

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember

@Composable
fun <T> SharedPreferences.observeKeyAsState(
    key: String,
    defaultValue: T,
    resolveValue: (key: String) -> T = { defaultValue }
): State<T> {
    val initialValue = remember(this, key, defaultValue) {
        readValue(key, defaultValue, resolveValue)
    }
    return produceState(initialValue = initialValue, key1 = this, key2 = key) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changedKey ->
            if (changedKey == key) {
                value = readValue(key, defaultValue, resolveValue)
            }
        }

        value = readValue(key, defaultValue, resolveValue)

        registerOnSharedPreferenceChangeListener(listener)

        awaitDispose {
            unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
}

@Suppress("UNCHECKED_CAST")
private fun <T> SharedPreferences.readValue(
    key: String,
    defaultValue: T,
    resolveValue: (key: String) -> T
): T = when (defaultValue) {
    is Boolean -> getBoolean(key, defaultValue) as T
    is String -> getString(key, defaultValue) as T
    is Int -> getInt(key, defaultValue) as T
    is Float -> getFloat(key, defaultValue) as T
    is Long -> getLong(key, defaultValue) as T
    else -> resolveValue(key)
}