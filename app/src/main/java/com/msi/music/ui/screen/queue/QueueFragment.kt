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

package com.msi.music.ui.screen.queue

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
import com.msi.music.R
import com.msi.music.extensions.getShareSongIntent
import com.msi.music.extensions.launchAndRepeatWithViewLifecycle
import com.msi.music.extensions.navigation.songDetailArgs
import com.msi.music.extensions.toChooser
import com.msi.music.ui.dialogs.playlists.AddToPlaylistDialog
import com.msi.music.ui.dialogs.songs.DeleteSongsDialog
import com.msi.music.ui.screen.player.PlayerViewModel
import com.msi.music.ui.theme.MSiMusicTheme
import org.koin.androidx.viewmodel.ext.android.activityViewModel

class QueueFragment : BottomSheetDialogFragment() {

    private val playerViewModel: PlayerViewModel by activityViewModel()

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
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
                    QueueScreen(
                        onAddToPlaylistClick = { songs ->
                            AddToPlaylistDialog.create(songs)
                                .show(childFragmentManager, "ADD_TO_PLAYLIST")
                        },
                        onDeleteSongClick = { song ->
                            DeleteSongsDialog.create(song)
                                .show(childFragmentManager, "DELETE_SONGS")
                        },
                        onShareClick = { song ->
                            startActivity(
                                requireContext()
                                    .getShareSongIntent(song)
                                    .toChooser(getString(R.string.action_share))
                            )
                        },
                        onDetailsClick = { song ->
                            findNavController()
                                .navigate(R.id.nav_song_details, songDetailArgs(song))
                        }
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.launchAndRepeatWithViewLifecycle {
            playerViewModel.queueFlow.collect { queue ->
                if (queue.isEmpty()) {
                    findNavController().navigateUp()
                }
            }
        }
    }
}