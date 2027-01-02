/*
 * Copyright (c) 2027 MSi Martínez Alvarado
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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.msi.music.R
import com.msi.music.extensions.openUrl
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.rememberAdded
import com.msi.music.ui.component.compose.rememberAppBarMode
import com.msi.music.ui.theme.MSiMotion
import com.msi.music.ui.theme.pressScale
import com.msi.music.util.Constants.SUPPORT_DEVELOPER_LINK
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
private data class MobileBankingOption(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val numberRes: Int,
    val badgeText: String,
    val accentContainer: Color,
    val accentContent: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportDeveloperScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val headerMode = rememberAppBarMode()

    val bankingOptions = remember {
        listOf(
            MobileBankingOption(
                id = "bkash",
                nameRes = R.string.support_bkash_name,
                numberRes = R.string.support_bkash_number,
                badgeText = "bK",
                accentContainer = Color(0xFFE2136E).copy(alpha = 0.16f),
                accentContent = Color(0xFFE2136E)
            ),
            MobileBankingOption(
                id = "nagad",
                nameRes = R.string.support_nagad_name,
                numberRes = R.string.support_nagad_number,
                badgeText = "Ng",
                accentContainer = Color(0xFFF37021).copy(alpha = 0.16f),
                accentContent = Color(0xFFF37021)
            ),
            MobileBankingOption(
                id = "rocket",
                nameRes = R.string.support_rocket_name,
                numberRes = R.string.support_rocket_number,
                badgeText = "Rk",
                accentContainer = Color(0xFF8C3494).copy(alpha = 0.18f),
                accentContent = Color(0xFFB368BA)
            )
        )
    }

    var copiedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(2000)
            copiedId = null
        }
    }

    val copyLabel = stringResource(R.string.support_developer_title)
    val copiedFormat = stringResource(R.string.support_number_copied)

    CollapsibleAppBarScaffold(
        title = copyLabel,
        headerMode = headerMode,
        onBackClick = onBackClick,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { contentPadding ->
        val mergedPadding = contentPadding.rememberAdded(
            start = 16.dp,
            top = 12.dp,
            end = 16.dp,
            bottom = 24.dp
        )

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = mergedPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "hero", contentType = "hero") {
                    SupportHeroCard()
                }

                item(key = "bd_section_title", contentType = "section_title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.support_bd_mobile_banking_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.support_personal_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = bankingOptions,
                    key = { _, option -> option.id },
                    contentType = { _, _ -> "banking_card" }
                ) { _, option ->
                    val name = stringResource(option.nameRes)
                    val number = stringResource(option.numberRes)
                    val isCopied = copiedId == option.id

                    MobileBankingCard(
                        option = option,
                        name = name,
                        number = number,
                        isCopied = isCopied,
                        onCopyClick = {
                            copyNumberToClipboard(context, name, number)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copiedId = option.id
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(copiedFormat.format(name))
                            }
                        }
                    )
                }

                item(key = "placeholder_note", contentType = "note") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.support_note_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }

                item(key = "more_options", contentType = "more_options") {
                    MoreSupportOptionsCard(
                        onClick = { context.openUrl(SUPPORT_DEVELOPER_LINK) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportHeroCard() {
    val gradientColors = listOf(
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
    )
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_volunteer_activism_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.support_developer_hero_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.support_developer_hero_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MobileBankingCard(
    option: MobileBankingOption,
    name: String,
    number: String,
    isCopied: Boolean,
    onCopyClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource, MSiMotion.PressScaleSubtle)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onCopyClick
            )
            .testTag("support_${option.id}_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = option.accentContainer,
                contentColor = option.accentContent,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = option.badgeText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = option.accentContainer,
                        contentColor = option.accentContent
                    ) {
                        Text(
                            text = stringResource(R.string.support_personal_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = number,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.8.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.support_send_money_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.width(8.dp))

            FilledTonalIconButton(
                onClick = onCopyClick,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (isCopied) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (isCopied) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                ),
                modifier = Modifier.testTag("support_${option.id}_copy_button")
            ) {
                AnimatedContent(
                    targetState = isCopied,
                    transitionSpec = { MSiMotion.fadeThrough() },
                    label = "copy_icon"
                ) { copied ->
                    Icon(
                        painter = painterResource(
                            if (copied) R.drawable.ic_check_24dp else R.drawable.ic_content_copy_24dp
                        ),
                        contentDescription = if (copied) {
                            stringResource(R.string.support_copied_label)
                        } else {
                            stringResource(R.string.support_copy_number)
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreSupportOptionsCard(
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.support_more_options),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.support_more_options_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onClick,
                interactionSource = interactionSource,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(interactionSource, MSiMotion.PressScaleButton)
                    .testTag("support_more_options_button")
            ) {
                Text(stringResource(R.string.support_more_options))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Icon(
                    painter = painterResource(R.drawable.ic_open_in_new_24dp),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun copyNumberToClipboard(
    context: Context,
    label: String,
    value: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
