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

package com.msi.music.ui.screen.onboard

import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import com.msi.music.App
import com.msi.music.MainActivity
import com.msi.music.extensions.extra
import com.msi.music.extensions.hasS
import com.msi.music.extensions.observeKeyAsState
import com.msi.music.ui.component.base.AbsBaseActivity
import com.msi.music.ui.theme.MSiMusicTheme
import com.msi.music.util.GENERAL_THEME
import com.msi.music.util.GeneralTheme
import com.msi.music.util.MATERIAL_YOU
import com.msi.music.util.ONBOARD_SHOWN
import kotlinx.parcelize.Parcelize

@Parcelize
data class OnboardParams(
    val requestPermissions: Boolean = false,
    val requestMusicFolders: Boolean = false,
    val mustBeCompleted: Boolean = true
) : Parcelable

class OnboardActivity : AbsBaseActivity() {

    private val params by extra<OnboardParams>(EXTRA_ONBOARD_PARAMS, OnboardParams())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val prefs = remember { PreferenceManager.getDefaultSharedPreferences(this) }

            val generalTheme by prefs.observeKeyAsState(GENERAL_THEME, GeneralTheme.AUTO)
            val materialYou by prefs.observeKeyAsState(MATERIAL_YOU, hasS())

            val steps = remember {
                buildList {
                    if (params.requestPermissions) add(OnboardStep.PERMISSIONS)
                    if (params.requestMusicFolders) add(OnboardStep.MUSIC_FOLDERS)
                }.ifEmpty { OnboardStep.entries }
            }

            MSiMusicTheme(
                darkTheme = when (generalTheme) {
                    GeneralTheme.LIGHT -> false
                    GeneralTheme.DARK -> true
                    else -> isSystemInDarkTheme()
                },
                dynamicColor = materialYou
            ) {
                OnboardScreen(
                    onFinish = {
                        prefs.edit { putBoolean(ONBOARD_SHOWN, true) }
                        if (params.mustBeCompleted) {
                            // The user successfully completed; we can launch the app again.
                            startActivity(
                                Intent(this, MainActivity::class.java)
                                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            )
                        }
                        finish()
                    },
                    onBackToExit = {
                        if (params.mustBeCompleted) {
                            finishAffinity()
                        } else {
                            finish()
                        }
                    },
                    // A restored backup replaces the preference file on disk, so the stale
                    // in-memory values must never be flushed over it.
                    onRestartRequired = { App.restart(this) },
                    availableSteps = steps
                )
            }
        }
    }

    companion object {
        const val EXTRA_ONBOARD_PARAMS = "onboard_params"
    }
}
