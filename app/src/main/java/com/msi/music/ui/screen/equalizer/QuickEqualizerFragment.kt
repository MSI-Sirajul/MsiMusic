package com.msi.music.ui.screen.equalizer

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.msi.music.MainActivity
import com.msi.music.R
import com.msi.music.extensions.currentFragment
import com.msi.music.extensions.isLandscape
import com.msi.music.ui.component.base.goToDestination
import com.msi.music.ui.theme.MSiMusicTheme

class QuickEqualizerFragment : BottomSheetDialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        if (isLandscape()) {
            (dialog as? BottomSheetDialog)?.behavior?.state = BottomSheetBehavior.STATE_EXPANDED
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
                    QuickEqualizerSheet(
                        onOpenFullEqualizer = {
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
                        },
                        onOpenSoundSettings = {
                            val parentNav = runCatching { findNavController() }.getOrNull()
                            dismissAllowingStateLoss()
                            parentNav?.navigate(R.id.nav_sound_settings)
                        }
                    )
                }
            }
        }
    }
}
