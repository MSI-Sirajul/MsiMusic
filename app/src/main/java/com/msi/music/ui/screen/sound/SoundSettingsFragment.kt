/*
 * Copyright (c) 2025 MSi Martínez Alvarado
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

package com.msi.music.ui.screen.sound

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.msi.music.MainActivity
import com.msi.music.R
import com.msi.music.extensions.currentFragment
import com.msi.music.extensions.isLandscape
import com.msi.music.ui.component.base.goToDestination
import com.msi.music.ui.screen.equalizer.EqualizerFragment
import com.msi.music.ui.screen.equalizer.EqualizerFragmentArgs
import com.msi.music.ui.theme.MSiMusicTheme

/**
 * @author MSi M. A. (Sirajul)
 */
class SoundSettingsFragment : BottomSheetDialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        if (isLandscape()) {
            (dialog as? BottomSheetDialog)?.let {
                it.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            }
        }
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                MSiMusicTheme {
                    SoundSettingsSheet(
                        onOpenEqualizer = {
                            val hostActivity = activity
                            dismissAllowingStateLoss()
                            if (hostActivity is MainActivity) {
                                if (hostActivity.currentFragment(R.id.fragment_container) is EqualizerFragment) {
                                    hostActivity.collapsePanel()
                                } else {
                                    goToDestination(
                                        activity = hostActivity,
                                        destinationId = R.id.nav_equalizer,
                                        args = EqualizerFragmentArgs.Builder()
                                            .setFromPlayer(true)
                                            .build()
                                            .toBundle()
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}