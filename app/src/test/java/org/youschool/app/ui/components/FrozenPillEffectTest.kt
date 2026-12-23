package org.youschool.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrozenPillEffectTest {

    @Test
    fun edgeCracksStayWithinNormalizedBoundsAndHaveValidPaths() {
        val cracks = FrozenPillGeometry.buildEdgeCracks()
        assertTrue(cracks.isNotEmpty())
        cracks.forEach { crack ->
            assertTrue("Each crack must have at least 2 points", crack.points.size >= 2)
            crack.points.forEach { pt ->
                assertTrue("xNorm out of range: ${pt.xNorm}", pt.xNorm in 0f..1f)
                assertTrue("yNorm out of range: ${pt.yNorm}", pt.yNorm in 0f..1f)
            }
        }
    }

    @Test
    fun edgeCracksNeverEnterCenterIconZone() {
        val cracks = FrozenPillGeometry.buildEdgeCracks()
        cracks.forEach { crack ->
            crack.points.forEach { pt ->
                val inCenter = pt.xNorm in 0.20f..0.80f && pt.yNorm in 0.26f..0.74f
                assertFalse("Crack point entered center zone: $pt", inCenter)
            }
        }
    }

    @Test
    fun snowCapsStayWithinBounds() {
        val caps = FrozenPillGeometry.defaultSnowCaps()
        assertTrue(caps.isNotEmpty())
        caps.forEach { cap ->
            assertTrue(cap.centerXNorm in 0f..1f)
            assertTrue(cap.widthNorm > 0f && cap.widthNorm <= 0.3f)
            assertTrue(cap.heightDp > 0f && cap.heightDp <= 5f)
            assertTrue(cap.alphaFactor in 0f..1f)
        }
    }

    @Test
    fun snowfallParticlesAreDeterministicAndDistributedAcrossWidth() {
        val p1 = SnowfallEngine.defaultParticles(22)
        val p2 = SnowfallEngine.defaultParticles(22)
        assertEquals(p1, p2)
        assertEquals(22, p1.size)

        val minX = p1.minOf { it.baseX }
        val maxX = p1.maxOf { it.baseX }
        assertTrue("Particles should cover left edge: $minX", minX < 0.15f)
        assertTrue("Particles should cover right edge: $maxX", maxX > 0.85f)
        p1.forEach { p ->
            assertTrue(p.cycleSeconds > 0f)
            assertTrue(p.radiusDp > 0f)
            assertTrue(p.baseAlpha in 0f..1f)
            assertTrue(p.landDepthNorm in 0.5f..1f)
        }
    }

    @Test
    fun snowfallEvaluateMovesDownwardAndLoopsCleanly() {
        val particle = SnowParticle(
            baseX = 0.5f,
            cycleSeconds = 4.0f,
            phaseOffset = 0.0f,
            radiusDp = 2.0f,
            swayAmpNorm = 0.02f,
            swayFreq = 1.0f,
            baseAlpha = 0.8f,
            landDepthNorm = 0.9f
        )

        val start = SnowfallEngine.evaluate(particle, 0.0f)
        val early = SnowfallEngine.evaluate(particle, 0.4f)
        val mid = SnowfallEngine.evaluate(particle, 2.0f)
        val late = SnowfallEngine.evaluate(particle, 3.8f)
        val looped = SnowfallEngine.evaluate(particle, 4.0f)

        assertEquals(0f, start.yNorm, 0.0001f)
        assertEquals(0f, start.alpha, 0.0001f)
        assertTrue("y must increase over time", early.yNorm < mid.yNorm && mid.yNorm < late.yNorm)
        assertTrue("Mid-flight alpha should be visible", mid.alpha > 0.5f)
        assertTrue("Near landing alpha should fade out", late.alpha < mid.alpha)
        assertEquals(start.yNorm, looped.yNorm, 0.0001f)
        assertEquals(start.xNorm, looped.xNorm, 0.0001f)
    }

    @Test
    fun snowfallEvaluateHandlesNegativeElapsedTimeSafely() {
        val particle = SnowfallEngine.defaultParticles(4).first()
        val frame = SnowfallEngine.evaluate(particle, -2.5f)
        assertTrue(frame.xNorm in 0.01f..0.99f)
        assertTrue(frame.yNorm in 0f..1f)
        assertTrue(frame.alpha in 0f..1f)
    }
}
