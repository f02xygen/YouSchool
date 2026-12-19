package org.youschool.app.ui.theme

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

data class ExtractedWallpaperPalette(
    val seed: Color,
    val accentCandidates: List<Color>
)

internal data class Oklch(val l: Double, val c: Double, val h: Double)

internal fun srgbToOklch(color: Color): Oklch {
    val r = srgbToLinear(color.red.toDouble())
    val g = srgbToLinear(color.green.toDouble())
    val b = srgbToLinear(color.blue.toDouble())

    val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
    val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
    val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b

    val lRoot = cbrt(l)
    val mRoot = cbrt(m)
    val sRoot = cbrt(s)

    val okL = 0.2104542553 * lRoot + 0.7936177850 * mRoot - 0.0040720468 * sRoot
    val okA = 1.9779984951 * lRoot - 2.4285922050 * mRoot + 0.4505937099 * sRoot
    val okB = 0.0259040371 * lRoot + 0.7827717662 * mRoot - 0.8086757660 * sRoot

    val c = hypot(okA, okB)
    var h = Math.toDegrees(atan2(okB, okA))
    if (h < 0.0) h += 360.0
    return Oklch(okL, c, h)
}

private fun oklchToLinearRgb(l: Double, c: Double, hDeg: Double): Triple<Double, Double, Double> {
    val hRad = hDeg * (PI / 180.0)
    val a = c * cos(hRad)
    val b = c * sin(hRad)

    val lRoot = l + 0.3963377774 * a + 0.2158037573 * b
    val mRoot = l - 0.1055613458 * a - 0.0638541728 * b
    val sRoot = l - 0.0894841775 * a - 1.2914855480 * b

    val l3 = lRoot * lRoot * lRoot
    val m3 = mRoot * mRoot * mRoot
    val s3 = sRoot * sRoot * sRoot

    val r = 4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3
    val g = -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3
    val blue = -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3
    return Triple(r, g, blue)
}

private fun isInGamut(rgb: Triple<Double, Double, Double>): Boolean {
    return rgb.first in 0.0..1.0 && rgb.second in 0.0..1.0 && rgb.third in 0.0..1.0
}

private fun oklchToColor(l: Double, c: Double, hDeg: Double): Color {
    val clampedL = l.coerceIn(0.0, 1.0)
    if (clampedL <= 0.0001) return Color.Black
    if (clampedL >= 0.9999) return Color.White

    val targetC = c.coerceAtLeast(0.0)
    val initial = oklchToLinearRgb(clampedL, targetC, hDeg)
    val rgb = if (isInGamut(initial)) {
        initial
    } else {
        var lo = 0.0
        var hi = targetC
        repeat(18) {
            val mid = (lo + hi) * 0.5
            if (isInGamut(oklchToLinearRgb(clampedL, mid, hDeg))) {
                lo = mid
            } else {
                hi = mid
            }
        }
        oklchToLinearRgb(clampedL, lo, hDeg)
    }

    return Color(
        red = linearToSrgb(rgb.first.coerceIn(0.0, 1.0)).toFloat(),
        green = linearToSrgb(rgb.second.coerceIn(0.0, 1.0)).toFloat(),
        blue = linearToSrgb(rgb.third.coerceIn(0.0, 1.0)).toFloat(),
        alpha = 1f
    )
}

private fun srgbToLinear(c: Double): Double {
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

private fun linearToSrgb(c: Double): Double {
    return if (c <= 0.0031308) c * 12.92 else 1.055 * c.pow(1.0 / 2.4) - 0.055
}

internal fun relativeLuminance(color: Color): Double {
    val r = srgbToLinear(color.red.toDouble())
    val g = srgbToLinear(color.green.toDouble())
    val b = srgbToLinear(color.blue.toDouble())
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

internal fun contrastRatio(first: Color, second: Color): Double {
    val l1 = relativeLuminance(first)
    val l2 = relativeLuminance(second)
    val brighter = max(l1, l2)
    val darker = min(l1, l2)
    return (brighter + 0.05) / (darker + 0.05)
}

private fun ensureContrast(background: Color, preferred: Color, fallbackLight: Color, fallbackDark: Color): Color {
    if (contrastRatio(background, preferred) >= 4.5) return preferred
    return if (contrastRatio(background, fallbackLight) >= contrastRatio(background, fallbackDark)) {
        fallbackLight
    } else {
        fallbackDark
    }
}

internal fun selectBestSeedColor(colors: List<Color>): Color {
    if (colors.isEmpty()) return Color(0xFF757575)
    return colors.maxByOrNull { color ->
        val oklch = srgbToOklch(color)
        val lightnessPenalty = when {
            oklch.l < 0.12 -> 0.35
            oklch.l > 0.94 -> 0.45
            else -> 1.0
        }
        oklch.c * lightnessPenalty
    } ?: colors.first()
}

fun generateMaterial3ColorScheme(seedColor: Color, isDark: Boolean): ColorScheme {
    val seed = srgbToOklch(seedColor)
    val isAchromatic = seed.c < 0.025

    val hue = seed.h
    val tertiaryHue = (hue + 60.0) % 360.0

    val primaryChroma = if (isAchromatic) 0.0 else seed.c.coerceIn(0.08, 0.20)
    val secondaryChroma = if (isAchromatic) 0.0 else (primaryChroma * 0.38).coerceIn(0.025, 0.07)
    val tertiaryChroma = if (isAchromatic) 0.0 else (primaryChroma * 0.65).coerceIn(0.05, 0.14)
    val neutralChroma = if (isAchromatic) 0.0 else (primaryChroma * 0.08).coerceIn(0.008, 0.022)
    val neutralVariantChroma = if (isAchromatic) 0.0 else (primaryChroma * 0.14).coerceIn(0.014, 0.036)

    val pureWhite = Color.White
    val darkInk = Color(0xFF141214)

    return if (isDark) {
        val primary = oklchToColor(0.80, primaryChroma * 0.85, hue)
        val onPrimary = ensureContrast(primary, oklchToColor(0.22, primaryChroma * 0.70, hue), pureWhite, darkInk)
        val primaryContainer = oklchToColor(0.32, primaryChroma * 0.85, hue)
        val onPrimaryContainer = ensureContrast(primaryContainer, oklchToColor(0.91, primaryChroma * 0.35, hue), pureWhite, darkInk)

        val secondary = oklchToColor(0.80, secondaryChroma, hue)
        val onSecondary = ensureContrast(secondary, oklchToColor(0.22, secondaryChroma, hue), pureWhite, darkInk)
        val secondaryContainer = oklchToColor(0.31, secondaryChroma, hue)
        val onSecondaryContainer = ensureContrast(secondaryContainer, oklchToColor(0.90, secondaryChroma * 0.7, hue), pureWhite, darkInk)

        val tertiary = oklchToColor(0.80, tertiaryChroma * 0.85, tertiaryHue)
        val onTertiary = ensureContrast(tertiary, oklchToColor(0.22, tertiaryChroma * 0.70, tertiaryHue), pureWhite, darkInk)
        val tertiaryContainer = oklchToColor(0.32, tertiaryChroma * 0.85, tertiaryHue)
        val onTertiaryContainer = ensureContrast(tertiaryContainer, oklchToColor(0.91, tertiaryChroma * 0.35, tertiaryHue), pureWhite, darkInk)

        val surface = oklchToColor(0.14, neutralChroma, hue)
        val onSurface = oklchToColor(0.91, neutralChroma * 0.8, hue)
        val surfaceVariant = oklchToColor(0.30, neutralVariantChroma, hue)
        val onSurfaceVariant = oklchToColor(0.81, neutralVariantChroma * 0.8, hue)
        val surfaceContainerLowest = oklchToColor(0.10, neutralChroma, hue)
        val surfaceContainerLow = oklchToColor(0.16, neutralChroma, hue)
        val surfaceContainer = oklchToColor(0.19, neutralChroma, hue)
        val surfaceContainerHigh = oklchToColor(0.22, neutralChroma, hue)
        val surfaceContainerHighest = oklchToColor(0.26, neutralChroma, hue)
        val outline = oklchToColor(0.62, neutralVariantChroma, hue)
        val outlineVariant = oklchToColor(0.33, neutralVariantChroma, hue)

        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = surfaceContainerLowest,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
            outline = outline,
            outlineVariant = outlineVariant
        )
    } else {
        val primary = oklchToColor(0.45, primaryChroma, hue)
        val onPrimary = ensureContrast(primary, oklchToColor(0.99, 0.0, hue), pureWhite, darkInk)
        val primaryContainer = oklchToColor(0.90, primaryChroma * 0.38, hue)
        val onPrimaryContainer = ensureContrast(primaryContainer, oklchToColor(0.20, primaryChroma * 0.85, hue), pureWhite, darkInk)

        val secondary = oklchToColor(0.44, secondaryChroma, hue)
        val onSecondary = ensureContrast(secondary, oklchToColor(0.99, 0.0, hue), pureWhite, darkInk)
        val secondaryContainer = oklchToColor(0.90, secondaryChroma * 0.75, hue)
        val onSecondaryContainer = ensureContrast(secondaryContainer, oklchToColor(0.20, secondaryChroma, hue), pureWhite, darkInk)

        val tertiary = oklchToColor(0.45, tertiaryChroma, tertiaryHue)
        val onTertiary = ensureContrast(tertiary, oklchToColor(0.99, 0.0, hue), pureWhite, darkInk)
        val tertiaryContainer = oklchToColor(0.90, tertiaryChroma * 0.38, tertiaryHue)
        val onTertiaryContainer = ensureContrast(tertiaryContainer, oklchToColor(0.20, tertiaryChroma * 0.85, tertiaryHue), pureWhite, darkInk)

        val surface = oklchToColor(0.985, neutralChroma * 0.6, hue)
        val onSurface = oklchToColor(0.16, neutralChroma, hue)
        val surfaceVariant = oklchToColor(0.90, neutralVariantChroma, hue)
        val onSurfaceVariant = oklchToColor(0.33, neutralVariantChroma, hue)
        val surfaceContainerLowest = Color.White
        val surfaceContainerLow = oklchToColor(0.965, neutralChroma * 0.7, hue)
        val surfaceContainer = oklchToColor(0.945, neutralChroma * 0.8, hue)
        val surfaceContainerHigh = oklchToColor(0.925, neutralChroma * 0.9, hue)
        val surfaceContainerHighest = oklchToColor(0.90, neutralChroma, hue)
        val outline = oklchToColor(0.54, neutralVariantChroma, hue)
        val outlineVariant = oklchToColor(0.80, neutralVariantChroma, hue)

        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
            outline = outline,
            outlineVariant = outlineVariant
        )
    }
}

@RequiresApi(Build.VERSION_CODES.O_MR1)
private fun WallpaperColors.toCandidateColors(): List<Color> {
    val result = mutableListOf<Color>()
    result.add(Color(primaryColor.toArgb()))
    secondaryColor?.let { result.add(Color(it.toArgb())) }
    tertiaryColor?.let { result.add(Color(it.toArgb())) }
    return result.distinct()
}

fun extractWallpaperPalette(context: Context): ExtractedWallpaperPalette? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
    return try {
        val manager = WallpaperManager.getInstance(context.applicationContext)
        val colors = manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            ?: manager.getWallpaperColors(WallpaperManager.FLAG_LOCK)
            ?: return null
        val candidates = colors.toCandidateColors()
        if (candidates.isEmpty()) return null
        ExtractedWallpaperPalette(
            seed = selectBestSeedColor(candidates),
            accentCandidates = candidates
        )
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun rememberWallpaperPalette(): ExtractedWallpaperPalette? {
    val context = LocalContext.current
    val paletteState = remember(context) {
        mutableStateOf(extractWallpaperPalette(context))
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        DisposableEffect(context) {
            val manager = try {
                WallpaperManager.getInstance(context.applicationContext)
            } catch (_: Throwable) {
                null
            }
            val listener = WallpaperManager.OnColorsChangedListener { _, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0 ||
                    (which and WallpaperManager.FLAG_LOCK) != 0
                ) {
                    paletteState.value = extractWallpaperPalette(context)
                }
            }
            val registered = try {
                if (manager != null) {
                    manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                    true
                } else {
                    false
                }
            } catch (_: Throwable) {
                false
            }
            onDispose {
                if (registered && manager != null) {
                    try {
                        manager.removeOnColorsChangedListener(listener)
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    return paletteState.value
}
