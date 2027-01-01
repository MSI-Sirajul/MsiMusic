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

package com.msi.music.ui.screen.tageditor.batch

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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
import com.msi.music.extensions.media.displayArtistName
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.EmptyView
import com.msi.music.ui.component.compose.rememberAdded
import com.msi.music.ui.component.compose.rememberAppBarMode
import com.msi.music.ui.screen.library.LibraryViewModel
import com.msi.music.ui.theme.MSiMotion
import org.koin.compose.viewmodel.koinActivityViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchTagEmbedScreen(
    onBackClick: () -> Unit,
    viewModel: BatchTagEmbedViewModel,
    libraryViewModel: LibraryViewModel = koinActivityViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()
    val miniPlayerMargin by libraryViewModel.getMiniPlayerMargin().observeAsState(LibraryMargin(0))

    val headerMode = rememberAppBarMode()

    CollapsibleAppBarScaffold(
        title = stringResource(R.string.batch_tag_embed_title),
        onBackClick = onBackClick,
        headerMode = headerMode,
        miniPlayerMargin = miniPlayerMargin.totalMargin
    ) { contentPadding ->
        val mergedPadding = contentPadding.rememberAdded(
            start = 16.dp,
            top = 8.dp,
            end = 16.dp,
            bottom = 16.dp
        )

        AnimatedContent(
            targetState = uiState,
            contentKey = { it::class },
            transitionSpec = { MSiMotion.fadeThrough() },
            label = "batch_tag_embed_ui_state",
            modifier = Modifier.fillMaxSize()
        ) { state ->
            when (state) {
                is BatchEmbedUiState.Scanning -> {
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
                                text = stringResource(R.string.batch_embed_scanning),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is BatchEmbedUiState.Empty -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(mergedPadding)
                    ) {
                        EmptyView(
                            icon = painterResource(R.drawable.ic_edit_audio_24dp),
                            title = stringResource(R.string.batch_embed_empty_tracks),
                            subtitle = viewModel.scope.displayTitle(context),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                else -> {
                    val tracks = state.extractTracks()
                    val isBusy = state is BatchEmbedUiState.Fetching ||
                        state is BatchEmbedUiState.WaitingPermission ||
                        state is BatchEmbedUiState.Writing

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            contentPadding = mergedPadding,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize()
                        ) {
                            item(key = "scope_summary", contentType = "header") {
                                ScopeHeaderCard(
                                    scopeTitle = viewModel.scope.displayTitle(context),
                                    state = state
                                )
                            }

                            item(key = "options_card", contentType = "options") {
                                BatchOptionsCard(
                                    options = options,
                                    enabled = !isBusy,
                                    onLyricsToggle = { viewModel.setEmbedSyncedLyrics(it) },
                                    onCoverToggle = { viewModel.setEmbedCoverArt(it) },
                                    onSkipExistingToggle = { viewModel.setSkipExisting(it) }
                                )
                            }

                            item(key = "action_progress_card", contentType = "actions") {
                                ActionOrProgressCard(
                                    state = state,
                                    options = options,
                                    onStart = { viewModel.startBatchEmbed() },
                                    onRescan = { viewModel.scanScope() }
                                )
                            }

                            items(
                                items = tracks,
                                key = { it.song.id },
                                contentType = { "batch_track_row" }
                            ) { item ->
                                BatchTrackRow(
                                    item = item,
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

private fun BatchEmbedUiState.extractTracks(): List<BatchTrackItem> = when (this) {
    is BatchEmbedUiState.Ready -> tracks
    is BatchEmbedUiState.Fetching -> tracks
    is BatchEmbedUiState.WaitingPermission -> tracks
    is BatchEmbedUiState.Writing -> tracks
    is BatchEmbedUiState.Completed -> tracks
    BatchEmbedUiState.Scanning,
    BatchEmbedUiState.Empty -> emptyList()
}

@Composable
private fun ScopeHeaderCard(
    scopeTitle: String,
    state: BatchEmbedUiState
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
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = scopeTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.batch_tag_embed_summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
            )
            if (state is BatchEmbedUiState.Ready) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    StatusChip(
                        text = stringResource(
                            R.string.batch_embed_ready_counts,
                            state.tracks.size,
                            state.eligibleCount
                        )
                    )
                    if (state.alreadyCompleteCount > 0) {
                        StatusChip(
                            text = stringResource(
                                R.string.batch_embed_already_complete_count,
                                state.alreadyCompleteCount
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchOptionsCard(
    options: BatchEmbedOptions,
    enabled: Boolean,
    onLyricsToggle: (Boolean) -> Unit,
    onCoverToggle: (Boolean) -> Unit,
    onSkipExistingToggle: (Boolean) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            OptionSwitchRow(
                iconRes = R.drawable.ic_lyrics_outline_24dp,
                title = stringResource(R.string.batch_embed_option_lyrics),
                subtitle = stringResource(R.string.batch_embed_option_lyrics_desc),
                checked = options.embedSyncedLyrics,
                enabled = enabled,
                onCheckedChange = onLyricsToggle,
                testTag = "batch_embed_lyrics_switch"
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            OptionSwitchRow(
                iconRes = R.drawable.ic_image_24dp,
                title = stringResource(R.string.batch_embed_option_cover),
                subtitle = stringResource(R.string.batch_embed_option_cover_desc),
                checked = options.embedCoverArt,
                enabled = enabled,
                onCheckedChange = onCoverToggle,
                testTag = "batch_embed_cover_switch"
            )
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
            OptionSwitchRow(
                iconRes = R.drawable.ic_check_24dp,
                title = stringResource(R.string.batch_embed_option_skip_existing),
                subtitle = stringResource(R.string.batch_embed_option_skip_existing_desc),
                checked = options.skipExisting,
                enabled = enabled,
                onCheckedChange = onSkipExistingToggle,
                testTag = "batch_embed_skip_existing_switch"
            )
        }
    }
}

@Composable
private fun OptionSwitchRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
private fun ActionOrProgressCard(
    state: BatchEmbedUiState,
    options: BatchEmbedOptions,
    onStart: () -> Unit,
    onRescan: () -> Unit
) {
    when (state) {
        is BatchEmbedUiState.Ready -> {
            val canStart = state.eligibleCount > 0 &&
                (options.embedSyncedLyrics || options.embedCoverArt)
            Button(
                onClick = onStart,
                enabled = canStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("batch_embed_start_button")
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download_24dp),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize)
                )
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(text = stringResource(R.string.batch_embed_start))
            }
        }

        is BatchEmbedUiState.Fetching -> {
            val progress = if (state.total > 0) {
                state.completed.toFloat() / state.total.toFloat()
            } else {
                0f
            }
            ProgressCard(
                label = stringResource(
                    R.string.batch_embed_fetching,
                    state.completed,
                    state.total
                ),
                progress = progress
            )
        }

        is BatchEmbedUiState.WaitingPermission -> {
            ProgressCard(
                label = stringResource(R.string.batch_embed_permission_pending),
                progress = null
            )
        }

        is BatchEmbedUiState.Writing -> {
            val progress = if (state.total > 0) {
                state.completed.toFloat() / state.total.toFloat()
            } else {
                0f
            }
            ProgressCard(
                label = stringResource(
                    R.string.batch_embed_writing,
                    state.completed,
                    state.total
                ),
                progress = progress
            )
        }

        is BatchEmbedUiState.Completed -> {
            val message = when {
                state.permissionCancelled -> stringResource(R.string.batch_embed_permission_denied)
                state.summary.lyricsEmbeddedCount == 0 &&
                    state.summary.coversEmbeddedCount == 0 &&
                    state.summary.failedCount == 0 -> stringResource(R.string.batch_embed_nothing_to_write)
                else -> stringResource(
                    R.string.batch_embed_done_summary,
                    state.summary.lyricsEmbeddedCount,
                    state.summary.coversEmbeddedCount,
                    state.summary.skippedCount,
                    state.summary.failedCount
                )
            }
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (state.permissionCancelled || state.summary.failedCount > 0) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilledTonalButton(
                        onClick = onRescan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("batch_embed_rescan_button")
                    ) {
                        Text(text = stringResource(R.string.batch_embed_start))
                    }
                }
            }
        }

        BatchEmbedUiState.Scanning,
        BatchEmbedUiState.Empty -> Unit
    }
}

@Composable
private fun ProgressCard(
    label: String,
    progress: Float?
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium
            )
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun BatchTrackRow(
    item: BatchTrackItem,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.song.displayArtistName(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lyrics_outline_24dp),
                    contentDescription = if (item.hasEmbeddedLyrics) {
                        stringResource(R.string.batch_embed_option_lyrics)
                    } else {
                        stringResource(R.string.batch_embed_status_missing_lyrics)
                    },
                    tint = if (item.hasEmbeddedLyrics) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(18.dp)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_image_24dp),
                    contentDescription = if (item.hasEmbeddedCover) {
                        stringResource(R.string.batch_embed_option_cover)
                    } else {
                        stringResource(R.string.batch_embed_status_missing_art)
                    },
                    tint = if (item.hasEmbeddedCover) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(18.dp)
                )

                val badgeLabel = when (item.status) {
                    TrackOutcomeStatus.Updated -> stringResource(R.string.batch_embed_result_updated)
                    TrackOutcomeStatus.SkippedExisting,
                    TrackOutcomeStatus.SkippedNoMatch -> stringResource(R.string.batch_embed_result_skipped)
                    TrackOutcomeStatus.Failed -> stringResource(R.string.batch_embed_result_failed)
                    TrackOutcomeStatus.Pending -> when {
                        item.hasEmbeddedLyrics && item.hasEmbeddedCover ->
                            stringResource(R.string.batch_embed_status_has_all)
                        !item.hasEmbeddedLyrics && !item.hasEmbeddedCover ->
                            stringResource(R.string.batch_embed_status_missing_both)
                        !item.hasEmbeddedLyrics ->
                            stringResource(R.string.batch_embed_status_missing_lyrics)
                        else ->
                            stringResource(R.string.batch_embed_status_missing_art)
                    }
                }
                val badgeContainer = when (item.status) {
                    TrackOutcomeStatus.Updated -> MaterialTheme.colorScheme.primaryContainer
                    TrackOutcomeStatus.Failed -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                }
                val badgeContent = when (item.status) {
                    TrackOutcomeStatus.Updated -> MaterialTheme.colorScheme.onPrimaryContainer
                    TrackOutcomeStatus.Failed -> MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeContainer,
                    contentColor = badgeContent
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
