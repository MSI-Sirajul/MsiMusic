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

package com.msi.music.ui.screen.about

import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.preference.PreferenceManager
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.msi.music.BuildConfig
import com.msi.music.R
import com.msi.music.core.model.about.AboutItemData
import com.msi.music.core.model.about.loadTranslators
import com.msi.music.extensions.MIME_TYPE_PLAIN_TEXT
import com.msi.music.extensions.languageFlagEmoji
import com.msi.music.extensions.languageNameInEnglish
import com.msi.music.extensions.observeKeyAsState
import com.msi.music.extensions.openUrl
import com.msi.music.extensions.toChooser
import com.msi.music.extensions.tryStartActivity
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.ShapedText
import com.msi.music.ui.component.views.TopAppBarLayout
import com.msi.music.util.Constants.APP_GITHUB_URL
import com.msi.music.util.Constants.AUTHOR_GITHUB_URL
import com.msi.music.util.Constants.CHANGELOG_LINK
import com.msi.music.util.Constants.COMMUNITY_LINK
import com.msi.music.util.Constants.DONATION_LINK
import com.msi.music.util.Constants.DOWNLOAD_URL
import com.msi.music.util.Constants.FAQ_LINK
import com.msi.music.util.Constants.ISSUE_TRACKER_LINK
import com.msi.music.util.Constants.PRIVACY_POLICY_LINK
import com.msi.music.util.Constants.SUPPORT_EMAIL
import com.msi.music.util.Constants.TELEGRAM_LINK
import com.msi.music.util.Constants.TERMS_OF_SERVICE_LINK
import com.msi.music.util.Constants.TRANSLATIONS_LINK
import com.msi.music.util.APPBAR_MODE
import com.msi.music.util.AppBarMode
import com.msi.music.util.Constants.WEBSITE_LINK
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import dev.jeziellago.compose.markdowntext.MarkdownText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
private data class AboutSection(
    val key: String,
    val title: String,
    val items: List<AboutItemData>
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current

    val appVersion = remember(context) {
        try {
            val packageManager = context.packageManager
            val packageInfo = packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "Unknown"
        } catch (_: PackageManager.NameNotFoundException) {
            "Unknown"
        }
    }

    val preferences = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }
    val headerMode by preferences.observeKeyAsState(APPBAR_MODE, TopAppBarLayout.AppBarMode.SIMPLE) {
        if (preferences.getString(it, AppBarMode.COMPACT) == AppBarMode.COMPACT) {
            TopAppBarLayout.AppBarMode.SIMPLE
        } else {
            TopAppBarLayout.AppBarMode.COLLAPSING
        }
    }

    var showTranslatorsDialog by remember { mutableStateOf(false) }
    if (showTranslatorsDialog) {
        TranslatorsBottomSheet(
            onDismiss = { showTranslatorsDialog = false }
        )
    }

    var showLicensesDialog by remember { mutableStateOf(false) }
    if (showLicensesDialog) {
        LicensesBottomSheet(
            onDismiss = { showLicensesDialog = false }
        )
    }

    val onTranslatorsClick = remember { { showTranslatorsDialog = true } }
    val onLicensesClick = remember { { showLicensesDialog = true } }
    val onAuthorGitHubClick = remember(context) { { context.openUrl(AUTHOR_GITHUB_URL) } }
    val onAuthorEmailClick = remember(context) {
        {
            context.tryStartActivity(
                Intent(Intent.ACTION_SENDTO)
                    .setData("mailto:".toUri())
                    .putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
                    .putExtra(
                        Intent.EXTRA_SUBJECT,
                        "MSi Music - Support & questions"
                    )
            )
        }
    }
    val onAuthorDonateClick = remember(context) { { context.openUrl(DONATION_LINK) } }

    val sections = rememberAboutSections(
        onTranslatorsClick = onTranslatorsClick,
        onLicensesClick = onLicensesClick
    )

    val listState = rememberLazyListState()
    val authorSectionTitle = stringResource(R.string.author)

    CollapsibleAppBarScaffold(
        title = stringResource(R.string.about_title),
        headerMode = headerMode,
        onBackClick = onBackClick
    ) { contentPadding ->
        val mergedPadding = remember(contentPadding, layoutDirection) {
            PaddingValues(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                top = contentPadding.calculateTopPadding() + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = mergedPadding,
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            item(key = "header", contentType = "header") {
                MSiMusicHeader(version = appVersion)
            }

            item(key = "author_title", contentType = "section_title") {
                AboutSectionTitle(authorSectionTitle)
            }

            item(key = "author_card", contentType = "author_card") {
                AuthorSection(
                    onGitHubClick = onAuthorGitHubClick,
                    onEmailClick = onAuthorEmailClick,
                    onDonateClick = onAuthorDonateClick
                )
            }

            for (section in sections) {
                item(key = "title_${section.key}", contentType = "section_title") {
                    AboutSectionTitle(section.title)
                }
                itemsIndexed(
                    items = section.items,
                    key = { _, item -> item.key },
                    contentType = { _, _ -> "about_item" }
                ) { index, item ->
                    AboutListItem(
                        index = index,
                        itemCount = section.items.size,
                        data = item
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TranslatorsBottomSheet(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val translators by produceState<List<AboutItemData>?>(initialValue = null, key1 = context) {
        value = withContext(Dispatchers.IO) {
            loadTranslators(context).map { (tag, names) ->
                val flag = tag.languageFlagEmoji(context)
                val title = tag.languageNameInEnglish()
                AboutItemData(
                    key = "translator_$tag",
                    icon = { AboutItemIcon(flag) },
                    title = title,
                    markdown = names,
                    onClick = {}
                )
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        val loadedTranslators = translators
        if (loadedTranslators == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
            ) {
                itemsIndexed(
                    items = loadedTranslators,
                    key = { _, item -> item.key },
                    contentType = { _, _ -> "translator_item" }
                ) { index, item ->
                    AboutListItem(
                        index = index,
                        itemCount = loadedTranslators.size,
                        data = item,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .8f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LicensesBottomSheet(
    onDismiss: () -> Unit
) {
    val libraries by produceLibraries(R.raw.aboutlibraries)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .padding(16.dp)
        ) {
            if (libraries == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                LibrariesContainer(
                    libraries = libraries,
                    licenseDialogConfirmText = stringResource(R.string.close_action),
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                )
            }
        }
    }
}

@Composable
private fun MSiMusicHeader(version: String) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconSize = 88.dp
    val iconSizePx = remember(density) { with(density) { iconSize.roundToPx() } }
    val launcherRequest = remember(context, iconSizePx) {
        ImageRequest.Builder(context)
            .data(R.drawable.ic_launcher)
            .size(iconSizePx)
            .memoryCacheKey("about_launcher_icon_$iconSizePx")
            .crossfade(false)
            .build()
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 4.dp
        ) {
            AsyncImage(
                model = launcherRequest,
                contentDescription = null,
                modifier = Modifier
                    .size(iconSize)
                    .clip(CircleShape)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.app_title),
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1
        )
        Text(
            text = stringResource(R.string.app_description),
            fontStyle = FontStyle.Italic,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        ShapedText(
            text = stringResource(R.string.app_version_x, version),
            style = MaterialTheme.typography.bodySmall,
            shape = CircleShape
        )
        if (BuildConfig.IS_CI_BUILD) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_construction_24dp),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "CI Build",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.clip(RoundedCornerShape(16.dp))
        ) {
            AboutHeaderButton(
                icon = R.drawable.ic_history_24dp,
                label = stringResource(R.string.changelog),
                modifier = Modifier.weight(1f),
                onClick = { context.openUrl(CHANGELOG_LINK) }
            )

            AboutHeaderButton(
                icon = R.drawable.ic_github_circle_24dp,
                label = stringResource(R.string.github),
                modifier = Modifier.weight(1f),
                onClick = { context.openUrl(APP_GITHUB_URL) }
            )

            AboutHeaderButton(
                icon = R.drawable.ic_help_24dp,
                label = stringResource(R.string.faq),
                modifier = Modifier.weight(1f),
                onClick = { context.openUrl(FAQ_LINK) }
            )

            AboutHeaderButton(
                icon = R.drawable.ic_language_24dp,
                label = stringResource(R.string.website),
                modifier = Modifier.weight(1f),
                onClick = { context.openUrl(WEBSITE_LINK) }
            )
        }
    }
}

@Composable
private fun AuthorSection(
    onGitHubClick: () -> Unit = {},
    onEmailClick: () -> Unit = {},
    onDonateClick: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                AboutContributorImage(
                    username = "sirajul",
                    imageSize = 88.dp,
                    modifier = Modifier.size(88.dp)
                )

                Spacer(Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.sirajul),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = stringResource(R.string.sirajul_summary),
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .wrapContentSize()
            ) {
                Button(
                    onClick = onDonateClick,
                    modifier = Modifier.wrapContentSize()
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_volunteer_activism_24dp),
                        contentDescription = null
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.support_my_work))
                }

                IconButton(
                    onClick = onGitHubClick,
                    modifier = Modifier.wrapContentSize()
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_github_circle_24dp),
                        contentDescription = "GitHub profile"
                    )
                }

                IconButton(
                    onClick = onEmailClick,
                    modifier = Modifier.wrapContentSize()
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_email_24dp),
                        contentDescription = "Write an email"
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutSectionTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(top = 16.dp, bottom = 4.dp, start = 16.dp)
    )
}

@Composable
private fun AboutItemIcon(
    icon: Painter,
    modifier: Modifier = Modifier
) {
    AboutItemIconSurface(modifier) {
        Icon(
            painter = icon,
            contentDescription = null
        )
    }
}

@Composable
private fun AboutItemIcon(
    emoji: String,
    modifier: Modifier = Modifier
) {
    AboutItemIconSurface(modifier) {
        Text(
            text = emoji,
            fontSize = 24.sp,
            modifier = Modifier.clearAndSetSemantics {}
        )
    }
}

@Composable
private fun AboutItemIconSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier.size(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

@Composable
private fun AboutContributorImage(
    username: String,
    imageSize: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = remember(density, imageSize) { with(density) { imageSize.roundToPx() } }
    val request = remember(context, username, sizePx) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/images/${username}.png")
            .size(sizePx)
            .memoryCacheKey("contributor_${username}_$sizePx")
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(CircleShape)
    )
}

@Composable
private fun AboutHeaderButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Table of all contributors */
private enum class Contributor(
    @StringRes val title: Int,
    @StringRes val description: Int,
    val avatar: String,
    val githubUser: String
) {
    Dawid(R.string.contributor_dawid, R.string.contributor_dawid_description, "dawid", "hackzy01"),
    Lenard(R.string.contributor_lenard, R.string.contributor_lenard_description, "lenard", "lenardflx"),
    TTop(R.string.contributor_ttop, R.string.contributor_ttop_description, "ttop", "TheTerminatorOfProgramming"),
    Ray(R.string.contributor_ray, R.string.contributor_ray_description, "ray", "raycadle"),
    Alex(R.string.contributor_alex, R.string.contributor_alex_description, "alex", "Paxsenix0")
}

@Composable
private fun rememberAboutSections(
    onTranslatorsClick: () -> Unit,
    onLicensesClick: () -> Unit
): List<AboutSection> {
    val context = LocalContext.current
    val resources = context.resources

    return remember(context, resources, onTranslatorsClick, onLicensesClick) {
        val sendInvitationTitle = resources.getString(R.string.send_invitation_message)
        val invitationMessage = resources.getString(R.string.invitation_message_content, DOWNLOAD_URL)

        fun openGithubProfile(username: String) {
            context.openUrl("https://github.com/$username")
        }

        listOf(
            AboutSection(
                key = "contributors",
                title = resources.getString(R.string.contributors),
                items = Contributor.entries.map { contributor ->
                    AboutItemData(
                        key = "contributor_${contributor.name}",
                        icon = {
                            AboutContributorImage(
                                username = contributor.avatar,
                                imageSize = 48.dp,
                                modifier = Modifier.size(48.dp)
                            )
                        },
                        title = resources.getString(contributor.title),
                        summary = resources.getString(contributor.description),
                        onClick = { openGithubProfile(contributor.githubUser) }
                    )
                } + listOf(
                    AboutItemData(
                        key = "translators",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_translate_24dp)) },
                        title = resources.getString(R.string.translators_title),
                        summary = resources.getString(R.string.translators_summary),
                        onClick = onTranslatorsClick
                    ),
                    AboutItemData(
                        key = "more_contributors",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_groups_24dp)) },
                        title = resources.getString(R.string.more_contributors_title),
                        summary = resources.getString(R.string.more_contributors_summary),
                        onClick = { context.openUrl(COMMUNITY_LINK) }
                    )
                )
            ),
            AboutSection(
                key = "support_development",
                title = resources.getString(R.string.support_development),
                items = listOf(
                    AboutItemData(
                        key = "report_bugs",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_bug_report_24dp)) },
                        title = resources.getString(R.string.report_bugs),
                        summary = resources.getString(R.string.report_bugs_summary),
                        onClick = { context.openUrl(ISSUE_TRACKER_LINK) }
                    ),
                    AboutItemData(
                        key = "help_translations",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_language_24dp)) },
                        title = resources.getString(R.string.help_with_translations),
                        summary = resources.getString(R.string.help_with_translations_summary),
                        onClick = { context.openUrl(TRANSLATIONS_LINK) }
                    ),
                    AboutItemData(
                        key = "telegram",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_telegram_24dp)) },
                        title = resources.getString(R.string.telegram_community),
                        summary = resources.getString(R.string.telegram_community_summary),
                        onClick = { context.openUrl(TELEGRAM_LINK) }
                    ),
                    AboutItemData(
                        key = "share_app",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_share_24dp)) },
                        title = resources.getString(R.string.share_app),
                        summary = resources.getString(R.string.share_app_summary),
                        onClick = {
                            context.tryStartActivity(
                                Intent(Intent.ACTION_SEND)
                                    .putExtra(Intent.EXTRA_TEXT, invitationMessage)
                                    .setType(MIME_TYPE_PLAIN_TEXT)
                                    .toChooser(sendInvitationTitle)
                            )
                        }
                    )
                )
            ),
            AboutSection(
                key = "legal",
                title = resources.getString(R.string.legal),
                items = listOf(
                    AboutItemData(
                        key = "licenses",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_description_24dp)) },
                        title = resources.getString(R.string.licenses),
                        onClick = onLicensesClick
                    ),
                    AboutItemData(
                        key = "terms_of_service",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_description_24dp)) },
                        title = resources.getString(R.string.terms_of_service),
                        onClick = { context.openUrl(TERMS_OF_SERVICE_LINK) }
                    ),
                    AboutItemData(
                        key = "privacy_policy",
                        icon = { AboutItemIcon(painterResource(R.drawable.ic_description_24dp)) },
                        title = resources.getString(R.string.privacy_policy),
                        onClick = { context.openUrl(PRIVACY_POLICY_LINK) }
                    )
                )
            )
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AboutListItem(
    index: Int,
    itemCount: Int,
    data: AboutItemData,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer
) {
    SegmentedListItem(
        onClick = data.onClick,
        shapes = ListItemDefaults.segmentedShapes(index, itemCount),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = {
            data.icon()
        },
        colors = ListItemDefaults.segmentedColors(containerColor = containerColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(
                text = data.title,
                style = MaterialTheme.typography.titleMedium,
                overflow = TextOverflow.Ellipsis
            )
            if (!data.markdown.isNullOrBlank()) {
                MarkdownText(
                    markdown = data.markdown,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = LocalContentColor.current.copy(alpha = 0.8f),
                    )
                )
            } else if (!data.summary.isNullOrBlank()) {
                Text(
                    text = data.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalContentColor.current.copy(alpha = 0.8f),
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
