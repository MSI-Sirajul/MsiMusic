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

package com.msi.music.ui.screen.queue

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import com.msi.music.R
import com.msi.music.extensions.getShareSongIntent
import com.msi.music.extensions.navigation.findActivityNavController
import com.msi.music.extensions.navigation.songDetailArgs
import com.msi.music.extensions.toChooser
import com.msi.music.ui.dialogs.playlists.AddToPlaylistDialog
import com.msi.music.ui.dialogs.songs.DeleteSongsDialog
import com.msi.music.ui.theme.MSiMusicTheme

/**
 * Embedded side-by-side live queue pane shown alongside Now Playing on sw600dp+ screens.
 */
class SplitQueueFragment : Fragment() {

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
                        embedded = true,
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
                            findActivityNavController(R.id.fragment_container)
                                .navigate(R.id.nav_song_details, songDetailArgs(song))
                        }
                    )
                }
            }
        }
    }
}
