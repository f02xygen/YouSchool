package org.youschool.app.ui.components

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

internal data class CrackPoint(val xNorm: Float, val yNorm: Float)

internal data class IceCrack(
    val points: List<CrackPoint>,
    val isSecondary: Boolean = false
)

internal data class SnowParticle(
    val baseX: Float,
    val cycleSeconds: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val swayAmpNorm: Float,
    val swayFreq: Float,
    val baseAlpha: Float,
    val landDepthNorm: Float
)

internal data class SnowFrame(
    val xNorm: Float,
    val yNorm: Float,
    val alpha: Float,
    val radiusDp: Float
)

internal data class SnowCapBlob(
    val centerXNorm: Float,
    val widthNorm: Float,
    val heightDp: Float,
    val alphaFactor: Float
)

internal object FrozenPillGeometry {
    /**
     * Deterministic branching ice cracks anchored around the edges and rounded caps of the pill.
     * The central icon/text zone (x in 0.20..0.80, y in 0.26..0.74) is kept completely clear.
     */
    fun buildEdgeCracks(): List<IceCrack> = listOf(
        // Left rounded cap — upper fracture
        IceCrack(
            points = listOf(
                CrackPoint(0.015f, 0.20f),
                CrackPoint(0.048f, 0.29f),
                CrackPoint(0.075f, 0.27f),
                CrackPoint(0.112f, 0.36f)
            )
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.048f, 0.29f),
                CrackPoint(0.056f, 0.43f),
                CrackPoint(0.088f, 0.50f)
            ),
            isSecondary = true
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.075f, 0.27f),
                CrackPoint(0.095f, 0.16f)
            ),
            isSecondary = true
        ),

        // Left rounded cap — lower fracture
        IceCrack(
            points = listOf(
                CrackPoint(0.022f, 0.80f),
                CrackPoint(0.058f, 0.72f),
                CrackPoint(0.098f, 0.79f),
                CrackPoint(0.132f, 0.88f)
            )
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.058f, 0.72f),
                CrackPoint(0.076f, 0.62f)
            ),
            isSecondary = true
        ),

        // Right rounded cap — upper fracture (asymmetric from left)
        IceCrack(
            points = listOf(
                CrackPoint(0.985f, 0.23f),
                CrackPoint(0.946f, 0.31f),
                CrackPoint(0.918f, 0.24f),
                CrackPoint(0.884f, 0.33f)
            )
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.946f, 0.31f),
                CrackPoint(0.934f, 0.47f),
                CrackPoint(0.905f, 0.54f)
            ),
            isSecondary = true
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.918f, 0.24f),
                CrackPoint(0.902f, 0.13f)
            ),
            isSecondary = true
        ),

        // Right rounded cap — lower fracture
        IceCrack(
            points = listOf(
                CrackPoint(0.972f, 0.83f),
                CrackPoint(0.938f, 0.75f),
                CrackPoint(0.900f, 0.83f),
                CrackPoint(0.865f, 0.91f)
            )
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.938f, 0.75f),
                CrackPoint(0.922f, 0.64f)
            ),
            isSecondary = true
        ),

        // Top edge micro-cracks (strictly above center zone)
        IceCrack(
            points = listOf(
                CrackPoint(0.24f, 0.01f),
                CrackPoint(0.258f, 0.11f),
                CrackPoint(0.278f, 0.19f)
            )
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.258f, 0.11f),
                CrackPoint(0.244f, 0.17f)
            ),
            isSecondary = true
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.73f, 0.01f),
                CrackPoint(0.715f, 0.12f),
                CrackPoint(0.695f, 0.19f)
            )
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.715f, 0.12f),
                CrackPoint(0.736f, 0.18f)
            ),
            isSecondary = true
        ),

        // Bottom edge micro-cracks (strictly below center zone)
        IceCrack(
            points = listOf(
                CrackPoint(0.36f, 0.99f),
                CrackPoint(0.376f, 0.89f),
                CrackPoint(0.398f, 0.82f)
            ),
            isSecondary = true
        ),
        IceCrack(
            points = listOf(
                CrackPoint(0.65f, 0.99f),
                CrackPoint(0.635f, 0.88f),
                CrackPoint(0.616f, 0.81f)
            ),
            isSecondary = true
        )
    )

    fun defaultSnowCaps(): List<SnowCapBlob> = listOf(
        SnowCapBlob(centerXNorm = 0.14f, widthNorm = 0.12f, heightDp = 2.6f, alphaFactor = 0.55f),
        SnowCapBlob(centerXNorm = 0.30f, widthNorm = 0.15f, heightDp = 3.0f, alphaFactor = 0.65f),
        SnowCapBlob(centerXNorm = 0.48f, widthNorm = 0.13f, heightDp = 2.4f, alphaFactor = 0.52f),
        SnowCapBlob(centerXNorm = 0.66f, widthNorm = 0.16f, heightDp = 3.1f, alphaFactor = 0.68f),
        SnowCapBlob(centerXNorm = 0.83f, widthNorm = 0.12f, heightDp = 2.5f, alphaFactor = 0.54f)
    )
}

internal object SnowfallEngine {
    const val DEFAULT_PARTICLE_COUNT = 22

    fun defaultParticles(count: Int = DEFAULT_PARTICLE_COUNT): List<SnowParticle> {
        // Simple deterministic LCG so particle placement is stable across runs and tests.
        var seed = 0x2026_12_24L
        fun nextFloat(): Float {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            val bits = ((seed ushr 40) and 0xFFFFFFL).toFloat()
            return bits / 0x1000000L.toFloat()
        }

        val safeCount = count.coerceAtLeast(1)
        return List(safeCount) { index ->
            val slotStart = 0.04f + (0.92f / safeCount) * index
            val jitter = (nextFloat() - 0.5f) * (0.7f / safeCount)
            SnowParticle(
                baseX = (slotStart + jitter).coerceIn(0.03f, 0.97f),
                cycleSeconds = 3.8f + nextFloat() * 3.4f,
                phaseOffset = nextFloat(),
                radiusDp = 1.05f + nextFloat() * 1.45f,
                swayAmpNorm = 0.010f + nextFloat() * 0.018f,
                swayFreq = 1.0f + nextFloat() * 1.2f,
                baseAlpha = 0.48f + nextFloat() * 0.42f,
                landDepthNorm = 0.78f + nextFloat() * 0.22f
            )
        }
    }

    fun evaluate(particle: SnowParticle, elapsedSeconds: Float): SnowFrame {
        val raw = (elapsedSeconds / particle.cycleSeconds) + particle.phaseOffset
        val progress = ((raw % 1f) + 1f) % 1f

        val yNorm = progress * particle.landDepthNorm
        val swayAngle = 2.0 * PI * (progress * particle.swayFreq + particle.phaseOffset)
        val xNorm = (particle.baseX + sin(swayAngle).toFloat() * particle.swayAmpNorm)
            .coerceIn(0.01f, 0.99f)

        val fadeIn = (progress / 0.14f).coerceIn(0f, 1f)
        val fadeOut = ((1f - progress) / 0.22f).coerceIn(0f, 1f)
        val shimmer = 0.86f + 0.14f * sin(2.0 * PI * (progress * 3.0 + particle.phaseOffset)).toFloat()
        val alpha = (particle.baseAlpha * fadeIn * fadeOut * shimmer).coerceIn(0f, 1f)

        return SnowFrame(
            xNorm = xNorm,
            yNorm = yNorm,
            alpha = alpha,
            radiusDp = particle.radiusDp
        )
    }
}

fun ColorScheme.isDarkSurfaceForIce(): Boolean = surface.luminance() < 0.5f

fun frozenPillContainerColor(colorScheme: ColorScheme): Color {
    val isDark = colorScheme.isDarkSurfaceForIce()
    return if (isDark) {
        lerp(colorScheme.surfaceContainerHigh, Color(0xFFBFE6FF), 0.16f).copy(alpha = 0.78f)
    } else {
        lerp(colorScheme.surfaceContainerHigh, Color(0xFFE3F4FF), 0.50f).copy(alpha = 0.84f)
    }
}

fun frozenPillBackgroundBrush(colorScheme: ColorScheme): Brush {
    val isDark = colorScheme.isDarkSurfaceForIce()
    return if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                lerp(colorScheme.surfaceContainerHighest, Color(0xFFD8F1FF), 0.24f).copy(alpha = 0.82f),
                lerp(colorScheme.surfaceContainerHigh, Color(0xFFAAD9F8), 0.14f).copy(alpha = 0.74f),
                lerp(colorScheme.surfaceContainer, Color(0xFFC5E7FF), 0.18f).copy(alpha = 0.80f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f),
                lerp(colorScheme.surfaceContainerHigh, Color(0xFFD4EEFF), 0.45f).copy(alpha = 0.74f),
                lerp(colorScheme.surfaceContainerHighest, Color(0xFFC2E5FC), 0.52f).copy(alpha = 0.80f)
            )
        )
    }
}

fun frozenPillBorderBrush(colorScheme: ColorScheme): Brush {
    val isDark = colorScheme.isDarkSurfaceForIce()
    return if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFEBF8FF).copy(alpha = 0.65f),
                Color(0xFF9AD3F5).copy(alpha = 0.30f),
                Color(0xFFC8E9FF).copy(alpha = 0.22f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.94f),
                Color(0xFF8BC4E6).copy(alpha = 0.45f),
                Color(0xFF6DAAD0).copy(alpha = 0.34f)
            )
        )
    }
}

fun frozenActiveIndicatorColor(colorScheme: ColorScheme): Color {
    val isDark = colorScheme.isDarkSurfaceForIce()
    return if (isDark) {
        lerp(colorScheme.primaryContainer, Color(0xFFBCE3FF), 0.18f).copy(alpha = 0.92f)
    } else {
        lerp(colorScheme.primaryContainer, Color(0xFFE2F3FF), 0.28f).copy(alpha = 0.95f)
    }
}

/**
 * Draws semi-transparent frost edge glow, delicate branching ice cracks along edges/corners,
 * and a thin snow-dusting sheen along the top rim of the floating navigation pill.
 */
fun Modifier.drawFrozenIceOverlay(isDark: Boolean): Modifier = this.drawWithCache {
    val w = size.width
    val h = size.height
    val cornerRadiusPx = 32.dp.toPx()
    val cracks = FrozenPillGeometry.buildEdgeCracks()
    val snowCaps = FrozenPillGeometry.defaultSnowCaps()

    val crackPaths = cracks.map { crack ->
        val path = Path()
        crack.points.forEachIndexed { idx, pt ->
            val x = pt.xNorm * w
            val y = pt.yNorm * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        crack.isSecondary to path
    }

    val shadowOffset = Offset(0.6.dp.toPx(), 0.8.dp.toPx())
    val primaryStroke = Stroke(
        width = 0.95.dp.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )
    val secondaryStroke = Stroke(
        width = 0.65.dp.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    val topFrostBrush = Brush.verticalGradient(
        colors = listOf(
            if (isDark) Color(0xFFEAF7FF).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.72f),
            if (isDark) Color(0xFFB5E0FA).copy(alpha = 0.06f) else Color(0xFFD8F0FF).copy(alpha = 0.18f),
            Color.Transparent
        ),
        startY = 0f,
        endY = h * 0.42f
    )

    val leftFrostBrush = Brush.horizontalGradient(
        colors = listOf(
            if (isDark) Color(0xFFD2EEFF).copy(alpha = 0.16f) else Color(0xFFCDE9FC).copy(alpha = 0.42f),
            Color.Transparent
        ),
        startX = 0f,
        endX = w * 0.18f
    )

    val rightFrostBrush = Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            if (isDark) Color(0xFFD2EEFF).copy(alpha = 0.16f) else Color(0xFFCDE9FC).copy(alpha = 0.42f)
        ),
        startX = w * 0.82f,
        endX = w
    )

    val innerHighlightColor = if (isDark) {
        Color(0xFFE4F6FF).copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.65f)
    }

    val crackShadowColor = if (isDark) {
        Color(0xFF0A2438).copy(alpha = 0.36f)
    } else {
        Color(0xFF4F8BB3).copy(alpha = 0.30f)
    }

    val primaryCrackColor = if (isDark) {
        Color(0xFFEDF9FF).copy(alpha = 0.48f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }

    val secondaryCrackColor = if (isDark) {
        Color(0xFFD0ECFF).copy(alpha = 0.28f)
    } else {
        Color(0xFFF3FAFF).copy(alpha = 0.58f)
    }

    val snowRimColor = if (isDark) {
        Color(0xFFF2FAFF)
    } else {
        Color.White
    }

    val inset = 1.dp.toPx()
    val innerBorderStroke = Stroke(width = 0.8.dp.toPx())

    onDrawBehind {
        // Subtle frosted vignette along top and rounded side caps
        drawRect(brush = topFrostBrush)
        drawRect(brush = leftFrostBrush)
        drawRect(brush = rightFrostBrush)

        // Delicate specular inner rim inside the ice capsule
        drawRoundRect(
            color = innerHighlightColor,
            topLeft = Offset(inset, inset),
            size = Size((w - inset * 2f).coerceAtLeast(0f), (h - inset * 2f).coerceAtLeast(0f)),
            cornerRadius = CornerRadius((cornerRadiusPx - inset).coerceAtLeast(0f)),
            style = innerBorderStroke
        )

        // Branching edge cracks: refraction shadow pass + crystalline core pass
        crackPaths.forEach { (isSecondary, path) ->
            val stroke = if (isSecondary) secondaryStroke else primaryStroke
            val coreColor = if (isSecondary) secondaryCrackColor else primaryCrackColor

            drawContext.canvas.save()
            drawContext.canvas.translate(shadowOffset.x, shadowOffset.y)
            drawPath(
                path = path,
                color = crackShadowColor.copy(alpha = if (isSecondary) crackShadowColor.alpha * 0.65f else crackShadowColor.alpha),
                style = stroke
            )
            drawContext.canvas.restore()

            drawPath(
                path = path,
                color = coreColor,
                style = stroke
            )
        }

        // Subtle snow-dusting along the top edge where snowflakes land
        snowCaps.forEach { blob ->
            val blobW = w * blob.widthNorm
            val blobH = blob.heightDp.dp.toPx()
            val left = (blob.centerXNorm * w) - blobW / 2f
            drawOval(
                color = snowRimColor.copy(alpha = if (isDark) blob.alphaFactor * 0.28f else blob.alphaFactor * 0.62f),
                topLeft = Offset(left, -blobH * 0.42f),
                size = Size(blobW, blobH)
            )
        }
    }
}

/**
 * Lightweight, non-interactive snowfall overlay hovering directly above the floating navigation pill.
 * Does not modify layout bounds and never intercepts touch/scroll gestures.
 */
@Composable
fun FrozenPillSnowfallOverlay(
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val particles = remember { SnowfallEngine.defaultParticles() }
    val animationsEnabled = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }

    var elapsedSeconds by remember { mutableFloatStateOf(if (animationsEnabled) 0f else 1.7f) }

    if (animationsEnabled) {
        LaunchedEffect(Unit) {
            var startNanos = -1L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (startNanos < 0L) startNanos = frameNanos
                    elapsedSeconds = (frameNanos - startNanos) / 1_000_000_000f
                }
            }
        }
    }

    val coreBaseColor = if (isDark) Color(0xFFF6FCFF) else Color.White
    val haloBaseColor = if (isDark) Color(0xFFC2E7FF) else Color(0xFF66A7D4)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { clip = false }
    ) {
        val snowAbovePx = 44.dp.toPx()
        val snowLandPx = 10.dp.toPx()
        val totalFallHeight = snowAbovePx + snowLandPx
        val pillInsetX = 10.dp.toPx()
        val usableWidth = (size.width - pillInsetX * 2f).coerceAtLeast(0f)
        val t = elapsedSeconds

        for (i in particles.indices) {
            val frame = SnowfallEngine.evaluate(particles[i], t)
            if (frame.alpha <= 0.01f) continue

            val cx = pillInsetX + frame.xNorm * usableWidth
            val cy = -snowAbovePx + frame.yNorm * totalFallHeight
            val radiusPx = frame.radiusDp.dp.toPx()

            // Soft frosty halo improves visibility on both dark and bright cards.
            drawCircle(
                color = haloBaseColor.copy(alpha = frame.alpha * (if (isDark) 0.36f else 0.38f)),
                radius = radiusPx * 2.15f,
                center = Offset(cx, cy)
            )
            // Crisp snow core.
            drawCircle(
                color = coreBaseColor.copy(alpha = frame.alpha * (if (isDark) 0.90f else 0.96f)),
                radius = radiusPx,
                center = Offset(cx, cy)
            )
        }
    }
}
