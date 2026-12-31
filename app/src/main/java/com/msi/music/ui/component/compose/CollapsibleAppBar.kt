package com.msi.music.ui.component.compose

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import com.msi.music.R
import com.msi.music.extensions.observeKeyAsState
import com.msi.music.util.APPBAR_MODE
import com.msi.music.util.AppBarMode
import com.msi.music.ui.component.views.TopAppBarLayout.AppBarMode as AppHeaderMode

val LocalHeaderMode = compositionLocalOf { AppHeaderMode.COLLAPSING }

@Composable
fun rememberAppBarMode(): AppHeaderMode {
    val context = LocalContext.current
    val preferences = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }
    val headerMode by preferences.observeKeyAsState(APPBAR_MODE, AppHeaderMode.SIMPLE) { key ->
        if (preferences.getString(key, AppBarMode.COMPACT) == AppBarMode.EXPANDED) {
            AppHeaderMode.COLLAPSING
        } else {
            AppHeaderMode.SIMPLE
        }
    }
    return headerMode
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberTopAppBarScrollBehavior(
    headerMode: AppHeaderMode = LocalHeaderMode.current
): TopAppBarScrollBehavior {
    return if (headerMode == AppHeaderMode.COLLAPSING) {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    } else {
        TopAppBarDefaults.enterAlwaysScrollBehavior()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsibleAppBarScaffold(
    title: String?,
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    showNavigationButton: Boolean = true,
    navigationButton: @Composable () -> Unit = {
        IconButton(onClick = onBackClick) {
            Icon(
                painter = painterResource(R.drawable.ic_back_24dp),
                contentDescription = stringResource(R.string.back_action)
            )
        }
    },
    headerMode: AppHeaderMode = LocalHeaderMode.current,
    miniPlayerMargin: Int = 0,
    multiSelectState: MultiSelectState<*>? = null,
    scrollBehavior: TopAppBarScrollBehavior? = rememberTopAppBarScrollBehavior(headerMode),
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (scrollBehavior != null) {
                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                } else Modifier
            ),
        topBar = {
            if (multiSelectState?.hasSelectedItems == true) {
                MSiMusicTopAppBar(
                    title = { TopAppBarTitle(multiSelectState.selectionTitle) },
                    actions = actions,
                    navigationButton = {
                        if (showNavigationButton) {
                            navigationButton()
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    headerMode = headerMode
                )
            } else {
                MSiMusicTopAppBar(
                    title = { TopAppBarTitle(title.orEmpty()) },
                    actions = actions,
                    navigationButton = {
                        if (showNavigationButton) {
                            navigationButton()
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    headerMode = headerMode
                )
            }
        },
        snackbarHost = snackbarHost,
        contentWindowInsets = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            .add(WindowInsets(bottom = miniPlayerMargin))
    ) { contentPadding ->
        content(contentPadding)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MSiMusicTopAppBar(
    title: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    navigationButton: @Composable () -> Unit = {},
    headerMode: AppHeaderMode = LocalHeaderMode.current,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    scrollBehavior: TopAppBarScrollBehavior? = rememberTopAppBarScrollBehavior(headerMode),
    contentPadding: PaddingValues = TopAppBarDefaults.ContentPadding
) {
    when (headerMode) {
        AppHeaderMode.SIMPLE -> {
            TopAppBar(
                title = title,
                navigationIcon = navigationButton,
                actions = actions,
                colors = colors,
                scrollBehavior = scrollBehavior,
                contentPadding = contentPadding,
                modifier = modifier
            )
        }
        AppHeaderMode.COLLAPSING -> {
            LargeFlexibleTopAppBar(
                title = title,
                navigationIcon = navigationButton,
                actions = actions,
                colors = colors,
                scrollBehavior = scrollBehavior,
                modifier = modifier
            )
        }
    }
}

@Composable
fun TopAppBarTitle(
    text: String?,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.orEmpty(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun TopAppBarFilledIconButton(
    onClick: () -> Unit,
    icon: Painter,
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.back_action)
) {
    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = modifier
    ) {
        Icon(
            painter = icon,
            contentDescription = contentDescription
        )
    }
}

/**
 * Wraps a [PaddingValues] (such as Material 3 `Scaffold`'s mutable-state-backed `contentPadding`)
 * so that extra padding is added dynamically on each layout read instead of freezing initial values.
 */
@Composable
fun PaddingValues.rememberAdded(
    start: Dp = 0.dp,
    top: Dp = 0.dp,
    end: Dp = 0.dp,
    bottom: Dp = 0.dp,
    includeHorizontal: Boolean = true,
    includeTop: Boolean = true,
    includeBottom: Boolean = true
): PaddingValues = remember(
    this,
    start,
    top,
    end,
    bottom,
    includeHorizontal,
    includeTop,
    includeBottom
) {
    object : PaddingValues {
        override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp =
            (if (includeHorizontal) this@rememberAdded.calculateLeftPadding(layoutDirection) else 0.dp) +
                if (layoutDirection == LayoutDirection.Ltr) start else end

        override fun calculateTopPadding(): Dp =
            (if (includeTop) this@rememberAdded.calculateTopPadding() else 0.dp) + top

        override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp =
            (if (includeHorizontal) this@rememberAdded.calculateRightPadding(layoutDirection) else 0.dp) +
                if (layoutDirection == LayoutDirection.Ltr) end else start

        override fun calculateBottomPadding(): Dp =
            (if (includeBottom) this@rememberAdded.calculateBottomPadding() else 0.dp) + bottom
    }
}