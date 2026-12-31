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

package com.msi.music.ui.screen.insights

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
import com.msi.music.extensions.media.asReadableDuration
import com.msi.music.extensions.media.displayArtistName
import com.msi.music.ui.component.compose.ButtonGroup
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.EmptyView
import com.msi.music.ui.component.compose.MediaImage
import com.msi.music.ui.component.compose.SmallHeader
import com.msi.music.ui.component.compose.rememberAdded
import com.msi.music.ui.component.compose.rememberAppBarMode
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.theme.MSiMotion
import com.msi.music.ui.theme.pressScale
import org.koin.compose.viewmodel.koinActivityViewModel
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListeningInsightsScreen(
    onBackClick: () -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onArtistClick: (ArtistInsight) -> Unit,
    onAlbumClick: (AlbumInsight) -> Unit,
    insightsViewModel: ListeningInsightsViewModel = koinViewModel(),
    libraryViewModel: LibraryViewModel = koinActivityViewModel()
) {
    val uiState by insightsViewModel.uiState.collectAsStateWithLifecycle()
    val selectedTimeframe by insightsViewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val isRefreshing by insightsViewModel.isRefreshing.collectAsStateWithLifecycle()
    val miniPlayerMargin by libraryViewModel.getMiniPlayerMargin().observeAsState(LibraryMargin(0))

    val headerMode = rememberAppBarMode()

    CollapsibleAppBarScaffold(
        title = stringResource(R.string.listening_insights_title),
        onBackClick = onBackClick,
        headerMode = headerMode,
        miniPlayerMargin = miniPlayerMargin.totalMargin
    ) { contentPadding ->
        val topOnlyPadding = contentPadding.rememberAdded(
            includeHorizontal = false,
            includeBottom = false
        )
        val headerPadding = contentPadding.rememberAdded(
            start = 16.dp,
            top = 8.dp,
            end = 16.dp,
            bottom = 8.dp,
            includeTop = false,
            includeBottom = false
        )
        val listContentPadding = contentPadding.rememberAdded(
            start = 16.dp,
            top = 8.dp,
            end = 16.dp,
            bottom = 16.dp,
            includeTop = false
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(topOnlyPadding)
        ) {
            TimeframeSelector(
                selectedTimeframe = selectedTimeframe,
                onSelect = { insightsViewModel.selectTimeframe(it) },
                modifier = Modifier.padding(headerPadding)
            )

            val pullToRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { insightsViewModel.refresh(force = true) },
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullToRefreshState,
                        isRefreshing = isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
            ) {
                AnimatedContent(
                    targetState = uiState,
                    contentKey = { it::class },
                    transitionSpec = { MSiMotion.fadeThrough() },
                    label = "insights_ui_state",
                    modifier = Modifier.fillMaxSize()
                ) { state ->
                    when (state) {
                        is ListeningInsightsUiState.Loading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(listContentPadding)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                            }
                        }

                        is ListeningInsightsUiState.Empty -> {
                            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val minHeight = maxHeight
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .heightIn(min = minHeight)
                                        .padding(listContentPadding)
                                ) {
                                    EmptyView(
                                        icon = painterResource(R.drawable.ic_trending_up_24dp),
                                        title = stringResource(R.string.insights_empty_title),
                                        subtitle = stringResource(R.string.insights_empty_subtitle),
                                        button = {
                                            if (state.allLibrarySongs.isNotEmpty()) {
                                                Button(
                                                    onClick = { onShuffleSongs(state.allLibrarySongs) },
                                                    modifier = Modifier.testTag("insights_shuffle_library_button")
                                                ) {
                                                    Icon(
                                                        painter = painterResource(R.drawable.ic_shuffle_24dp),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(ButtonDefaults.IconSize)
                                                    )
                                                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                                    Text(stringResource(R.string.insights_shuffle_library))
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        is ListeningInsightsUiState.Success -> {
                            ListeningInsightsContent(
                                state = state,
                                contentPadding = listContentPadding,
                                onPlaySongs = onPlaySongs,
                                onShuffleSongs = onShuffleSongs,
                                onArtistClick = onArtistClick,
                                onAlbumClick = onAlbumClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeframeSelector(
    selectedTimeframe: InsightsTimeframe,
    onSelect: (InsightsTimeframe) -> Unit,
    modifier: Modifier = Modifier
) {
    ButtonGroup(
        onSelected = onSelect,
        buttonItems = InsightsTimeframe.entries,
        buttonStateResolver = { it == selectedTimeframe },
        buttonTextResolver = { stringResource(it.labelRes) },
        modifier = modifier
            .fillMaxWidth()
            .testTag("insights_timeframe_group")
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListeningInsightsContent(
    state: ListeningInsightsUiState.Success,
    contentPadding: PaddingValues,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onShuffleSongs: (List<Song>) -> Unit,
    onArtistClick: (ArtistInsight) -> Unit,
    onAlbumClick: (AlbumInsight) -> Unit
) {
    val topTrackSongs = remember(state.topTracks) { state.topTracks.map { it.song } }
    val listState = rememberLazyListState()
    val albumsListState = rememberLazyListState()

    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {

        item(key = "hero_summary", contentType = "hero") {
            InsightsHeroCard(state = state)
        }

        item(key = "quick_actions", contentType = "actions") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        if (topTrackSongs.isNotEmpty()) {
                            onPlaySongs(topTrackSongs, 0)
                        }
                    },
                    enabled = topTrackSongs.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("insights_play_top_mix_button")
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_play_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize)
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(
                        text = stringResource(R.string.insights_play_top_mix),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.unplayedSongs.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onShuffleSongs(state.unplayedSongs) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("insights_shuffle_unplayed_button")
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_shuffle_24dp),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(
                            text = stringResource(R.string.insights_shuffle_unplayed),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (state.topArtists.isNotEmpty()) {
            item(key = "top_artists_header", contentType = "header") {
                SmallHeader(title = stringResource(R.string.insights_top_artists))
            }

            itemsIndexed(
                items = state.topArtists,
                key = { _, artist -> "artist_${artist.rawName}" },
                contentType = { _, _ -> "artist_row" }
            ) { index, artist ->
                ArtistInsightCard(
                    rank = index + 1,
                    artistInsight = artist,
                    onClick = { onArtistClick(artist) },
                    modifier = Modifier
                        .animateItem(placementSpec = MSiMotion.itemPlacementSpec())
                        .testTag("insights_artist_row_$index")
                )
            }
        }

        if (state.topAlbums.isNotEmpty()) {
            item(key = "top_albums_header", contentType = "header") {
                SmallHeader(title = stringResource(R.string.insights_top_albums))
            }

            item(key = "top_albums_row", contentType = "albums_carousel") {
                LazyRow(
                    state = albumsListState,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = state.topAlbums,
                        key = { it.albumId },
                        contentType = { "album_card" }
                    ) { album ->
                        AlbumInsightCard(
                            albumInsight = album,
                            onClick = { onAlbumClick(album) },
                            modifier = Modifier
                                .animateItem(placementSpec = MSiMotion.itemPlacementSpec())
                                .testTag("insights_album_card_${album.albumId}")
                        )
                    }
                }
            }
        }

        if (state.topTracks.isNotEmpty()) {
            item(key = "top_tracks_header", contentType = "header") {
                SmallHeader(title = stringResource(R.string.insights_top_tracks))
            }

            itemsIndexed(
                items = state.topTracks,
                key = { _, item -> "track_${item.song.id}" },
                contentType = { _, _ -> "track_row" }
            ) { index, track ->
                TrackInsightCard(
                    rank = index + 1,
                    trackInsight = track,
                    onClick = { onPlaySongs(topTrackSongs, index) },
                    modifier = Modifier
                        .animateItem(placementSpec = MSiMotion.itemPlacementSpec())
                        .testTag("insights_track_row_${track.song.id}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsightsHeroCard(state: ListeningInsightsUiState.Success) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val formattedListeningTime = remember(state.estimatedListeningTimeMs) {
                        state.estimatedListeningTimeMs.asReadableDuration(readableFormat = true)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.insights_total_listening_time),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Text(
                            text = formattedListeningTime,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_trending_up_24dp),
                                contentDescription = null
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
                    ) {
                        Text(
                            text = stringResource(R.string.insights_plays_count, state.totalPlays),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
                    ) {
                        Text(
                            text = stringResource(R.string.insights_unique_artists, state.uniqueArtistsPlayed),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    state.topGenre?.let { genre ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = stringResource(R.string.insights_top_genre, genre),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.insights_library_explored),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    val coveragePercent = remember(state.libraryCoverageFraction) {
                        "${(state.libraryCoverageFraction * 100).roundToInt()}%"
                    }
                    Text(
                        text = coveragePercent,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                val animatedCoverage by animateFloatAsState(
                    targetValue = state.libraryCoverageFraction,
                    animationSpec = MSiMotion.effectsDefault(),
                    label = "library_coverage_progress"
                )
                LinearProgressIndicator(
                    progress = { animatedCoverage },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                )
                Text(
                    text = stringResource(
                        R.string.insights_tracks_fraction,
                        state.uniqueTracksPlayed,
                        state.totalLibraryTracks
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ArtistInsightCard(
    rank: Int,
    artistInsight: ArtistInsight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val formattedDuration = remember(artistInsight.totalDurationMs) {
        artistInsight.totalDurationMs.asReadableDuration(readableFormat = true)
    }
    val animatedShare by animateFloatAsState(
        targetValue = artistInsight.shareFraction,
        animationSpec = MSiMotion.effectsDefault(),
        label = "artist_share_progress"
    )
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            RankBadge(rank = rank)

            MediaImage(
                model = artistInsight.artist ?: artistInsight.representativeSong,
                placeholderIcon = R.drawable.ic_artist_24dp,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = artistInsight.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.insights_plays_count, artistInsight.playCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                LinearProgressIndicator(
                    progress = { animatedShare },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                )

                Text(
                    text = formattedDuration,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AlbumInsightCard(
    albumInsight: AlbumInsight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
            .width(152.dp)
            .pressScale(interactionSource)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                MediaImage(
                    model = albumInsight.album ?: albumInsight.representativeSong,
                    placeholderIcon = R.drawable.ic_album_24dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.insights_plays_count, albumInsight.playCount),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = albumInsight.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = albumInsight.artistName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrackInsightCard(
    rank: Int,
    trackInsight: TrackInsight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val animatedShare by animateFloatAsState(
        targetValue = trackInsight.shareFraction,
        animationSpec = MSiMotion.effectsDefault(),
        label = "track_share_progress"
    )
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            RankBadge(rank = rank)

            MediaImage(
                model = trackInsight.song,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = trackInsight.song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = trackInsight.song.displayArtistName(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LinearProgressIndicator(
                    progress = { animatedShare },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.insights_plays_count, trackInsight.playCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (trackInsight.skipCount > 0) {
                    Text(
                        text = stringResource(R.string.insights_skips_count, trackInsight.skipCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RankBadge(rank: Int) {
    val containerColor = if (rank <= 3) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = if (rank <= 3) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(containerColor)
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = contentColor
        )
    }
}
