package com.benegedeniz.budsdynamiceq.bluetooth.soundcore

import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.os.ParcelUuid
import com.benegedeniz.budsdynamiceq.bluetooth.BudsController
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel
import com.benegedeniz.budsdynamiceq.bluetooth.BudsWire
import com.benegedeniz.budsdynamiceq.bluetooth.FakeLink
import com.benegedeniz.budsdynamiceq.bluetooth.ReconnectPolicy
import com.benegedeniz.budsdynamiceq.bluetooth.SppPacketEncoder
import com.benegedeniz.budsdynamiceq.bluetooth.soundcore.Recordings.bytes
import com.benegedeniz.budsdynamiceq.data.model.EqPreset
import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode
import com.benegedeniz.budsdynamiceq.data.repository.DeviceStateRepository
import com.benegedeniz.budsdynamiceq.data.repository.SettingsRepository
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SoundcoreSessionTest {
    private val service = UUID.fromString("0cf12d31-fac3-4553-bd80-d6832e7b3947")
    private val context: Context = RuntimeEnvironment.getApplication()
    private val state = DeviceStateRepository()
    private val settings = SettingsRepository(context)
    private val links = CopyOnWriteArrayList<FakeLink>()
    private val opened = CopyOnWriteArrayList<UUID>()
    private var next: () -> FakeLink = { FakeLink() }
    private val controller = BudsController(
        context, state, settings, { _, uuid -> opened += uuid; next().also { links += it } }, retryDelayMs = 20, soundcoreWaitMs = WAIT_MS,
    )
    private val device = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("A4:C1:38:4E:09:D3")

    private fun until(what: String, timeout: Long = 5000, met: () -> Boolean) {
        val end = System.currentTimeMillis() + timeout
        while (!met()) {
            assertTrue("never happened: $what", System.currentTimeMillis() < end)
            Thread.sleep(5)
        }
    }

    /** Long enough for three silent tries and the writes after them. */
    private fun settle() = Thread.sleep(WAIT_MS * 6 + 240)

    private fun answering(state: ByteArray) =
        FakeLink(answers = mapOf(0x0101 to state, 0x0681 to byteArrayOf(), 0x0283 to byteArrayOf(), 0x0387 to byteArrayOf()))

    private fun connect(body: ByteArray, name: String = "soundcore", link: FakeLink = answering(body)): FakeLink {
        next = { link }
        start(name)
        until("the state") { controller.soundcoreStatus.value != null }
        return link
    }

    private fun start(name: String = "soundcore", services: Array<ParcelUuid> = arrayOf(ParcelUuid(service))) {
        shadowOf(device).setName(name)
        shadowOf(device).setUuids(services)
        controller.connect(device)
    }

    private fun FakeLink.controls() = commands().filter { it.first != 0x0101 }

    @After fun end() = controller.disconnect()

    @Test
    fun connectsAndShowsTheBattery() {
        connect(Recordings.P30I)
        assertTrue(state.isConnected.value)
        assertEquals(service, opened.single())
        until("the model") { controller.effectiveModel.value == BudsModel.SOUNDCORE_P30I }
        assertEquals(50 to 60, state.batteryL.value to state.batteryR.value)
        assertEquals(NoiseControlMode.NOISE_CANCELLATION, state.activeNoiseControl.value)
        assertEquals("remembered for next time", BudsModel.SOUNDCORE_P30I, settings.getDetectedModel(device.address))
        assertEquals(Recordings.P30I.toList(), controller.lastSoundcoreState!!.toList())
    }

    @Test
    fun noSamsungBytesEverReachIt() {
        settings.saveDetectedModel(device.address, BudsModel.BUDS_2)
        settings.saveModelOverride(device.address, BudsModel.BUDS_2_PRO)
        val link = connect(Recordings.P30I, name = "Galaxy Buds2")
        controller.setModelOverride(BudsModel.BUDS_2_PRO)
        until("the model") { controller.effectiveModel.value == BudsModel.SOUNDCORE_P30I }
        with(controller) {
            startFitTest(); stopFitTest(); startFindMyEarbuds(true); muteEarbud(true, false); stopFindMyEarbuds()
            setConversationDetection(true); setOneEarbudNoiseControl(true); setUseAmbientSoundDuringCalls(true); setInEarDetectionForCalls(false)
            setDoubleTapEdgeEnabled(true); setAmbientSoundVolume(1); setAncLevel(1); setStereoBalance(10)
            setCustomEqBands(EqPreset.CUSTOM_1, List(9) { 3 }); sendEqualizer(EqPreset.CUSTOM_1, chosen = true); sendEqualizer(EqPreset.ROCK)
            sendEqualizer(null); sendNoiseControl(NoiseControlMode.ADAPTIVE); toggleNoiseControl()
            startSpatialSensor(); kickstartSpatialSensor(); stopSpatialSensor()
        }
        Thread.sleep(2500) // The sensor commands come up to two seconds later.
        assertEquals(setOf(0x0101, 0x0283, 0x0681), link.commands().map { it.first }.toSet())
    }

    @Test
    fun whatIsAskedTooEarlyWaits() {
        val link = FakeLink(answers = mapOf(0x0681 to byteArrayOf()))
        next = { link }
        start("renamed")
        until("connected") { state.isConnected.value }
        controller.sendNoiseControl(NoiseControlMode.OFF)
        controller.sendNoiseControl(NoiseControlMode.TRANSPARENT)
        Thread.sleep(30)
        assertEquals(emptyList<Any>(), link.controls())
        link.answers += 0x0101 to Recordings.P30I
        until("the mode is sent") { link.controls().isNotEmpty() }
        settle()
        // A busy computer can answer late, and then the same command is rightly sent once more.
        assertEquals(listOf(0x0681 to bytes("01 55 01 00 01 ff 01").toList()), link.controls().distinct())
        assertEquals(NoiseControlMode.TRANSPARENT, state.activeNoiseControl.value)
    }

    private val ldac get() = controller.soundcoreStatus.value?.ldac

    @Test
    fun switchesLdac() {
        val link = connect(Recordings.LIBERTY_5)
        link.answers += 0x01FF to byteArrayOf()
        controller.setLdac(true)
        until("on") { link.controls().size == 1 }
        assertEquals(listOf(0x01FF to listOf<Byte>(1)), link.controls())
        settle()
        assertEquals(true, ldac)
        controller.setLdac(true)
        controller.setLdac(false)
        until("off") { link.controls().size == 2 }
        assertEquals(0x01FF to listOf<Byte>(0), link.controls().last())
        settle()
        link.say(0x017F, 1)
        until("changed from another app") { ldac == true }
    }

    @Test
    fun ldacGoesBackWhenNothingAnswers() {
        connect(Recordings.LIBERTY_5)
        controller.setLdac(true)
        until("shown at once") { ldac == true }
        until("taken back") { ldac == false }
    }

    @Test
    fun ldacIsNotSentToPairsWithoutIt() {
        val link = connect(Recordings.LIBERTY_4_NC)
        controller.setLdac(true)
        settle()
        assertEquals(emptyList<Any>(), link.controls())
    }

    @Test
    fun aRuleLeavesHearIdAlone() {
        val link = connect(Recordings.LIBERTY_4_NC)
        controller.sendEqualizer(EqPreset.ROCK)
        settle()
        assertEquals(emptyList<Any>(), link.controls())
        controller.sendEqualizer(EqPreset.ROCK, chosen = true)
        controller.sendEqualizer(EqPreset.ROCK) // The rules notice the new choice and pass it on once more.
        until("Rock") { link.controls().size == 1 && controller.soundcoreStatus.value?.isHearIdOn == false }
        settle()
        assertEquals(listOf(0x0387), link.controls().map { it.first })
        controller.sendEqualizer(EqPreset.JAZZ)
        until("Jazz") { link.controls().size == 2 }
        assertEquals(listOf(17, 11), link.controls().map { it.second[0].toInt() })
    }

    @Test
    fun theRulesRunningFirstDoNotSwallowAChoice() {
        val link = connect(Recordings.LIBERTY_4_NC)
        controller.sendEqualizer(EqPreset.ROCK)
        controller.sendEqualizer(EqPreset.ROCK, chosen = true)
        until("Rock") { link.controls().size == 1 }
    }

    @Test
    fun asksAgainAndThenGivesUp() {
        val link = connect(Recordings.P30I, link = FakeLink(answers = mapOf(0x0101 to Recordings.P30I)))
        controller.sendNoiseControl(NoiseControlMode.OFF)
        assertEquals("shown at once", NoiseControlMode.OFF, state.activeNoiseControl.value)
        until("shown as it is") { state.activeNoiseControl.value == NoiseControlMode.NOISE_CANCELLATION }
        settle()
        assertEquals(List(3) { 0x0681 to bytes("02 55 02 00 01 ff 01").toList() }, link.controls())
        assertTrue("one silent command does not end the connection", state.isConnected.value)
    }

    @Test
    fun changesOnTheEarbudsShow() {
        val link = connect(Recordings.P30I)
        link.say(0x0601, 1, 0x55, 1, 0, 1, 0xFF, 1)
        until("transparent") { state.activeNoiseControl.value == NoiseControlMode.TRANSPARENT }
        controller.sendNoiseControl(NoiseControlMode.TRANSPARENT)
        settle()
        assertEquals("already so", emptyList<Any>(), link.controls())
        link.say(0x0104, 1, 0)
        until("left charges") { state.chargingL.value && !state.chargingR.value }
    }

    @Test
    fun aMissingEarbudShowsNothing() {
        val link = connect(Recordings.P20I)
        link.say(0x0103, 255, 4)
        until("left is gone") { state.batteryL.value == -1 && state.batteryR.value == 80 }
        link.say(0x0103, 0, 4)
        until("left is nearly empty") { state.batteryL.value == 1 }
    }

    @Test
    fun anUnknownModelGetsNothingButTheStateRequest() {
        for (body in listOf(Recordings.SPACE_A40, Recordings.LIBERTY_5_PRO)) {
            links.clear()
            val link = connect(body, name = "soundcore Liberty 5")
            assertEquals(BudsModel.SOUNDCORE_OTHER, controller.soundcoreStatus.value!!.model)
            controller.sendNoiseControl(NoiseControlMode.TRANSPARENT)
            controller.sendEqualizer(EqPreset.ROCK, chosen = true)
            link.say(0x0103, 3, 3)
            link.say(0x0601, 1, 2, 3)
            settle()
            assertEquals(setOf(0x0101), link.commands().map { it.first }.toSet())
            assertEquals(-1, state.batteryL.value)
            assertNull(state.activeNoiseControl.value)
            assertTrue(state.isConnected.value)
            controller.disconnect()
            until("closed") { controller.soundcoreStatus.value == null }
        }
    }

    @Test
    fun samsungPresetsAreIgnored() {
        val link = connect(Recordings.P20I)
        controller.sendEqualizer(EqPreset.SOFT, chosen = true)
        controller.sendNoiseControl(NoiseControlMode.TRANSPARENT)
        settle()
        assertEquals(emptyList<Any>(), link.controls())
        assertNull(state.activeNoiseControl.value)
    }

    @Test
    fun silentEarbudsDoNotLookConnectedForever() {
        next = { FakeLink() }
        start()
        until("gave up", timeout = 10_000) { !state.isConnected.value && !state.isConnecting.value }
        assertEquals(1 + ReconnectPolicy.MAX_QUICK_DROPS, links.size)
        for (link in links) assertEquals(List(3) { 0x0101 }, link.commands().map { it.first })
        assertTrue("the app says why", state.isDropping.value)
    }

    @Test
    fun liberty5CountsFromZero() {
        val link = connect(Recordings.LIBERTY_5)
        assertEquals(30, state.batteryCase.value)
        link.say(0x0103, 9, 0)
        until("both") { state.batteryL.value == 100 && state.batteryR.value == 10 }
    }

    @Test
    fun comesBackAfterADrop() {
        next = { answering(Recordings.P30I) }
        start()
        until("connected") { controller.soundcoreStatus.value != null }
        links[0].hangUp()
        until("a second link") { links.size == 2 && controller.soundcoreStatus.value != null && state.batteryL.value == 50 }
        assertEquals(0x0101, links[1].commands().first().first)
        assertFalse(links[1].isClosed)
    }

    @Test
    fun aLateAnswerIsNotTakenForTheNextPair() {
        next = { FakeLink().apply { lastWords = soundcore(0x0101, Recordings.P30I) } }
        start()
        until("connected") { state.isConnected.value }
        val buds = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("A4:C1:38:4E:09:D4")
        shadowOf(buds).setName("Galaxy Buds2 Pro")
        next = { FakeLink() }
        controller.connect(buds)
        until("connected to the next pair") { links.size == 2 && state.isConnected.value }
        assertEquals(BudsModel.BUDS_2_PRO, settings.getDetectedModel(buds.address))
        assertEquals(BudsModel.BUDS_2_PRO, state.connectedModel.value)
    }

    @Test
    fun aLateGalaxyAnswerIsNotTakenForTheNextPair() {
        val version = ByteArray(22).also { "R510".toByteArray().copyInto(it, 2) }
        next = { FakeLink().apply { lastWords = SppPacketEncoder.buildPacket(0x26, version, BudsWire.MODERN) } }
        start("Galaxy Buds2 Pro", emptyArray())
        until("connected") { state.isConnected.value }
        val buds = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("A4:C1:38:4E:09:D4")
        shadowOf(buds).setName("Galaxy Buds FE")
        next = { FakeLink() }
        controller.connect(buds)
        until("connected to the next pair") { links.size == 2 && state.isConnected.value }
        assertEquals(BudsModel.BUDS_FE, settings.getDetectedModel(buds.address))
        assertEquals(BudsModel.BUDS_FE, state.connectedModel.value)
    }

    @Test
    fun galaxyBudsAreStillSpokenToInTheirLanguage() {
        val link = connect(Recordings.P30I)
        val buds = BluetoothAdapter.getDefaultAdapter().getRemoteDevice("A4:C1:38:4E:09:D4")
        shadowOf(buds).setName("Galaxy Buds2 Pro")
        next = { FakeLink() }
        controller.connect(buds)
        until("connected") { links.size == 2 && state.isConnected.value }
        until("the model") { controller.effectiveModel.value == BudsModel.BUDS_2_PRO && controller.soundcoreStatus.value == null }
        assertTrue(link.isClosed)
        controller.sendEqualizer(EqPreset.ROCK)
        controller.sendEqualizer(EqPreset.SOFT)
        until("Samsung's preset") { links[1].sent(com.benegedeniz.budsdynamiceq.bluetooth.SppPacketEncoder.MSG_ID_EQUALIZER) }
        Thread.sleep(300)
        val presets = links[1].messages().filter { it.first == com.benegedeniz.budsdynamiceq.bluetooth.SppPacketEncoder.MSG_ID_EQUALIZER }
        assertEquals("Rock is not one of theirs", listOf(listOf<Byte>(2)), presets.map { it.second.toList() })
    }

    private val isHearIdOn get() = controller.soundcoreStatus.value?.isHearIdOn

    /** The Liberty 5 recording, which was made with HearID on. */
    private fun hearing(on: Boolean = true, body: ByteArray = Recordings.LIBERTY_5) = body.copyOf().also { it[61] = if (on) 1 else 0 }

    @Test
    fun switchesHearId() {
        val link = connect(hearing(on = false))
        link.answers += 0x0101 to hearing()
        controller.setHearId(true)
        until("on") { link.controls().size == 1 && isHearIdOn == true }
        settle()
        assertEquals("the earbuds say so too", true, isHearIdOn)
        assertEquals("asked again to be sure", 2, link.commands().count { it.first == 0x0101 })
        controller.sendEqualizer(EqPreset.ROCK) // The next song's rule.
        settle()
        assertEquals("a rule leaves it on", 1, link.controls().size)
        link.answers += 0x0101 to hearing(on = false)
        controller.setHearId(false)
        until("off") { link.controls().size == 2 }
        settle()
        assertEquals(false, isHearIdOn)
        assertEquals(listOf<Byte>(1, 0), link.controls().map { it.second[26] })
        controller.sendEqualizer(EqPreset.ROCK)
        until("the rules work again") { link.controls().size == 3 }
    }

    @Test
    fun hearIdGoesBackWhenTheEarbudsDoNotTakeIt() {
        val link = connect(hearing(on = false)) // It answers, but its state keeps saying off.
        controller.setHearId(true)
        until("shown at once") { isHearIdOn == true }
        until("taken back") { link.controls().size == 1 && isHearIdOn == false }
    }

    @Test
    fun hearIdGoesBackWhenNothingAnswers() {
        connect(hearing(on = false), link = FakeLink(answers = mapOf(0x0101 to hearing(on = false))))
        controller.setHearId(true)
        until("shown at once") { isHearIdOn == true }
        until("taken back") { isHearIdOn == false }
    }

    @Test
    fun theLastChoiceBetweenHearIdAndAPresetWins() {
        val link = connect(hearing())
        controller.setHearId(false)
        controller.sendEqualizer(EqPreset.ROCK, chosen = true)
        controller.setHearId(true)
        settle()
        assertEquals(true, isHearIdOn)
        assertTrue("nothing left it off", link.controls().lastOrNull()?.second?.get(26) != 0.toByte())
        link.answers += 0x0101 to hearing(on = false)
        controller.setHearId(true)
        controller.sendEqualizer(EqPreset.JAZZ, chosen = true)
        until("Jazz") { link.controls().lastOrNull()?.second?.get(0) == 11.toByte() }
        settle()
        assertEquals(false, isHearIdOn)
        assertEquals(11.toByte(), link.controls().last().second[0])
    }

    @Test
    fun aLostProfileComesBackFromTheCopy() {
        val first = connect(Recordings.LIBERTY_5)
        controller.setHearId(true)
        until("on") { first.controls().size == 1 }
        val profile = first.controls().single().second.subList(27, 72)
        controller.disconnect()
        until("gone") { controller.soundcoreStatus.value == null }
        val link = connect(Recordings.LIBERTY_5.copyOf().also { it.fill(-1, 62, 107) })
        assertEquals(HearIdState.READY, controller.soundcoreStatus.value!!.hearIdState)
        controller.setHearId(true)
        until("sent again") { link.controls().size == 1 }
        assertEquals(profile, link.controls().single().second.subList(27, 72))
    }

    @Test
    fun hearIdIsNotSentToPairsItIsUntriedOn() {
        val link = connect(Recordings.LIBERTY_4_NC)
        controller.setHearId(false)
        settle()
        assertEquals(emptyList<Any>(), link.controls())
    }

    private val mine = EarCurves(List(8) { 30 }, List(8) { -30 })
    private val profile get() = controller.soundcoreStatus.value!!.hearIdProfile!!
    private val isRefused get() = controller.soundcoreStatus.value!!.isHearIdRefused

    /** Earbuds that keep what they are sent, as the state after it shows. */
    private fun keeping(link: FakeLink, body: ByteArray, curves: EarCurves?) {
        val kept = SoundcoreStatus.read(body)!!.hearIdWith(curves)!!
        link.answers += 0x0101 to body.copyOf().also { kept.copyInto(it, 61) }
    }

    @Test
    fun changesTheProfile() {
        val link = connect(hearing())
        keeping(link, hearing(), mine)
        controller.setHearIdCurves(mine)
        until("shown at once") { profile.isYours && profile.yours == mine }
        assertEquals("on the phone before it is sent", mine, controller.soundcoreStatus.value!!.copy(hearId = settings.getHearIdCopy(device.address)).hearIdProfile!!.yours)
        until("sent") { link.controls().size == 1 }
        settle()
        assertTrue(profile.isYours && !isRefused)
        assertEquals(1, link.controls().single().second[26].toInt())
        assertEquals("the test's result", hearing().toList().subList(62, 82), link.controls().single().second.subList(27, 47))
        keeping(link, hearing(), null)
        controller.setHearIdCurves(null)
        until("the original again") { link.controls().size == 2 }
        settle()
        assertFalse(profile.isYours)
        assertEquals("nothing new", 2, link.controls().size)
    }

    @Test
    fun theLatestChangeWins() {
        val link = connect(hearing())
        val last = EarCurves(List(8) { 5 }, List(8) { 10 })
        keeping(link, hearing(), last)
        controller.setHearIdCurves(mine)
        until("the first one") { link.controls().size == 1 }
        controller.setHearIdCurves(EarCurves(List(8) { 20 }, List(8) { 20 }))
        controller.setHearIdCurves(last)
        settle()
        assertEquals(last, profile.yours)
        assertEquals(listOf(150, 125), link.controls().map { it.second[52].toInt() and 0xFF })
        assertFalse(isRefused)
    }

    @Test
    fun aChangeTheEarbudsDoNotKeepIsTakenBack() {
        val link = connect(hearing())
        controller.setHearIdCurves(mine)
        until("taken back") { link.controls().size == 1 && !profile.isYours }
        assertTrue("and the page says so", isRefused)
        keeping(link, hearing(), mine)
        controller.setHearIdCurves(mine)
        until("tried again") { !isRefused }
        settle()
        assertTrue(profile.isYours && !isRefused)
    }

    @Test
    fun aChangeNobodyAnswersIsTakenBack() {
        connect(hearing(), link = FakeLink(answers = mapOf(0x0101 to hearing())))
        controller.setHearIdCurves(mine)
        until("shown at once") { profile.isYours }
        until("taken back") { !profile.isYours && isRefused }
    }

    @Test
    fun switchingOffKeepsAFreshChange() {
        val link = connect(hearing())
        controller.setHearIdCurves(mine)
        controller.setHearId(false)
        // The change may already have gone out by itself, and then switching off follows it.
        until("switched off") { link.controls().lastOrNull()?.second?.get(26) == 0.toByte() }
        val body = link.controls().last().second
        assertEquals(listOf<Byte>(0, 1), listOf(body[26], body[51]))
        assertEquals(List(8) { 150.toByte() }, body.subList(52, 60))
    }

    @Test
    fun changesNeedHearIdOn() {
        val link = connect(hearing(on = false))
        controller.setHearIdCurves(mine)
        assertFalse(profile.isYours)
        settle()
        assertEquals(emptyList<Any>(), link.controls())
    }

    private val even = EarCurves(List(8) { 0 }, List(8) { 0 })
    private val waits get() = controller.soundcoreStatus.value!!.isHearIdWaiting

    /** Earbuds that keep whatever they are sent. */
    private fun followed(link: FakeLink, body: ByteArray) = kotlin.concurrent.thread(isDaemon = true) {
        while (!link.isClosed) {
            link.controls().lastOrNull { it.first == 0x0387 }?.second?.let { sent ->
                link.answers += 0x0101 to body.copyOf().also {
                    it[61] = sent[26]
                    sent.subList(27, 72).toByteArray().copyInto(it, 62)
                }
            }
            Thread.sleep(2)
        }
    }

    /** Earbuds with HearID off and a version of the owner's own. */
    private fun owned() = hearing(on = false).also { SoundcoreStatus.read(it)!!.hearIdWith(mine)!!.copyInto(it, 61) }

    @Test
    fun aTestThatIsLeftBringsEverythingBack() {
        val before = owned()
        val link = connect(before)
        followed(link, before)
        controller.startHearingTest()
        until("even sound") { isHearIdOn == true && profile.isYours && profile.yours == even && !waits }
        assertFalse(isRefused)
        controller.tryHearing(EarCurves(List(8) { 20 }, List(8) { 20 }))
        until("tried") { profile.yours.left[0] == 20 && !waits }
        controller.tryHearing(null)
        until("as before") { isHearIdOn == false && profile.yours == mine && !waits }
        controller.tryHearing(even)
        controller.finishHearingTest(keep = false)
        // What is shown looks the same before and after this step, so the end of the test is what tells them apart.
        until("back for good") { !settings.isHearingTestOpen(device.address) && isHearIdOn == false && profile.yours == mine && !waits }
        assertEquals("what the earbuds got last", before.toList().subList(61, 107), link.controls().last().second.subList(26, 72))
    }

    @Test
    fun aKeptResultStays() {
        val link = connect(owned())
        followed(link, owned())
        controller.startHearingTest()
        controller.tryHearing(even)
        until("tried") { profile.yours == even && !waits }
        controller.finishHearingTest(keep = true)
        settle()
        assertTrue(isHearIdOn == true && profile.yours == even)
        assertFalse(settings.isHearingTestOpen(device.address))
        assertEquals(even, controller.soundcoreStatus.value!!.copy(hearId = settings.getHearIdCopy(device.address)).hearIdProfile!!.yours)
    }

    @Test
    fun aTestCutOffIsUndoneAtTheNextConnection() {
        followed(connect(owned()), owned())
        controller.startHearingTest()
        until("even sound") { profile.yours == even && !waits }
        val left = owned().also { body -> controller.soundcoreStatus.value!!.hearId!!.copyInto(body, 61) }
        controller.disconnect()
        until("gone") { controller.soundcoreStatus.value == null }
        val link = connect(left)
        followed(link, left)
        until("as before") { controller.soundcoreStatus.value?.isHearIdOn == false && profile.yours == mine && !waits }
        assertFalse(settings.isHearingTestOpen(device.address))
    }

    @Test
    fun aNewSoundcoreTestIsNotUndone() {
        followed(connect(owned()), owned())
        controller.startHearingTest()
        until("even sound") { profile.yours == even && !waits }
        controller.disconnect()
        until("gone") { controller.soundcoreStatus.value == null }
        val link = connect(hearing().also { it.fill(100, 62, 70) })
        settle()
        assertEquals(emptyList<Any>(), link.controls())
        assertFalse(settings.isHearingTestOpen(device.address))
    }

    @Test
    fun noTestWithoutAProfile() {
        val link = connect(hearing().also { it.fill(-1, 62, 107) })
        controller.startHearingTest()
        controller.finishHearingTest(keep = false)
        settle()
        assertEquals(emptyList<Any>(), link.controls())
    }

    private companion object {
        /** Long enough that a busy computer is not taken for silent earbuds, which would be asked again. */
        const val WAIT_MS = 200L
    }
}
