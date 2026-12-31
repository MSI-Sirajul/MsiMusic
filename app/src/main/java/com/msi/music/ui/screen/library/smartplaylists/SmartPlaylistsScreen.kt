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

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msi.music.R
import com.msi.music.core.model.LibraryMargin
import com.msi.music.data.model.Song
import com.msi.music.extensions.media.asNumberOfSongs
import com.msi.music.extensions.media.asReadableDuration
import com.msi.music.extensions.media.displayArtistName
import com.msi.music.extensions.media.songDurationStr
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.EmptyView
import com.msi.music.ui.component.compose.MediaImage
import com.msi.music.ui.component.compose.rememberAppBarMode
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.theme.MSiMotion
import com.msi.music.ui.theme.pressScale
import org.koin.compose.viewmodel.koinActivityViewModel
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistsScreen(
    onBackClick: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onPlaylistSaved: () -> Unit,
    smartPlaylistsViewModel: SmartPlaylistsViewModel = koinViewModel(),
    libraryViewModel: LibraryViewModel = koinActivityViewModel()
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val uiState by smartPlaylistsViewModel.uiState.collectAsStateWithLifecycle()
    val isRefreshing by smartPlaylistsViewModel.isRefreshing.collectAsStateWithLifecycle()
    val miniPlayerMargin by libraryViewModel.getMiniPlayerMargin().observeAsState(LibraryMargin(0))
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    var previewMix by remember { mutableStateOf<SmartMix?>(null) }

    LaunchedEffect(Unit) {
        smartPlaylistsViewModel.savedPlaylistEvents.collect { savedName ->
            onPlaylistSaved()
            snackbarHostState.showSnackbar(
                context.getString(R.string.smart_mix_saved_playlist, savedName)
            )
        }
    }

    val headerMode = rememberAppBarMode()

    CollapsibleAppBarScaffold(
        title = stringResource(R.string.smart_playlists_title),
        onBackClick = onBackClick,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        headerMode = headerMode,
        miniPlayerMargin = miniPlayerMargin.totalMargin
    ) { contentPadding ->
        val mergedPadding = remember(contentPadding, layoutDirection) {
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp
            )
        }

        val pullToRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { smartPlaylistsViewModel.refresh(force = true) },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = contentPadding.calculateTopPadding())
                )
            },
            modifier = Modifier.fillMaxSize()
        ) {
            AnimatedContent(
                targetState = uiState,
                contentKey = { it::class },
                transitionSpec = { MSiMotion.fadeThrough() },
                label = "smart_playlists_ui_state",
                modifier = Modifier.fillMaxSize()
            ) { state ->
                when (state) {
                    is SmartPlaylistsUiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(mergedPadding)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }
                    }

                    is SmartPlaylistsUiState.Empty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(mergedPadding)
                        ) {
                            EmptyView(
                                icon = painterResource(R.drawable.ic_instant_mix_24dp),
                                title = stringResource(R.string.smart_mix_empty_title),
                                subtitle = stringResource(R.string.smart_mix_empty_subtitle),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    is SmartPlaylistsUiState.Success -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = mergedPadding,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "subtitle", contentType = "subtitle") {
                                Text(
                                    text = stringResource(R.string.smart_playlists_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }

                            items(
                                items = state.mixes,
                                key = { it.id.name },
                                contentType = { "smart_mix_card" }
                            ) { mix ->
                                val mixTitle = stringResource(mix.titleRes)
                                SmartMixCard(
                                    mix = mix,
                                    title = mixTitle,
                                    onCardClick = { previewMix = mix },
                                    onPlayClick = { onPlaySongs(mix.songs, 0) },
                                    onShuffleClick = { onShuffleSongs(mix.songs) },
                                    onSaveClick = {
                                        smartPlaylistsViewModel.saveMixAsPlaylist(mixTitle, mix.songs)
                                    },
                                    modifier = Modifier.animateItem(
                                        placementSpec = MSiMotion.itemPlacementSpec()
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewMix?.let { mix ->
        val mixTitle = stringResource(mix.titleRes)
        ModalBottomSheet(
            onDismissRequest = { previewMix = null }
        ) {
            SmartMixPreviewSheet(
                mix = mix,
                title = mixTitle,
                onPlayFromIndex = { index ->
                    onPlaySongs(mix.songs, index)
                    previewMix = null
                },
                onShuffle = {
                    onShuffleSongs(mix.songs)
                    previewMix = null
                },
                onSave = {
                    smartPlaylistsViewModel.saveMixAsPlaylist(mixTitle, mix.songs)
                    previewMix = null
                }
            )
        }
    }
}

@Composable
private fun SmartMixCard(
    mix: SmartMix,
    title: String,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val previewRowState = rememberLazyListState()
    val previewSongs = remember(mix.songs) { mix.songs.take(6) }
    val statsText = remember(context, mix.songs.size, mix.totalDurationMs) {
        "${mix.songs.size.asNumberOfSongs(context)} • ${
            mix.totalDurationMs.asReadableDuration(readableFormat = true)
        }"
    }

    Card(
        onClick = onCardClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .testTag("smart_mix_card_${mix.id.name.lowercase()}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(mix.iconRes),
                            contentDescription = null
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(mix.descriptionRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = statsText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(
                    onClick = onSaveClick,
                    modifier = Modifier.testTag("smart_mix_save_${mix.id.name.lowercase()}")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_playlist_add_24dp),
                        contentDescription = stringResource(R.string.smart_mix_save_as_playlist)
                    )
                }
            }

            LazyRow(
                state = previewRowState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(
                    items = previewSongs,
                    key = { it.id },
                    contentType = { "preview_thumb" }
                ) { song ->
                    MediaImage(
                        model = song,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("smart_mix_play_${mix.id.name.lowercase()}")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.action_play))
                }

                FilledTonalButton(
                    onClick = onShuffleClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("smart_mix_shuffle_${mix.id.name.lowercase()}")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shuffle_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.shuffle_action))
                }
            }
        }
    }
}

@Composable
private fun SmartMixPreviewSheet(
    mix: SmartMix,
    title: String,
    onPlayFromIndex: (Int) -> Unit,
    onShuffle: () -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(mix.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onShuffle) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shuffle_24dp),
                        contentDescription = stringResource(R.string.shuffle_action)
                    )
                }
                IconButton(onClick = onSave) {
                    Icon(
                        painter = painterResource(R.drawable.ic_playlist_add_24dp),
                        contentDescription = stringResource(R.string.smart_mix_save_as_playlist)
                    )
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        val sheetListState = rememberLazyListState()
        LazyColumn(
            state = sheetListState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.heightIn(max = 420.dp)
        ) {
            itemsIndexed(
                items = mix.songs,
                key = { _, song -> song.id },
                contentType = { _, _ -> "preview_song_row" }
            ) { index, song ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onPlayFromIndex(index) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    MediaImage(
                        model = song,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.displayArtistName(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = song.songDurationStr(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
