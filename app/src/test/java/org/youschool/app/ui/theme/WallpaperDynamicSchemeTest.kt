package org.youschool.app.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WallpaperDynamicSchemeTest {

    private fun hueDistanceDeg(h1: Double, h2: Double): Double {
        val diff = abs(h1 - h2) % 360.0
        return if (diff > 180.0) 360.0 - diff else diff
    }

    @Test
    fun selectBestSeedColorPrefersSaturatedAccentOverDarkNeutral() {
        val darkGray = Color(0xFF1A1C1E)
        val vibrantGreen = Color(0xFF2E9E47)
        val mutedSlate = Color(0xFF4A5058)

        val seed = selectBestSeedColor(listOf(darkGray, vibrantGreen, mutedSlate))
        assertEquals(vibrantGreen, seed)
    }

    @Test
    fun generateMaterial3ColorSchemePreservesHueAndMeetsContrast() {
        val seeds = listOf(
            Color(0xFFD32F2F), // Red
            Color(0xFF2E7D32), // Green
            Color(0xFFFBC02D), // Yellow
            Color(0xFF7B1FA2)  // Purple
        )

        val generatedLightPrimaries = mutableListOf<Color>()
        val generatedDarkPrimaries = mutableListOf<Color>()

        for (seed in seeds) {
            val seedHue = srgbToOklch(seed).h

            for (isDark in listOf(false, true)) {
                val scheme = generateMaterial3ColorScheme(seed, isDark = isDark)
                val primaryHue = srgbToOklch(scheme.primary).h

                assertTrue(
                    "Primary hue ($primaryHue) drifted too far from seed hue ($seedHue) for isDark=$isDark",
                    hueDistanceDeg(seedHue, primaryHue) < 12.0
                )
                assertTrue(
                    "Primary/onPrimary contrast too low for seed=$seed isDark=$isDark",
                    contrastRatio(scheme.primary, scheme.onPrimary) >= 4.5
                )
                assertTrue(
                    "PrimaryContainer/onPrimaryContainer contrast too low for seed=$seed isDark=$isDark",
                    contrastRatio(scheme.primaryContainer, scheme.onPrimaryContainer) >= 4.5
                )
                assertTrue(
                    "Surface/onSurface contrast too low for seed=$seed isDark=$isDark",
                    contrastRatio(scheme.surface, scheme.onSurface) >= 4.5
                )

                if (isDark) generatedDarkPrimaries.add(scheme.primary)
                else generatedLightPrimaries.add(scheme.primary)
            }
        }

        // Distinct seeds must produce distinct primary colors (no hardcoded blue fallback).
        assertEquals(seeds.size, generatedLightPrimaries.distinct().size)
        assertEquals(seeds.size, generatedDarkPrimaries.distinct().size)
    }

    @Test
    fun achromaticSeedStaysNeutralWithoutBlueTint() {
        val neutralSeed = Color(0xFF505050)
        val light = generateMaterial3ColorScheme(neutralSeed, isDark = false)
        val dark = generateMaterial3ColorScheme(neutralSeed, isDark = true)

        assertTrue(srgbToOklch(light.primary).c < 0.005)
        assertTrue(srgbToOklch(dark.primary).c < 0.005)
        assertTrue(contrastRatio(light.primary, light.onPrimary) >= 4.5)
        assertTrue(contrastRatio(dark.primary, dark.onPrimary) >= 4.5)
    }
}
