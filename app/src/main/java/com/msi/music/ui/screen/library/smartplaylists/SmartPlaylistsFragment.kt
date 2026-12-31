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

package com.msi.music.ui.screen.library.smartplaylists

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.msi.music.core.model.shuffle.OpenShuffleMode
import com.msi.music.extensions.materialSharedAxis
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.screen.library.ReloadType
import com.msi.music.ui.screen.player.PlayerViewModel
import com.msi.music.ui.theme.MSiMusicTheme
import org.koin.androidx.viewmodel.ext.android.activityViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel

class SmartPlaylistsFragment : Fragment() {

    private val smartPlaylistsViewModel: SmartPlaylistsViewModel by viewModel()
    private val playerViewModel: PlayerViewModel by activityViewModel()
    private val libraryViewModel: LibraryViewModel by activityViewModel()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(requireContext()).apply {
            isTransitionGroup = true
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed
            )
            setContent {
                MSiMusicTheme {
                    SmartPlaylistsScreen(
                        onBackClick = { findNavController().navigateUp() },
                        onPlaySongs = { songs, startPos ->
                            playerViewModel.openQueue(
                                queue = songs,
                                position = startPos,
                                shuffleMode = OpenShuffleMode.Off
                            )
                        },
                        onShuffleSongs = { songs ->
                            playerViewModel.openAndShuffleQueue(songs)
                        },
                        onPlaylistSaved = {
                            libraryViewModel.forceReload(ReloadType.Playlists)
                        },
                        smartPlaylistsViewModel = smartPlaylistsViewModel,
                        libraryViewModel = libraryViewModel
                    )
                }
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        materialSharedAxis(view)
    }

    override fun onResume() {
        super.onResume()
        smartPlaylistsViewModel.refresh(force = false)
    }
}
