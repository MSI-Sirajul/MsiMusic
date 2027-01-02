package com.msi.music.ui.screen.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.msi.music.R
import com.msi.music.ui.component.compose.CollapsibleAppBarScaffold
import com.msi.music.ui.component.compose.rememberAdded
import com.msi.music.ui.component.compose.rememberAppBarMode
import com.msi.music.ui.theme.MSiMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Immutable
private data class SupportPaymentOption(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val badgeRes: Int,
    @StringRes val displayValueRes: Int,
    @StringRes val copyValueRes: Int = displayValueRes,
    @StringRes val hintRes: Int,
    val usesHolderArg: Boolean = false,
    val iconCode: String
)

@Immutable
private data class SupportRegionGroup(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    @StringRes val flagRes: Int,
    val options: List<SupportPaymentOption>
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

    val regionGroups = remember {
        listOf(
            SupportRegionGroup(
                id = "bd",
                titleRes = R.string.support_bd_section_title,
                subtitleRes = R.string.support_bd_section_subtitle,
                flagRes = R.string.support_bd_flag,
                options = listOf(
                    SupportPaymentOption(
                        id = "bkash",
                        nameRes = R.string.support_bkash_name,
                        badgeRes = R.string.support_personal_badge,
                        displayValueRes = R.string.support_bkash_number,
                        hintRes = R.string.support_send_money_hint,
                        iconCode = "bK"
                    ),
                    SupportPaymentOption(
                        id = "nagad",
                        nameRes = R.string.support_nagad_name,
                        badgeRes = R.string.support_personal_badge,
                        displayValueRes = R.string.support_nagad_number,
                        hintRes = R.string.support_send_money_hint,
                        iconCode = "Ng"
                    ),
                    SupportPaymentOption(
                        id = "rocket",
                        nameRes = R.string.support_rocket_name,
                        badgeRes = R.string.support_personal_badge,
                        displayValueRes = R.string.support_rocket_number,
                        hintRes = R.string.support_send_money_hint,
                        iconCode = "Rk"
                    ),
                    SupportPaymentOption(
                        id = "dual_card",
                        nameRes = R.string.support_dual_card_name,
                        badgeRes = R.string.support_dual_card_badge,
                        displayValueRes = R.string.support_dual_card_number,
                        hintRes = R.string.support_holder_hint,
                        usesHolderArg = true,
                        iconCode = "DC"
                    )
                )
            ),
            SupportRegionGroup(
                id = "ksa",
                titleRes = R.string.support_ksa_section_title,
                subtitleRes = R.string.support_ksa_section_subtitle,
                flagRes = R.string.support_ksa_flag,
                options = listOf(
                    SupportPaymentOption(
                        id = "alrajhi_iban",
                        nameRes = R.string.support_alrajhi_iban_name,
                        badgeRes = R.string.support_alrajhi_iban_badge,
                        displayValueRes = R.string.support_alrajhi_iban_display,
                        copyValueRes = R.string.support_alrajhi_iban_copy,
                        hintRes = R.string.support_holder_hint,
                        usesHolderArg = true,
                        iconCode = "IB"
                    ),
                    SupportPaymentOption(
                        id = "alrajhi_account",
                        nameRes = R.string.support_alrajhi_account_name,
                        badgeRes = R.string.support_alrajhi_account_badge,
                        displayValueRes = R.string.support_alrajhi_account,
                        hintRes = R.string.support_holder_hint,
                        usesHolderArg = true,
                        iconCode = "AR"
                    )
                )
            ),
            SupportRegionGroup(
                id = "global",
                titleRes = R.string.support_global_section_title,
                subtitleRes = R.string.support_global_section_subtitle,
                flagRes = R.string.support_global_flag,
                options = listOf(
                    SupportPaymentOption(
                        id = "binance_uid",
                        nameRes = R.string.support_binance_name,
                        badgeRes = R.string.support_binance_badge,
                        displayValueRes = R.string.support_binance_uid,
                        hintRes = R.string.support_binance_hint,
                        iconCode = "BN"
                    ),
                    SupportPaymentOption(
                        id = "bybit_uid",
                        nameRes = R.string.support_bybit_name,
                        badgeRes = R.string.support_bybit_badge,
                        displayValueRes = R.string.support_bybit_uid,
                        hintRes = R.string.support_bybit_hint,
                        iconCode = "BY"
                    ),
                    SupportPaymentOption(
                        id = "bep20",
                        nameRes = R.string.support_bep20_name,
                        badgeRes = R.string.support_bep20_badge,
                        displayValueRes = R.string.support_bep20_address,
                        hintRes = R.string.support_bep20_hint,
                        iconCode = "BSC"
                    ),
                    SupportPaymentOption(
                        id = "trc20",
                        nameRes = R.string.support_trc20_name,
                        badgeRes = R.string.support_trc20_badge,
                        displayValueRes = R.string.support_trc20_address,
                        hintRes = R.string.support_trc20_hint,
                        iconCode = "TRC"
                    ),
                    SupportPaymentOption(
                        id = "erc20",
                        nameRes = R.string.support_erc20_name,
                        badgeRes = R.string.support_erc20_badge,
                        displayValueRes = R.string.support_erc20_address,
                        hintRes = R.string.support_erc20_hint,
                        iconCode = "ERC"
                    ),
                    SupportPaymentOption(
                        id = "btc",
                        nameRes = R.string.support_btc_name,
                        badgeRes = R.string.support_btc_badge,
                        displayValueRes = R.string.support_btc_address,
                        hintRes = R.string.support_btc_hint,
                        iconCode = "BTC"
                    ),
                    SupportPaymentOption(
                        id = "bnb",
                        nameRes = R.string.support_bnb_name,
                        badgeRes = R.string.support_bnb_badge,
                        displayValueRes = R.string.support_bnb_address,
                        hintRes = R.string.support_bnb_hint,
                        iconCode = "BNB"
                    )
                )
            )
        )
    }

    var bdExpanded by rememberSaveable { mutableStateOf(false) }
    var ksaExpanded by rememberSaveable { mutableStateOf(false) }
    var globalExpanded by rememberSaveable { mutableStateOf(false) }

    var copiedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(2000)
            copiedId = null
        }
    }

    val title = stringResource(R.string.support_developer_title)
    val copiedFormat = stringResource(R.string.support_number_copied)
    val holderName = stringResource(R.string.support_holder_name)

    CollapsibleAppBarScaffold(
        title = title,
        headerMode = headerMode,
        onBackClick = onBackClick,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { contentPadding ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            val horizontalMargin = if (maxWidth >= 600.dp) 24.dp else 16.dp
            val mergedPadding = contentPadding.rememberAdded(
                start = horizontalMargin,
                top = 12.dp,
                end = horizontalMargin,
                bottom = 24.dp
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = mergedPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "hero", contentType = "hero") {
                    SupportHeroCard()
                }

                items(
                    items = regionGroups,
                    key = { it.id },
                    contentType = { "region_group" }
                ) { group ->
                    val expanded = when (group.id) {
                        "bd" -> bdExpanded
                        "ksa" -> ksaExpanded
                        else -> globalExpanded
                    }
                    SupportRegionExpandableCard(
                        group = group,
                        expanded = expanded,
                        holderName = holderName,
                        copiedId = copiedId,
                        onToggleExpand = {
                            when (group.id) {
                                "bd" -> bdExpanded = !bdExpanded
                                "ksa" -> ksaExpanded = !ksaExpanded
                                else -> globalExpanded = !globalExpanded
                            }
                        },
                        onCopyOption = { option, name, copyValue ->
                            copyDetailsToClipboard(context, name, copyValue)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            copiedId = option.id
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(copiedFormat.format(name))
                            }
                        }
                    )
                }

                item(key = "verification_note", contentType = "note") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.support_note_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportHeroCard() {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_volunteer_activism_24dp),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.support_developer_hero_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.support_developer_hero_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportRegionExpandableCard(
    group: SupportRegionGroup,
    expanded: Boolean,
    holderName: String,
    copiedId: String?,
    onToggleExpand: () -> Unit,
    onCopyOption: (SupportPaymentOption, String, String) -> Unit
) {
    val headerInteractionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "region_chevron_${group.id}"
    )
    val groupTitle = stringResource(group.titleRes)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clickable(
                        interactionSource = headerInteractionSource,
                        indication = ripple(),
                        onClick = onToggleExpand
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("support_group_${group.id}_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(group.flagRes),
                            fontSize = 24.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clearAndSetSemantics {}
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = groupTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.support_section_options_count,
                                    group.options.size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(group.subtitleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))

                Icon(
                    painter = painterResource(R.drawable.ic_keyboard_arrow_down_24dp),
                    contentDescription = if (expanded) {
                        stringResource(R.string.support_collapse_section, groupTitle)
                    } else {
                        stringResource(R.string.support_expand_section, groupTitle)
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    group.options.forEachIndexed { index, option ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }

                        val name = stringResource(option.nameRes)
                        val displayValue = stringResource(option.displayValueRes)
                        val copyValue = stringResource(option.copyValueRes)
                        val hintText = if (option.usesHolderArg) {
                            stringResource(option.hintRes, holderName)
                        } else {
                            stringResource(option.hintRes)
                        }

                        SupportPaymentRow(
                            option = option,
                            name = name,
                            badgeText = stringResource(option.badgeRes),
                            displayValue = displayValue,
                            hintText = hintText,
                            isCopied = copiedId == option.id,
                            onCopyClick = { onCopyOption(option, name, copyValue) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportPaymentRow(
    option: SupportPaymentOption,
    name: String,
    badgeText: String,
    displayValue: String,
    hintText: String,
    isCopied: Boolean,
    onCopyClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onCopyClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("support_${option.id}_card"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(44.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = option.iconCode,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = displayValue,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.3.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = hintText,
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
                label = "copy_icon_${option.id}"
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

private fun copyDetailsToClipboard(
    context: Context,
    label: String,
    value: String
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
