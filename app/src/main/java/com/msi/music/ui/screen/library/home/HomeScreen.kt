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

package com.msi.music.ui.screen.library.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.preference.PreferenceManager
import com.msi.music.R
import com.msi.music.core.model.LibraryMargin
import com.msi.music.data.model.Album
import com.msi.music.data.model.ContentType
import com.msi.music.data.model.Song
import com.msi.music.data.model.Suggestion
import com.msi.music.extensions.observeKeyAsState
import com.msi.music.ui.component.compose.MSiMusicTopAppBar
import com.msi.music.ui.component.compose.EmptyView
import com.msi.music.ui.component.compose.menu.MenuDefaults
import com.msi.music.ui.component.compose.menu.MenuItem
import com.msi.music.ui.component.compose.menu.TopAppBarMenu
import com.msi.music.ui.component.compose.rememberTopAppBarScrollBehavior
import com.msi.music.ui.component.views.TopAppBarLayout
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.util.APPBAR_MODE
import com.msi.music.util.AppBarMode
import org.koin.compose.viewmodel.koinActivityViewModel
import org.koin.compose.viewmodel.koinViewModel

sealed class HomeUiState {
    data object Loading : HomeUiState()
    data object Empty : HomeUiState()
    data class Success(val suggestions: List<Suggestion>) : HomeUiState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onActionClick: (ContentType) -> Unit,
    onShuffleClick: () -> Unit,
    onSongItemClick: (List<Song>, Int) -> Unit,
    onItemClick: (Any) -> Unit,
    onPlayAlbumClick: (Album) -> Unit,
    onOpenSuggestion: (Suggestion) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onInsightsClick: () -> Unit = {},
    onSmartPlaylistsClick: () -> Unit = {},
    onDuplicateDetectorClick: () -> Unit = {},
    scrollToTopTrigger: Boolean = false,
    onScrollToTopDone: () -> Unit = {},
    homeViewModel: HomeViewModel = koinViewModel(),
    libraryViewModel: LibraryViewModel = koinActivityViewModel()
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val miniPlayerMargin by libraryViewModel.getMiniPlayerMargin().observeAsState(LibraryMargin(0))

    val listState = rememberLazyListState()
    val bottomContentPadding by remember {
        derivedStateOf { with(density) { miniPlayerMargin.totalMargin.toDp() } + 16.dp }
    }

    val preferences = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val headerMode by preferences.observeKeyAsState(APPBAR_MODE, TopAppBarLayout.AppBarMode.SIMPLE) {
        if (preferences.getString(it, null) == AppBarMode.COMPACT) {
            TopAppBarLayout.AppBarMode.SIMPLE
        } else TopAppBarLayout.AppBarMode.COLLAPSING
    }

    val scrollingBehavior = rememberTopAppBarScrollBehavior(headerMode)

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger) {
            listState.animateScrollToItem(0)
            onScrollToTopDone()
        }
    }

    Scaffold(
        topBar = {
            MSiMusicTopAppBar(
                title = {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                style = SpanStyle(color = MaterialTheme.colorScheme.onSurface)
                            ) { append("MSi") }
                            append(" ")
                            withStyle(
                                style = SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            ) { append("Music") }
                        }
                    )
                },
                actions = {
                    TopAppBarMenu(
                        items = listOf(
                            MenuItem.Button.Action(
                                icon = painterResource(R.drawable.ic_trending_up_24dp),
                                text = stringResource(R.string.listening_insights_title),
                                onClick = onInsightsClick
                            ),
                            MenuItem.Button.Action(
                                icon = painterResource(R.drawable.ic_search_24dp),
                                text = stringResource(R.string.search_label),
                                onClick = onSearchClick
                            ),
                            MenuItem.Button.Action(
                                icon = painterResource(R.drawable.ic_settings_24dp),
                                text = stringResource(R.string.settings_title),
                                onClick = onSettingsClick
                            )
                        ),
                        colors = MenuDefaults.topAppBarMenuColors(
                            actionContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )
                },
                headerMode = headerMode,
                scrollBehavior = scrollingBehavior,
                contentPadding = PaddingValues(end = 8.dp)
            )
        },
        // workaround: legacy View-based UI insets are conflicting with Compose's
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets
            .only(WindowInsetsSides.Vertical + WindowInsetsSides.Right),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollingBehavior.nestedScrollConnection)
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when(val currentState = uiState) {
                is HomeUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is HomeUiState.Empty -> {
                    EmptyView(
                        icon = painterResource(R.drawable.ic_library_music_24dp),
                        title = stringResource(R.string.home_empty_title),
                        subtitle = stringResource(R.string.home_empty_subtitle),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                is HomeUiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomContentPadding)
                    ) {
                        item { HomeTopActions(onActionClick = onActionClick) }
                        item(key = "home_tools_hub") {
                            HomeDiscoverToolsRow(
                                onInsightsClick = onInsightsClick,
                                onSmartPlaylistsClick = onSmartPlaylistsClick,
                                onDuplicateDetectorClick = onDuplicateDetectorClick
                            )
                        }
                        items(currentState.suggestions) { suggestion ->
                            SuggestionSection(
                                suggestion = suggestion,
                                onSongItemClick = onSongItemClick,
                                onItemClick = onItemClick,
                                onPlayAlbumClick = onPlayAlbumClick,
                                onShuffleClick = onShuffleClick,
                                onOpenClick = { onOpenSuggestion(suggestion) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeDiscoverToolsRow(
    onInsightsClick: () -> Unit,
    onSmartPlaylistsClick: () -> Unit,
    onDuplicateDetectorClick: () -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "insights_hub") {
            HomeToolChipCard(
                iconRes = R.drawable.ic_trending_up_24dp,
                label = stringResource(R.string.listening_insights_title),
                onClick = onInsightsClick,
                modifier = Modifier.testTag("home_insights_chip")
            )
        }
        item(key = "smart_playlists_hub") {
            HomeToolChipCard(
                iconRes = R.drawable.ic_instant_mix_24dp,
                label = stringResource(R.string.smart_playlists_title),
                onClick = onSmartPlaylistsClick,
                modifier = Modifier.testTag("home_smart_playlists_chip")
            )
        }
        item(key = "duplicate_detector_hub") {
            HomeToolChipCard(
                iconRes = R.drawable.ic_content_copy_24dp,
                label = stringResource(R.string.duplicate_detector_title),
                onClick = onDuplicateDetectorClick,
                modifier = Modifier.testTag("home_duplicate_detector_chip")
            )
        }
    }
}

@Composable
private fun HomeToolChipCard(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}