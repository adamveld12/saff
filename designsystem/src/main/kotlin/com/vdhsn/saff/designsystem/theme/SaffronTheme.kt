package com.vdhsn.saff.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.vdhsn.saff.designsystem.tokens.SaffronColors
import com.vdhsn.saff.designsystem.tokens.SaffronEffects
import com.vdhsn.saff.designsystem.tokens.SaffronElevation
import com.vdhsn.saff.designsystem.tokens.SaffronMotion
import com.vdhsn.saff.designsystem.tokens.SaffronShapes
import com.vdhsn.saff.designsystem.tokens.SaffronSizes
import com.vdhsn.saff.designsystem.tokens.SaffronSpacing
import com.vdhsn.saff.designsystem.tokens.SaffronTypography

private val LocalColors = staticCompositionLocalOf { SaffronColors() }
private val LocalTypography = staticCompositionLocalOf { SaffronTypography() }
private val LocalSpacing = staticCompositionLocalOf { SaffronSpacing() }
private val LocalShapes = staticCompositionLocalOf { SaffronShapes() }
private val LocalElevation = staticCompositionLocalOf { SaffronElevation() }
private val LocalSizes = staticCompositionLocalOf { SaffronSizes() }
private val LocalMotion = staticCompositionLocalOf { SaffronMotion() }
private val LocalEffects = staticCompositionLocalOf { SaffronEffects() }

/** Token access: `Saffron.colors.accent`. Defaults apply outside a [SaffronTheme]. */
object Saffron {
    val colors @Composable @ReadOnlyComposable get() = LocalColors.current
    val typography @Composable @ReadOnlyComposable get() = LocalTypography.current
    val spacing @Composable @ReadOnlyComposable get() = LocalSpacing.current
    val shapes @Composable @ReadOnlyComposable get() = LocalShapes.current
    val elevation @Composable @ReadOnlyComposable get() = LocalElevation.current
    val sizes @Composable @ReadOnlyComposable get() = LocalSizes.current
    val motion @Composable @ReadOnlyComposable get() = LocalMotion.current
    val effects @Composable @ReadOnlyComposable get() = LocalEffects.current
}

@Composable
fun SaffronTheme(
    colors: SaffronColors = SaffronColors(),
    typography: SaffronTypography = SaffronTypography(),
    spacing: SaffronSpacing = SaffronSpacing(),
    shapes: SaffronShapes = SaffronShapes(),
    elevation: SaffronElevation = SaffronElevation(),
    sizes: SaffronSizes = SaffronSizes(),
    motion: SaffronMotion = SaffronMotion(),
    effects: SaffronEffects = SaffronEffects(),
    content: @Composable () -> Unit,
) = CompositionLocalProvider(
    LocalColors provides colors, LocalTypography provides typography, LocalSpacing provides spacing, LocalShapes provides shapes,
    LocalElevation provides elevation, LocalSizes provides sizes, LocalMotion provides motion, LocalEffects provides effects,
    content = content,
)
