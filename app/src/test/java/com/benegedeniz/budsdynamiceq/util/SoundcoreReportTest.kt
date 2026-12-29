package com.benegedeniz.budsdynamiceq.util

import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The report is posted in public, so nothing in it may say whose earbuds these are. */
class SoundcoreReportTest {
    private val address = "AC:12:2F:0A:0B:0C"

    /** The bytes as the report shows them, over all of its lines. */
    private fun shown(report: String) = report.lines().filter { it.matches(Regex("((xx|[0-9a-f]{2}) ?)+")) }.flatMap { it.trim().split(" ") }

    private fun hex(bytes: ByteArray) = bytes.map { "%02x".format(it) }

    private fun List<String>.has(part: List<String>) = windowed(part.size).any { it == part }

    @Test fun hidesTheSerial() {
        val report = SoundcoreReport.of(Recordings.SPACE_A40, "11:22:33:44:55:66", "1.9.0")
        val shown = shown(report)
        assertEquals(hex("3936".toByteArray()), shown.subList(16, 20))
        assertEquals(List(12) { "xx" }, shown.subList(20, 32))
        assertEquals(hex(Recordings.SPACE_A40).take(20), shown.take(20))
        assertEquals(hex(Recordings.SPACE_A40).drop(32), shown.drop(32))
        assertTrue(report, "3936" in report)
    }

    @Test fun hidesTheAddressWhereverItIs() {
        val raw = byteArrayOf(0xAC.toByte(), 0x12, 0x2F, 0x0A, 0x0B, 0x0C)
        val serial = "3957AC122F0A0B0C".toByteArray()
        val state = Recordings.LIBERTY_5_PRO.copyOf()
        serial.copyInto(state, 30)
        raw.copyInto(state, 280)
        raw.reversedArray().copyInto(state, state.size - 6)
        val shown = shown(SoundcoreReport.of(state, address, "1.9.0"))
        assertEquals(state.size, shown.size)
        for (secret in listOf(raw, raw.reversedArray(), "AC122F0A0B0C".toByteArray())) assertFalse(shown.has(hex(secret)))
        assertEquals(hex("3957".toByteArray()), shown.subList(30, 34))
        for (place in listOf(34 until 46, 280 until 286, state.size - 6 until state.size)) assertTrue("$place", place.all { shown[it] == "xx" })
    }

    @Test fun hidesTheAddressWrittenInAnyWay() {
        for (text in listOf("ac122f0a0b0c", "0C0B0A2F12AC", "AC:12:2F:0A:0B:0C", "ac-12-2f-0a-0b-0c", "0c:0b:0a:2f:12:ac")) {
            val state = Recordings.LIBERTY_5_PRO.copyOf()
            text.toByteArray().copyInto(state, 170)
            val shown = shown(SoundcoreReport.of(state, address, "1.9.0"))
            assertTrue(text, (170 until 170 + text.length).all { shown[it] == "xx" })
        }
    }

    @Test fun keepsWhatWeNeed() {
        val state = Recordings.LIBERTY_5_PRO
        val report = SoundcoreReport.of(state, address, "1.9.0")
        assertEquals(hex(state), shown(report))
        assertTrue(report, "${state.size} bytes" in report)
        assertTrue(report, "Budzy 1.9.0" in report)
        assertFalse(report, "AC" in report)
    }
}
