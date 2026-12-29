package com.benegedeniz.budsdynamiceq.bluetooth

import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.model.PlacementState
import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The messages were captured from real pairs by the GalaxyBudsClient project, whose tests name the values they hold. */
class OlderBudsTest {
    private fun bytes(hex: String) = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private val buds = bytes("fe0112610300465f0100000000020107002201a575ee")
    private val budsPlus = bytes("fd1b10610d00575401001165000000030022010401040100000003001e55dd")
    private val budsLive = bytes("fd1c106109010f610100116400000022010017011701000003001000000281dd")
    private val budsPro = bytes("fd290c610a02595e010113640001002200002a012a0101000355000201000002001000010000220200009d24dd")
    private val buds2Pro = bytes("fd3100610d046464010033580001bf220001460146010000033500030010010101013203010101000cae0100030001000101b637dd")

    private fun frames(bytes: ByteArray, wire: BudsWire): Pair<Int, List<Pair<Byte, ByteArray>>> {
        val found = mutableListOf<Pair<Byte, ByteArray>>()
        val used = SppFrames.read(bytes, bytes.size, wire) { id, payload -> found += id to payload }
        return used to found
    }

    private fun status(model: BudsModel, packet: ByteArray): BudsStatus {
        val (id, payload) = frames(packet, model.wire).second.single()
        return OlderBuds.read(model, id, payload)!!
    }

    @Test
    fun readsTheFirstBuds() = assertEquals(
        BudsStatus(
            batteryL = 70, batteryR = 95, batteryCase = -1, placementL = PlacementState.IDLE, placementR = PlacementState.IDLE,
            mode = NoiseControlMode.OFF, ambientVolume = 2,
        ),
        status(BudsModel.BUDS, buds),
    )

    @Test
    fun readsBudsPlus() = assertEquals(
        BudsStatus(
            batteryL = 87, batteryR = 84, batteryCase = -1, placementL = PlacementState.WEARING, placementR = PlacementState.WEARING,
            mode = NoiseControlMode.OFF, ambientVolume = 0, ambientDuringCalls = false, inEarForCalls = true,
        ),
        status(BudsModel.BUDS_PLUS, budsPlus),
    )

    @Test
    fun readsBudsLive() = assertEquals(
        BudsStatus(
            batteryL = 15, batteryR = 97, batteryCase = -1, placementL = PlacementState.WEARING, placementR = PlacementState.WEARING,
            mode = NoiseControlMode.NOISE_CANCELLATION, inEarForCalls = true, balance = 16,
        ),
        status(BudsModel.BUDS_LIVE, budsLive),
    )

    @Test
    fun readsBudsPro() = assertEquals(
        BudsStatus(
            batteryL = 89, batteryR = 94, batteryCase = 100, placementL = PlacementState.WEARING, placementR = PlacementState.CASE,
            mode = NoiseControlMode.OFF, ambientVolume = 2, ancLevel = 1, conversationDetection = false,
            oneEarbudNoiseControl = false, ambientDuringCalls = false, inEarForCalls = true, balance = 16,
        ),
        status(BudsModel.BUDS_PRO, budsPro),
    )

    @Test
    fun shortMessagesFromOldFirmwareAreFine() {
        val status = OlderBuds.read(BudsModel.BUDS_PRO, 0x61, bytes("0102595e01"))!!
        assertEquals(89, status.batteryL)
        assertNull(status.mode)
        assertNull(status.placementL)
        assertEquals(BudsStatus(batteryCase = -1), OlderBuds.read(BudsModel.BUDS, 0x60, byteArrayOf()))
    }

    @Test
    fun splitsAStreamAtAnyPoint() {
        for ((wire, packet) in listOf(BudsWire.ORIGINAL to buds, BudsWire.STANDARD to budsPro, BudsWire.MODERN to buds2Pro)) {
            val stream = bytes("0011") + packet + packet
            for (cut in 0..stream.size) {
                val seen = mutableListOf<Byte>()
                val used = SppFrames.read(stream, cut, wire) { id, _ -> seen += id }
                val rest = stream.copyOfRange(used, stream.size)
                SppFrames.read(rest, rest.size, wire) { id, _ -> seen += id }
                assertEquals("$wire cut at $cut", listOf<Byte>(0x61, 0x61), seen)
            }
        }
    }

    @Test
    fun writesWhatRealPairsWrite() {
        // Same message, same checksum; only the type bit differs, since the captures are answers and the app sends requests.
        for ((wire, packet) in listOf(BudsWire.ORIGINAL to buds, BudsWire.STANDARD to budsLive, BudsWire.MODERN to buds2Pro)) {
            val (id, payload) = frames(packet, wire).second.single()
            val expected = packet.copyOf()
            if (wire == BudsWire.ORIGINAL) expected[1] = 0 else expected[2] = (expected[2].toInt() and 0x03).toByte()
            assertArrayEquals("$wire", expected, SppPacketEncoder.buildPacket(id, payload, wire))
        }
    }

    @Test
    fun noiseCommandsMatchWhatEachPairUnderstands() {
        fun command(model: BudsModel, mode: NoiseControlMode) = OlderBuds.noiseCommand(model, mode)?.let { (id, p) -> (id.toInt() and 0xFF) to p.toList() }
        val on = listOf<Byte>(1)
        val off = listOf<Byte>(0)
        for (model in listOf(BudsModel.BUDS, BudsModel.BUDS_PLUS)) {
            assertEquals(128 to on, command(model, NoiseControlMode.TRANSPARENT))
            assertEquals(128 to off, command(model, NoiseControlMode.OFF))
            assertNull(command(model, NoiseControlMode.NOISE_CANCELLATION))
        }
        assertEquals(152 to on, command(BudsModel.BUDS_LIVE, NoiseControlMode.NOISE_CANCELLATION))
        assertEquals(152 to off, command(BudsModel.BUDS_LIVE, NoiseControlMode.OFF))
        assertNull(command(BudsModel.BUDS_LIVE, NoiseControlMode.TRANSPARENT))
        assertEquals(120 to listOf<Byte>(2), command(BudsModel.BUDS_PRO, NoiseControlMode.TRANSPARENT))
        assertNull(command(BudsModel.BUDS_PRO, NoiseControlMode.ADAPTIVE))
    }

    @Test
    fun firstBudsCountPresetsFromFive() {
        assertEquals(listOf<Byte>(1, 5), OlderBuds.equalizerPayload(BudsModel.BUDS, EqPreset.BASS_BOOST).toList())
        assertEquals(listOf<Byte>(1, 9), OlderBuds.equalizerPayload(BudsModel.BUDS, EqPreset.TREBLE_BOOST).toList())
        assertEquals(listOf<Byte>(0, 5), OlderBuds.equalizerPayload(BudsModel.BUDS, null).toList())
        assertEquals(listOf<Byte>(3), OlderBuds.equalizerPayload(BudsModel.BUDS_2_PRO, EqPreset.DYNAMIC).toList())
        assertEquals(listOf<Byte>(0), OlderBuds.equalizerPayload(BudsModel.BUDS_LIVE, null).toList())
    }

    @Test
    fun modelsAreFoundByName() {
        val names = mapOf(
            "Galaxy Buds (A1B2)" to BudsModel.BUDS, "Galaxy Buds" to BudsModel.BUDS, "Galaxy Buds+ (A1B2)" to BudsModel.BUDS_PLUS,
            "Galaxy Buds Live (A1B2)" to BudsModel.BUDS_LIVE, "Galaxy Buds Pro (A1B2)" to BudsModel.BUDS_PRO,
            "Galaxy Buds2 (A1B2)" to BudsModel.BUDS_2, "Galaxy Buds2 Pro (A1B2)" to BudsModel.BUDS_2_PRO, "Galaxy Buds FE" to BudsModel.BUDS_FE,
            "Galaxy Buds3" to BudsModel.BUDS_3, "Galaxy Buds3 Pro" to BudsModel.BUDS_3_PRO, "Galaxy Buds3 FE" to BudsModel.BUDS_3_FE,
            "Galaxy Buds4" to BudsModel.BUDS_4, "Galaxy Buds4 Pro" to BudsModel.BUDS_4_PRO,
            "Galaxy Buds Core (A1B2)" to BudsModel.BUDS_CORE, "Galaxy Buds On (A1B2)" to BudsModel.BUDS_ON, "Galaxy Buds Next" to BudsModel.UNKNOWN, "My earbuds" to BudsModel.UNKNOWN, "" to BudsModel.UNKNOWN,
        )
        assertEquals(names, names.mapValues { BudsModel.fromName(it.key) })
        assertEquals("every model has a name", BudsModel.entries.filter { it.brand == BudsBrand.SAMSUNG }.toSet(), names.values.toSet())
    }

    @Test
    fun renamedPairsConnectByTheServiceTheyOffer() {
        val original = UUID.fromString("00001102-0000-1000-8000-00805f9b34fd")
        val serial = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        val modern = UUID.fromString("2e73a4ad-332d-41fc-90e2-16bef06523f2")
        assertEquals(BudsWire.ORIGINAL, BudsWire.of(BudsModel.UNKNOWN, listOf(original)))
        assertEquals(BudsWire.STANDARD, BudsWire.of(BudsModel.UNKNOWN, listOf(serial)))
        assertEquals(BudsWire.MODERN, BudsWire.of(BudsModel.UNKNOWN, listOf(serial, modern)))
        assertEquals(BudsWire.MODERN, BudsWire.of(BudsModel.UNKNOWN, emptyList()))
        assertEquals(BudsWire.MODERN, BudsWire.of(BudsModel.BUDS_2_PRO, listOf(serial)))
        assertEquals(BudsWire.STANDARD, BudsWire.of(BudsModel.BUDS_LIVE, emptyList()))
    }

    @Test
    fun noiseButtonsSwitchAmbientOnPairsWithoutNoiseCancelling() {
        assertEquals(NoiseControlMode.TRANSPARENT, BudsModel.BUDS_PLUS.ambientToggle(NoiseControlMode.OFF))
        assertEquals(NoiseControlMode.TRANSPARENT, BudsModel.BUDS.ambientToggle(null))
        assertEquals(NoiseControlMode.OFF, BudsModel.BUDS.ambientToggle(NoiseControlMode.TRANSPARENT))
        assertNull(BudsModel.BUDS_LIVE.ambientToggle(NoiseControlMode.OFF))
        assertNull(BudsModel.BUDS_2_PRO.ambientToggle(NoiseControlMode.OFF))
    }
}
