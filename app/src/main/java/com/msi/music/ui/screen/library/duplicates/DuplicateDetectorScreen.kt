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

package com.msi.music.ui.screen.library.duplicates

import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.msi.music.R
import com.msi.music.core.model.LibraryMargin
import com.msi.music.data.model.Song
import com.msi.music.extensions.media.songDurationStr
import com.msi.music.ui.component.compose.ButtonGroup
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.EmptyView
import com.msi.music.ui.component.compose.rememberAppBarMode
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.theme.MSiMotion
import org.koin.compose.viewmodel.koinActivityViewModel
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DuplicateDetectorScreen(
    onBackClick: () -> Unit,
    onAuditionSong: (Song) -> Unit,
    onDeleteSongs: (List<Song>) -> Unit,
    duplicateViewModel: DuplicateDetectorViewModel = koinViewModel(),
    libraryViewModel: LibraryViewModel = koinActivityViewModel()
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val uiState by duplicateViewModel.uiState.collectAsStateWithLifecycle()
    val selectedFilter by duplicateViewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedSongIds by duplicateViewModel.selectedSongIds.collectAsStateWithLifecycle()
    val isRefreshing by duplicateViewModel.isRefreshing.collectAsStateWithLifecycle()
    val miniPlayerMargin by libraryViewModel.getMiniPlayerMargin().observeAsState(LibraryMargin(0))
    val listState = rememberLazyListState()

    val headerMode = rememberAppBarMode()

    CollapsibleAppBarScaffold(
        title = stringResource(R.string.duplicate_detector_title),
        onBackClick = onBackClick,
        headerMode = headerMode,
        miniPlayerMargin = miniPlayerMargin.totalMargin
    ) { contentPadding ->
        val mergedPadding = remember(contentPadding, layoutDirection) {
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp
            )
        }

        val pullToRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { duplicateViewModel.scanLibrary(force = true) },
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
                label = "duplicate_detector_ui_state",
                modifier = Modifier.fillMaxSize()
            ) { state ->
                when (state) {
                    is DuplicateDetectorUiState.Scanning -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(mergedPadding)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.align(Alignment.Center)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = stringResource(R.string.duplicate_scanning),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is DuplicateDetectorUiState.Empty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(mergedPadding)
                        ) {
                            EmptyView(
                                icon = painterResource(R.drawable.ic_content_copy_24dp),
                                title = stringResource(R.string.duplicate_empty_title),
                                subtitle = stringResource(R.string.duplicate_empty_subtitle),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }

                    is DuplicateDetectorUiState.Success -> {
                        val formattedSize = remember(context, state.totalRecoverableBytes) {
                            Formatter.formatShortFileSize(
                                context,
                                state.totalRecoverableBytes
                            )
                        }

                        LazyColumn(
                            state = listState,
                            contentPadding = mergedPadding,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item(key = "summary_header", contentType = "summary") {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.duplicate_groups_summary,
                                                    state.totalGroupsCount,
                                                    state.totalExtraCopies,
                                                    formattedSize
                                                ),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = stringResource(R.string.duplicate_detector_subtitle),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                            )
                                        }
                                    }

                                    ButtonGroup(
                                        onSelected = { duplicateViewModel.setFilter(it) },
                                        buttonItems = DuplicateFilter.entries,
                                        buttonStateResolver = { it == selectedFilter },
                                        buttonTextResolver = { stringResource(it.labelRes) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("duplicate_filter_group")
                                    )

                                    FilledTonalButton(
                                        onClick = { duplicateViewModel.smartSelectRedundant() },
                                        enabled = state.groups.isNotEmpty(),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("duplicate_smart_select_button")
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check_24dp),
                                            contentDescription = null,
                                            modifier = Modifier.size(ButtonDefaults.IconSize)
                                        )
                                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                        Text(
                                            text = stringResource(R.string.duplicate_smart_select),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = selectedSongIds.isNotEmpty(),
                                        enter = expandVertically(MSiMotion.spatialFast()) + fadeIn(MSiMotion.effectsFast()),
                                        exit = shrinkVertically(MSiMotion.spatialFast()) + fadeOut(MSiMotion.effectsFast())
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            TextButton(
                                                onClick = { duplicateViewModel.clearSelection() },
                                                modifier = Modifier.testTag("duplicate_clear_selection_button")
                                            ) {
                                                Text(stringResource(R.string.duplicate_clear_selection))
                                            }

                                            Button(
                                                onClick = {
                                                    val toDelete = duplicateViewModel.getSelectedSongs()
                                                    if (toDelete.isNotEmpty()) {
                                                        onDeleteSongs(toDelete)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.error,
                                                    contentColor = MaterialTheme.colorScheme.onError
                                                ),
                                                modifier = Modifier.testTag("duplicate_delete_selected_button")
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_delete_24dp),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(ButtonDefaults.IconSize)
                                                )
                                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                                Text(
                                                    text = stringResource(
                                                        R.string.duplicate_delete_selected,
                                                        selectedSongIds.size
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (state.groups.isEmpty()) {
                                item(key = "filtered_empty", contentType = "empty") {
                                    EmptyView(
                                        icon = painterResource(R.drawable.ic_content_copy_24dp),
                                        title = stringResource(R.string.duplicate_empty_title),
                                        subtitle = stringResource(R.string.duplicate_empty_subtitle),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 48.dp)
                                    )
                                }
                            } else {
                                items(
                                    items = state.groups,
                                    key = { it.id },
                                    contentType = { "duplicate_group" }
                                ) { group ->
                                    DuplicateGroupCard(
                                        group = group,
                                        selectedIds = selectedSongIds,
                                        onToggleSelection = { duplicateViewModel.toggleSelection(it) },
                                        onAuditionSong = onAuditionSong,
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
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    selectedIds: Set<Long>,
    onToggleSelection: (Long) -> Unit,
    onAuditionSong: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = group.displaySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val matchBadgeText = if (group.matchType == DuplicateMatchType.Exact) {
                    stringResource(R.string.duplicate_exact_badge)
                } else {
                    stringResource(R.string.duplicate_near_badge)
                }
                val matchBadgeColor = if (group.matchType == DuplicateMatchType.Exact) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                }
                val matchBadgeContentColor = if (group.matchType == DuplicateMatchType.Exact) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = matchBadgeColor,
                    contentColor = matchBadgeContentColor
                ) {
                    Text(
                        text = matchBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider()

            group.candidates.forEachIndexed { index, candidate ->
                val song = candidate.song
                key(song.id) {
                val isSelected = song.id in selectedIds
                val fileSizeText = remember(context, song.size) {
                    Formatter.formatShortFileSize(context, song.size.coerceAtLeast(0L))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .toggleable(
                            value = isSelected,
                            role = Role.Checkbox,
                            onValueChange = { onToggleSelection(song.id) }
                        )
                        .padding(vertical = 6.dp)
                ) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .testTag("duplicate_checkbox_${song.id}")
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    text = candidate.formatLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }

                            Text(
                                text = "$fileSizeText • ${song.songDurationStr()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (candidate.isBestQuality) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.duplicate_keep_best_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = song.data,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { onAuditionSong(song) },
                        modifier = Modifier.testTag("duplicate_audition_${song.id}")
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_play_24dp),
                            contentDescription = stringResource(R.string.duplicate_audition_track)
                        )
                    }
                }

                if (index < group.candidates.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                }
            }
        }
    }
}
