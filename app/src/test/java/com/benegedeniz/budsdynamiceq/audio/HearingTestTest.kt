package com.benegedeniz.budsdynamiceq.audio

import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.EarCurves
import kotlin.math.abs
import kotlin.math.log10
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HearingTestTest {
    /** What somebody with usual hearing answers. */
    private val usual = listOf(-56f, -58f, -58f, -64f, -54f, -48f)
    private fun peak(from: Double, to: Double) = (0..20000).maxOf { abs(HearingTest.sample(from + (to - from) * it / 20000, 1600)) }
    private fun db(peak: Float) = 20 * log10(peak)

    @Test
    fun getsLouderSlowlyAndStaysWithinTheLimits() {
        assertEquals(HearingTest.QUIET, HearingTest.level(-1f), 0f)
        assertEquals(HearingTest.QUIET + 10, HearingTest.level(2f), .01f)
        assertEquals(HearingTest.LOUD, HearingTest.level(99f), 0f)
        assertEquals(12.8f, HearingTest.SECONDS, .01f)
    }

    @Test
    fun theToneIsWhatTheLevelSays() {
        assertEquals("silent while waiting", 0f, peak(-3.0, 0.0), 0f)
        assertEquals(HearingTest.level(4f), db(peak(4.0, 4.3)), .2f)
        assertEquals("a gap between two beeps", 0f, peak(4.31, 4.49), 0f)
        assertTrue("never louder than the limit", db(peak(0.0, 20.0)) <= HearingTest.LOUD + .01f)
        assertEquals("over", 0f, peak(HearingTest.SECONDS + .01, 20.0), 0f)
        assertTrue("no click at the start of a beep", abs(HearingTest.sample(10.0002, 1600)) < .01f * peak(10.0, 10.3))
    }

    @Test
    fun aTapBeforeAnythingCouldBeHeardIsEarly() {
        assertTrue(HearingTest.isEarly(-1f) && HearingTest.isEarly(.2f))
        assertFalse(HearingTest.isEarly(1f))
    }

    @Test
    fun usualHearingChangesNothingAtAnyVolume() {
        val flat = EarCurves(List(8) { 0 }, List(8) { 0 })
        assertEquals(flat, HearingTest.curves(usual, usual))
        assertEquals(flat, HearingTest.curves(usual.map { it + 9 }, usual.map { it + 9 }))
        assertEquals(HearingFinding.EVEN, HearingTest.finding(flat))
    }

    @Test
    fun anEarThatNeedsMoreGetsHalfOfIt() {
        val left = usual.toMutableList().also { it[4] += 8f; it[5] += 30f; it[0] -= 20f }
        val curves = HearingTest.curves(left, usual)
        assertEquals("from -3 to +6 dB, and no bass", listOf(0, 0, -30, 0, 0, 0, 40, 60), curves.left)
        assertEquals(List(8) { 0 }, curves.right)
        assertEquals(HearingFinding.LEFT, HearingTest.finding(curves))
        assertEquals(HearingFinding.RIGHT, HearingTest.finding(EarCurves(curves.right, curves.left)))
        assertEquals(HearingFinding.BOTH, HearingTest.finding(EarCurves(curves.left, curves.left)))
        assertEquals(HearingFinding.OTHER, HearingTest.finding(EarCurves(listOf(0, 0, 40, 0, 0, 0, 0, 0), curves.right)))
    }

    @Test
    fun hearingNothingAtAllIsStillAProfile() {
        val curves = HearingTest.curves(List(6) { HearingTest.LOUD }, List(6) { HearingTest.LOUD })
        assertTrue((curves.left + curves.right).all { it in -30..60 })
    }
}
