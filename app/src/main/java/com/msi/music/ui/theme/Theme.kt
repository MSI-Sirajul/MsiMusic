package com.msi.music.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.preference.PreferenceManager
import com.msi.music.R
import com.msi.music.core.model.player.PlayerColorScheme
import com.msi.music.extensions.hasS
import com.msi.music.extensions.observeKeyAsState
import com.msi.music.util.BLACK_THEME
import com.msi.music.util.GENERAL_THEME
import com.msi.music.util.GeneralTheme
import com.msi.music.util.MATERIAL_YOU
import com.msi.music.util.USE_CUSTOM_FONT

private val lightScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    inversePrimary = inversePrimaryLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    inversePrimary = inversePrimaryDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

@Composable
fun MSiMusicTheme(
    darkTheme: Boolean? = null,
    blackTheme: Boolean? = null,
    dynamicColor: Boolean? = null,
    customFont: Boolean? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val isInEditMode = LocalView.current.isInEditMode
    val preferences = remember(context, isInEditMode) {
        if (isInEditMode) null else PreferenceManager.getDefaultSharedPreferences(context)
    }

    val storedGeneralTheme = if (preferences != null) {
        val state by preferences.observeKeyAsState(GENERAL_THEME, GeneralTheme.AUTO)
        state
    } else {
        GeneralTheme.AUTO
    }
    val storedBlackTheme = if (preferences != null) {
        val state by preferences.observeKeyAsState(BLACK_THEME, false)
        state
    } else {
        false
    }
    val storedDynamicColor = if (preferences != null) {
        val state by preferences.observeKeyAsState(MATERIAL_YOU, hasS())
        state
    } else {
        hasS()
    }
    val storedCustomFont = if (preferences != null) {
        val state by preferences.observeKeyAsState(USE_CUSTOM_FONT, true)
        state
    } else {
        true
    }

    val resolvedBlackTheme = blackTheme ?: storedBlackTheme
    val effectiveGeneralTheme = if (resolvedBlackTheme) GeneralTheme.BLACK else storedGeneralTheme
    val resolvedDarkTheme = darkTheme ?: when (effectiveGeneralTheme) {
        GeneralTheme.LIGHT -> false
        GeneralTheme.DARK, GeneralTheme.BLACK -> true
        else -> isSystemInDarkTheme()
    }
    val resolvedDynamicColor = dynamicColor ?: storedDynamicColor
    val resolvedCustomFont = customFont ?: storedCustomFont

    var colorScheme = when {
        resolvedDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (resolvedDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        resolvedDarkTheme -> darkScheme
        else -> lightScheme
    }

    if (resolvedDarkTheme && resolvedBlackTheme) {
        colorScheme = colorScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = colorResource(R.color.surfaceContainerBlack),
            surfaceContainerLow = colorResource(R.color.surfaceContainerLowBlack),
            surfaceContainerLowest = colorResource(R.color.surfaceContainerLowestBlack)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = if (resolvedCustomFont) customTypography else defaultTypography,
        content = content
    )
}

@Composable
fun PlayerTheme(
    playerColorScheme: PlayerColorScheme,
    content: @Composable () -> Unit
) {
    val base = MaterialTheme.colorScheme

    val scheme = remember(playerColorScheme, base) {
        if (playerColorScheme.mode == PlayerColorScheme.Mode.AppTheme) {
            base
        } else {
            base.copy(
                surface = playerColorScheme.surface,
                primary = playerColorScheme.primary,
                onPrimary = playerColorScheme.onPrimary,
                onSurface = playerColorScheme.onSurface,
                onSurfaceVariant = playerColorScheme.onSurfaceVariant
            )
        }
    }

    MaterialTheme(
        colorScheme = scheme,
        typography = customTypography,
        content = content
    )
}