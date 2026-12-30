package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings.bytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HearIdProfileTest {
    private val now = SoundcoreStatus.read(Recordings.LIBERTY_5)!!
    private val tested = listOf(25, 10, -5, -1, 19, 27, 23, 30)
    private val mine = EarCurves(List(8) { it * 5 }, List(8) { -it * 5 })

    private fun with(change: (ByteArray) -> Unit) = now.copy(hearId = now.hearId!!.copyOf().also(change))
    private fun SoundcoreStatus.part(from: Int, to: Int) = hearId!!.toList().subList(from, to)

    @Test
    fun readsTheRecordedProfile() {
        val profile = now.hearIdProfile!!
        assertEquals(EarCurves(tested, tested), profile.original)
        assertEquals(profile.original, profile.yours)
        assertEquals(false, profile.isYours)
    }

    @Test
    fun eachEarHasItsOwnCurve() {
        val profile = with { it[11] = 120; it[26] = 60; it[25] = 1 }.hearIdProfile!!
        assertEquals(listOf(25, 0), listOf(profile.original.left[0], profile.original.right[0]))
        assertEquals(listOf(-60, 25), listOf(profile.yours.left[0], profile.yours.right[0]))
        assertEquals(true, profile.isYours)
    }

    @Test
    fun yoursStartsAsTheOriginal() {
        for (empty in listOf(-1, 0)) assertEquals(EarCurves(tested, tested), with { it.fill(empty.toByte(), 26, 46) }.hearIdProfile!!.yours)
    }

    @Test
    fun noProfileMeansNoCurves() {
        assertNull(with { it.fill(-1, 1, 21) }.hearIdProfile)
        assertNull(SoundcoreStatus.read(Recordings.LIBERTY_4_NC)!!.hearIdProfile)
        assertNull(SoundcoreStatus.read(Recordings.P30I)!!.hearIdProfile)
    }

    @Test
    fun yoursNeverTouchesTheOriginal() {
        val changed = now.copy(hearId = now.hearIdWith(mine))
        assertEquals(now.part(0, 25), changed.part(0, 25))
        assertEquals(now.part(46, 48), changed.part(46, 48))
        assertEquals(1.toByte(), changed.hearId!![25])
        assertEquals(bytes("78 7d 82 87 8c 91 96 9b 00 00 78 73 6e 69 64 5f 5a 55 00 00").toList(), changed.part(26, 46))
        assertEquals(mine, changed.hearIdProfile!!.yours)
        val sounding = SoundcoreCommands.hearId(changed, true)!!.body.toList().subList(72, 92).filterIndexed { i, _ -> i % 2 == 0 }
        assertEquals("the left ear's curve sounds", changed.part(26, 36), sounding)
    }

    @Test
    fun goingBackToTheOriginalKeepsYours() {
        val yours = now.copy(hearId = now.hearIdWith(mine))
        val back = yours.copy(hearId = yours.hearIdWith(null))
        assertEquals(false, back.hearIdProfile!!.isYours)
        assertEquals(mine, back.hearIdProfile!!.yours)
        assertEquals(tested, back.hearIdProfile!!.original.left)
    }

    @Test
    fun aMusicStyleIsNotReplaced() = assertNull(with { it[25] = 2 }.hearIdWith(mine))

    @Test
    fun stepsAndLimits() {
        val from = EarCurves(tested, List(8) { 58 })
        assertEquals("only the dragged ear", EarCurves(listOf(40) + tested.drop(1), from.right), from.moved(0, 0, 40, both = false))
        val both = from.moved(0, 0, 35, both = true)
        assertEquals(listOf(35, 60), listOf(both.left[0], both.right[0]))
        assertEquals("tenths stay", 17, EarCurves(tested, List(8) { 12 }).moved(0, 0, 30, both = true).right[0])
        assertEquals(-60, from.moved(1, 7, -90, both = false).right[7])
    }

    @Test
    fun theCopiedTextIsReadable() {
        assertEquals("+2.5 +1 -0.5 -0.1 +1.9 +2.7 +2.3 +3", hearIdNumbers(tested))
        assertEquals("0 -6", hearIdNumbers(listOf(0, -60)))
    }
}
