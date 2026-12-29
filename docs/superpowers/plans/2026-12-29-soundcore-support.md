# Soundcore Support Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Budzy connects to four Anker Soundcore pairs and controls battery, noise modes and equalizer, without changing anything for Galaxy Buds.

**Architecture:** A small Kotlin port of the parts of OpenSCQ30 we need, in its own package `bluetooth/soundcore`. `BudsController` keeps the connection and reconnecting, and hands a Soundcore link to a `SoundcoreSession`. One guard stops every Samsung message while a Soundcore pair is connected.

**Tech Stack:** Kotlin, Compose Material 3 Expressive, Robolectric. No new dependency and no Rust library.

**Spec:** the approved request ("plan Soundcore support using OpenSCQ30, without changing the app yet") plus the "Protocol facts" section below, read from OpenSCQ30 commit `b9d2bab0ce94dfd4cfe24ecded80b8c50150f817` (GPL-3.0, same licence as Budzy).

## Status

Ready to build, parked on 29 December 2026 while the work stays on Galaxy Buds. When it starts: file positions below are for commit `b282435`, so find moved code by name; and compare OpenSCQ30's `a3947`, `a3949`, `a3957`, `a3959` and `common` folders with commit `b9d2bab` for newer fixes.

## The first four models

| Code | Sold as | Battery | Noise modes | Equalizer | Recorded replies, from how many pairs |
|---|---|---|---|---|---|
| A3949 | P20i, P25i, R50i | yes, steps of 20% | none on the earbuds | 22 presets | 4, from 3 pairs |
| A3959 | P30i, R50i NC | yes, steps of 10% | off, ANC, transparent | 22 presets | 4, from 2 pairs |
| A3947 | Liberty 4 NC | yes plus case, steps of 20% | off, ANC, transparent | 22 presets | 6, from 4 pairs |
| A3957 | Liberty 5 | yes plus case, steps of 10% | off, ANC, transparent | 22 presets | 1, from 1 pair |

Next batch, same shape: Space A40 (A3936) and P40i (A3955). **Liberty 5 Pro is not Liberty 5:** its owner reports the same A3957 code, but it answers in a different format that OpenSCQ30 cannot read yet either (its issue 377). It counts as an unknown model here. Headphones such as the Q30 have one battery and one shape, so they need their own Home layout and a separate plan.

**Not in this version:** custom equalizer bands (Soundcore has 8 bands in 0.1 dB steps, Budzy's editor has Samsung's 9), touch controls, ANC strength, gaming mode, LDAC, two-device connection, wear detection, find my earbuds, head gestures.

## Global Constraints

- Work on branch `soundcore`, cut from `home-redesign`. Never `git add -A` (the untracked `site/` folder stays out). Do not push without the user's go-ahead.
- minSdk 29. All three flavors (playstore, github, fdroid) must compile.
- Every new text exists in English, Turkish, Azerbaijani and Russian. Plain words, no em or en dashes.
- Galaxy Buds behaviour is unchanged: all 167 existing tests keep passing, unedited except where a task names one.
- New models are labelled untested until someone with a real pair confirms.
- `BudsModel` and `EqPreset` names are saved in settings: only append entries, never rename or reorder.
- Commit trailer: `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.
- Single test: `./gradlew :app:testGithubDebugUnitTest --tests "*NAME*"`. PASS means `BUILD SUCCESSFUL`.

## Protocol facts

- **Service:** the first offered UUID equal to `0cf12d31-fac3-4553-bd80-d6832e700000` under mask `ffffffff-ffff-ffff-ffff-fffffff00000`, otherwise `00001101-0000-1000-8000-00805f9b34fb`.
- **Message:** 5 marker bytes, 2 command bytes, total length as 2 bytes little endian, body, checksum. Marker to the earbuds `08 ee 00 00 00`, from them `09 ff 00 00 01`. Checksum is the sum of all bytes before it, modulo 256. Length counts everything including the checksum.
- **Answers:** each command is answered with the same command bytes. Without an answer, send again after 500, 1000 and 1500 ms, then give up.
- **Commands to send:** state `0101`, noise `0681`, equalizer `0283` (A3949, A3959) or `0387` (A3947, A3957).
- **Messages they send by themselves:** battery `0103` (left, right, maybe two more), charging `0104` (left, right), noise `0601` (the noise bytes).
- **State body, byte positions, checked against every recording:**

| What | A3949 (88 bytes) | A3959 (91) | A3947 (159) | A3957 (154) |
|---|---|---|---|---|
| Battery left, right | 2, 3 | 2, 3 | 2, 3 | 2, 3 |
| Charging left, right (only 1 means charging) | 4, 5 | 4, 5 | 4, 5 | 4, 5 |
| Serial, 16 letters, starts with the model code | 16..31 | 16..31 | 16..31 | 16..31 |
| HearID block, 48 bytes | none | none | 60..107 | 61..108 |
| Noise bytes | none | 64..70 | 126..132 | 119..125 |
| Case battery | none | none | 139 | 37 |

- Battery 255 means that earbud is not there. Full is 5 on A3949 and A3947 and 10 on A3959. A3957 counts from 0 to 9, so add 1 first: 8 means 90%. The same holds for its case and for `0103`.
- **Noise bytes:** the first is 0 ANC, 1 transparent, 2 off. On A3959 the third repeats the first. Everything else is the owner's own setting and goes back unchanged.
- **Equalizer body, `0283`:** preset number (2 bytes, little endian), 8 bands, `120`, `0`, then the 8 bands after DRC, `120`, `0`. A band byte is tenths of a dB plus 120.
- **HearID block:** on or off (1), curve (20), time (4), type (1), custom curve (20), music type (2). On A3947 the last byte is unknown, so the music type is byte 46 and then 0.
- **Equalizer body, `0387`:** preset number, music type (2), the 10 band bytes twice, `0 0`, `0` (HearID off), HearID bytes 1..45, then the closing part. A3947 closes with the 10 DRC bytes twice and `0`, 93 bytes in all. A3957 closes with the plain band bytes twice, a `0` after every byte, then `0 0`, 114 bytes in all, and uses no DRC.
- **DRC** is `apply_drc` in OpenSCQ30's `common/structures/volume_adjustments.rs`: an 8 by 8 table with two special cases, rounded half away from zero. OpenSCQ30 notes a few results are 1 off from Anker's app (0.1 dB, not audible). We copy it as it is.
- **Silence:** a link can open and never answer (OpenSCQ30 issue 433, a Liberty 4 NC on Linux; the reply there says Android works).
- **Preset bands** are `common_settings_type_2()` in `common/modules/equalizer.rs`, numbers 0 to 21. A Liberty 4 NC set to Rock in Anker's app reports `17 0 150 140 110 110 130 150 160 170 120 0`, exactly our bytes.

## Review Focus

1. **Someone uses HearID and a Budzy rule matches a song:** the rule must not switch HearID off. Only a tap on a preset in the equalizer may. Test in Task 5.
2. **A Soundcore pair with a Samsung-looking state** (renamed "Galaxy Buds2", or a wrong model picked by hand): no Samsung message may reach it. Test in Task 5.
3. **Budzy sends a default mode the moment the link opens, before the first state arrives:** it waits and goes out after the state, built on the owner's own noise bytes. Test in Task 5.
4. **One earbud is in the case or empty** (battery 255, firmware bytes all zero): the other side still shows, nothing reads "5100%". Test in Task 3.
5. **A Soundcore model we do not know, above all a Liberty 5 Pro:** it is not mistaken for a Liberty 5, stays connected and says so, shows no controls, and gets no commands besides the state request. Its report gives away no Bluetooth address, wherever that sits in the message. Tests in Tasks 3, 5 and 7.

## File map

`A` = `app/src/main/java/com/benegedeniz/budsdynamiceq`, `T` = `app/src/test/java/com/benegedeniz/budsdynamiceq`

| File | Job |
|---|---|
| `A/bluetooth/soundcore/SoundcoreFrames.kt` (new) | Build and split messages |
| `A/bluetooth/soundcore/SoundcoreStatus.kt` (new) | State body to readable values |
| `A/bluetooth/soundcore/SoundcoreCommands.kt` (new) | Noise and equalizer bodies, DRC, preset bands |
| `A/bluetooth/soundcore/SoundcoreSession.kt` (new) | One live connection: ask, wait, repeat, apply |
| `A/bluetooth/BudsBrand.kt` (new) | Samsung or Soundcore, and which service to open |
| `A/bluetooth/BudsModel.kt` | Five new models, four new values |
| `A/bluetooth/BudsController.kt` | Hand over to the session, guard Samsung messages |
| `A/data/model/EqPreset.kt` | 19 new presets and their Soundcore numbers |
| `A/util/SoundcoreReport.kt` (new) | A shareable report without the Bluetooth address |
| `T/bluetooth/soundcore/Recordings.kt` (new) | Replies recorded by OpenSCQ30's users |

---

### Task 1: Messages

**Files:** Create `A/bluetooth/soundcore/SoundcoreFrames.kt`. Test `T/bluetooth/soundcore/SoundcoreFramesTest.kt`.

**Interfaces:**
- Produces: `object SoundcoreFrames { fun build(command: Int, body: ByteArray = byteArrayOf()): ByteArray; fun read(buffer: ByteArray, length: Int, onMessage: (command: Int, body: ByteArray) -> Unit): Int }`. A command is written as `0x0101`. `read` returns the bytes used up, like `SppFrames.read`.

- [ ] **Step 1: Write the failing tests**
  - `buildsTheStateRequest`: `build(0x0101)` equals `08 ee 00 00 00 01 01 0a 00 02`.
  - `readsABatteryMessage`: `09 ff 00 00 01 01 03 0c 00 03 04 20` gives command `0x0103`, body `03 04`, returns 12.
  - `waitsForTheRest`: the same message in two reads gives nothing on the first (returns 0) and one message on the second.
  - `skipsNoiseAndBadChecksums`: `55`, the message with its last byte changed to `21`, then a good one, gives exactly one message.
  - `survivesImpossibleLengths`: a header with length 3, and one with length 65535, are both skipped and the good message after them is still read.
- [ ] **Step 2:** Run `--tests "*SoundcoreFramesTest*"`. Expected: does not compile, `SoundcoreFrames` unresolved.
- [ ] **Step 3: Implement.** Accept lengths 10..1024. On a bad length or checksum move on one byte (OpenSCQ30 throws the whole buffer away; we do not).
- [ ] **Step 4:** Run again. Expected: PASS.
- [ ] **Step 5:** Commit the two files: `Read and write Soundcore messages`.

### Task 2: Models and telling the brands apart

**Files:** Create `A/bluetooth/BudsBrand.kt`. Modify `A/bluetooth/BudsModel.kt`, `A/ui/kit/Shapes.kt:187` (`picture`, null for now), the four `strings.xml`. Test `T/bluetooth/BudsBrandTest.kt`.

**Interfaces:**
- Produces: `enum class BudsBrand { SAMSUNG, SOUNDCORE; companion object { fun of(name: String?, services: Collection<UUID>): BudsBrand; fun soundcoreService(services: Collection<UUID>): UUID } }`
- Produces on `BudsModel`: constructor values `brand: BudsBrand = SAMSUNG`, `soundcoreCode: String? = null`, `supportsFind: Boolean = true`, `reportsWearing: Boolean = true`; entries appended after `UNKNOWN`: `SOUNDCORE_P20I` ("3949"), `SOUNDCORE_P30I` ("3959"), `SOUNDCORE_LIBERTY_4_NC` ("3947"), `SOUNDCORE_LIBERTY_5` ("3957"), `SOUNDCORE_OTHER` (no code); `companion fun fromSoundcoreSerial(serial: String): BudsModel` (16 letters or digits needed; the first four decide, otherwise `SOUNDCORE_OTHER`).

All five: `brand = SOUNDCORE`, `supportsFind = false`, `reportsWearing = false`, every other ability false. `SOUNDCORE_P30I`, `SOUNDCORE_LIBERTY_4_NC` and `SOUNDCORE_LIBERTY_5` turn on `supportsAnc` and `supportsTransparencyNC`. Names: "Soundcore P20i", "Soundcore P30i", "Soundcore Liberty 4 NC", "Soundcore Liberty 5", "Soundcore earbuds".

- [ ] **Step 1: Write the failing tests**
  - `theServiceGivesSoundcoreAway`: `of("My buds", [0cf12d31-fac3-4553-bd80-d6832e7b3947])` is `SOUNDCORE`, and `soundcoreService` returns that UUID.
  - `aRenamedSoundcoreIsStillOne`: `of("Galaxy Buds2", [same UUID])` is `SOUNDCORE`.
  - `budsPlusStayWithSamsung`: `of("Galaxy Buds+", [00001101-...])` and `of(null, [])` are `SAMSUNG`.
  - `theNameHelpsBeforeServicesAreKnown`: `of("soundcore P30i", [])` is `SOUNDCORE` with service `00001101-...`.
  - `namesMapToModels`: `fromName` gives "soundcore P20i", "soundcore P25i", "soundcore R50i" to `SOUNDCORE_P20I`; "soundcore P30i", "soundcore R50i NC" to `SOUNDCORE_P30I`; "soundcore Liberty 4 NC" to `SOUNDCORE_LIBERTY_4_NC`; "soundcore Liberty 5" to `SOUNDCORE_LIBERTY_5`; "soundcore Liberty 5 Pro", "soundcore Liberty 5 Pro Max", "soundcore Liberty 4" and "soundcore Space A40" to `SOUNDCORE_OTHER`; "Galaxy Buds2 Pro" still to `BUDS_2_PRO`.
  - `serialsDecide`: `3949ABCDEFABCDEF` gives `SOUNDCORE_P20I`, `3957ABCDEFABCDEF` gives `SOUNDCORE_LIBERTY_5`, `3936abcdefabcdef` and an empty text give `SOUNDCORE_OTHER`.
- [ ] **Step 2:** Run `--tests "*BudsBrandTest*"`. Expected: does not compile.
- [ ] **Step 3: Implement.** Check "R50i NC" before "R50i", and "Liberty 5 Pro" before "Liberty 5". `MODELS_IN_ORDER` stays as it is until Task 8 adds pictures.
- [ ] **Step 4:** Run `--tests "*BudsBrandTest*" --tests "*OlderBudsTest*" --tests "*HomeRenderModelsTest*"`. Expected: PASS.
- [ ] **Step 5:** Commit: `Know the first Soundcore models`.

### Task 3: Reading the state

**Files:** Create `A/bluetooth/soundcore/SoundcoreStatus.kt`, `T/bluetooth/soundcore/Recordings.kt`. Test `T/bluetooth/soundcore/SoundcoreStatusTest.kt`.

**Interfaces:**
- Consumes: `BudsModel.fromSoundcoreSerial`.
- Produces: `class SoundcoreStatus(val model: BudsModel, val left: Int?, val right: Int?, val case: Int?, val chargingLeft: Boolean, val chargingRight: Boolean, val noise: ByteArray?, val hearId: ByteArray?)` with percentages 0..100; `companion fun read(body: ByteArray): SoundcoreStatus?`; `companion fun percent(model: BudsModel, raw: Int): Int?`; `val SoundcoreStatus.isHearIdOn: Boolean` (first HearID byte is 1); `fun noiseMode(noise: ByteArray): NoiseControlMode?`.
- Produces for tests: `object Recordings { P20I, P20I_LEFT_MISSING, R50I, P25I, P30I, P30I_NEWER, LIBERTY_4_NC, LIBERTY_4_NC_ROCK, LIBERTY_4_NC_NEWER, LIBERTY_5, LIBERTY_5_PRO, SPACE_A40 }`, each a `ByteArray` body copied from OpenSCQ30's `a3949.rs`, `a3959.rs`, `a3947.rs`, `a3957.rs`, `a3936.rs` and its public issues 107 (LIBERTY_4_NC_ROCK is firmware 04.88 with preset 17, LIBERTY_4_NC_NEWER is firmware 08.59) and 377 (LIBERTY_5_PRO, capture A), with the source named in a comment. Replace letters 5 to 16 of every serial with `ABCDEFABCDEF`: they are strangers' Bluetooth addresses and our repository is public.

- [ ] **Step 1: Write the failing tests**
  - `readsEveryRecording`: model and battery are P20I 60/80, R50I 60/60, P25I 100/100, P30I 50/60, P30I_NEWER 60/60, LIBERTY_4_NC 40/80 with case 40, LIBERTY_4_NC_ROCK 100/100 with case 60, LIBERTY_4_NC_NEWER 100/100 with case 80, LIBERTY_5 90/90 with case 30.
  - `aMissingEarbudIsNotABattery`: P20I_LEFT_MISSING gives left `null`, right 80.
  - `only1MeansCharging`: P30I (charging bytes are 255) is not charging on either side.
  - `readsTheNoiseMode`: P30I noise is `00 55 00 00 01 ff 01` and LIBERTY_4_NC is `00 50 01 00 01 01 03`, both `NOISE_CANCELLATION`; LIBERTY_5 is `00 50 00 00 00 00 00`, the same; LIBERTY_4_NC_NEWER is `OFF`; P20I noise is `null`.
  - `seesHearId`: LIBERTY_4_NC and LIBERTY_5 have 48 HearID bytes and `isHearIdOn` is true; LIBERTY_4_NC_ROCK has it off.
  - `anUnknownModelStillConnects`: SPACE_A40 gives `SOUNDCORE_OTHER` with every value `null`.
  - `liberty5ProIsNotALiberty5`: LIBERTY_5_PRO gives `SOUNDCORE_OTHER` with every value `null`, also when its serial says 3957.
  - `shortOrEmptyBodiesAreRefused`: `read` of an empty body and of 31 bytes returns `null` without an exception.
  - `aKnownCodeWithAStrangeReplyIsUnknown`: LIBERTY_4_NC cut to 100 bytes and LIBERTY_5 cut to 120 bytes give `SOUNDCORE_OTHER` with every value `null`, so the owner gets the report button and not a wrong reading.
- [ ] **Step 2:** Run `--tests "*SoundcoreStatusTest*"`. Expected: does not compile.
- [ ] **Step 3: Implement** from the position table. Longer bodies than the table are fine (newer firmware adds bytes at the end).
- [ ] **Step 4:** Run again. Expected: PASS.
- [ ] **Step 5:** Commit: `Read what Soundcore earbuds report`.

### Task 4: Noise and equalizer commands

**Files:** Create `A/bluetooth/soundcore/SoundcoreCommands.kt`. Modify `A/data/model/EqPreset.kt`, the four `strings.xml`, `A/ui/rules/RuleEditor.kt:52`, `A/ui/sound/EqualizerScreen.kt:111`. Test `T/bluetooth/soundcore/SoundcoreCommandsTest.kt`.

**Interfaces:**
- Consumes: `SoundcoreStatus`.
- Produces: `class SoundcoreCommand(val id: Int, val body: ByteArray)`; `object SoundcoreCommands { val STATE: SoundcoreCommand; fun noise(model: BudsModel, current: ByteArray, mode: NoiseControlMode): SoundcoreCommand?; fun equalizer(status: SoundcoreStatus, preset: EqPreset): SoundcoreCommand?; fun drc(bands: IntArray): IntArray }` (tenths of a dB in and out).
- Produces on `EqPreset`: `val soundcoreId: Int?` and `fun isFor(model: BudsModel): Boolean`. Existing entries: NORMAL 0, BASS_BOOST 2, TREBLE_BOOST 20, the rest `null`. Appended with payload `-1`: ACOUSTIC 1, BASS_REDUCER 3, CLASSICAL 4, PODCAST 5, DANCE 6, DEEP 7, ELECTRONIC 8, FLAT 9, HIP_HOP 10, JAZZ 11, LATIN 12, LOUNGE 13, PIANO 14, POP 15, RNB 16, ROCK 17, SMALL_SPEAKERS 18, SPOKEN_WORD 19, TREBLE_REDUCER 21.
- `isFor`: DEFAULT and IGNORE always; Samsung models get the entries that existed before, custom ones only with `supportsCustomEqualizer`; Soundcore models get entries with a `soundcoreId`; `SOUNDCORE_OTHER` gets none.

- [ ] **Step 1: Write the failing tests**
  - `noiseKeepsTheOwnersSettings`: from `00 55 00 00 01 ff 01` on P30I, transparent is `0681` with `01 55 01 00 01 ff 01` and off is `02 55 02 00 01 ff 01`. From `00 50 01 00 01 01 03` on Liberty 4 NC, off is `02 50 01 00 01 01 03`. From `00 50 00 00 00 00 00` on Liberty 5, transparent is `01 50 00 00 00 00 00`.
  - `noNoiseWhereThereIsNone`: P20I, and ADAPTIVE on P30I, give `null`.
  - `pianoMatchesAnkersApp`: on R50I, PIANO is `0283` with body (decimal) `14 0 120 150 150 140 160 170 150 160 120 0 119 123 122 120 123 124 120 125 120 0`. This one was recorded from Anker's own app.
  - `rockUsesTheEarbudsBands`: ROCK on P30I is `17 0 150 140 110 110 130 150 160 170 120 0 122 122 118 119 121 122 122 126 120 0`.
  - `liberty4SwitchesHearIdOffButKeepsIt`: NORMAL on LIBERTY_4_NC is `0387`, 93 bytes, byte 26 is 0, bytes 27..46 equal HearID bytes 1..20.
  - `liberty5GetsItsOwnEnding`: ROCK on LIBERTY_5 is `0387`, 114 bytes. Bytes 0..26 are `17 0 0 0`, then `150 140 110 110 130 150 160 170 120 0` twice, then `0 0 0`. Bytes 27..71 equal HearID bytes 1..45. Bytes 72..91 are `150 0 140 0 110 0 110 0 130 0 150 0 160 0 170 0 120 0 0 0`, again in 92..111, then `0 0`.
  - `anOwnersRockIsOurRock`: bytes 37..48 of LIBERTY_4_NC_ROCK equal the first 12 bytes of ROCK on P30I.
  - `drcMatchesOpenSCQ30`: `[-60,60,23,120,22,-120,-4,16]` gives `[-11,14,-8,16,3,-18,6,1]`.
  - `presetsFollowTheBrand`: `presetsFor(BUDS_2_PRO)` is the same list as before this change (written out in the test); `presetsFor(SOUNDCORE_P20I)` has DEFAULT, IGNORE and 22 presets; SOFT is not for P20I and ROCK is not for BUDS_2_PRO.
- [ ] **Step 2:** Run `--tests "*SoundcoreCommandsTest*"`. Expected: does not compile.
- [ ] **Step 3: Implement.** `presetsFor(model)` becomes `EqPreset.entries.filter { it.isFor(model) }`; the equalizer screen shows that list without DEFAULT and IGNORE, with custom slots last as now.
- [ ] **Step 4:** Run `--tests "*SoundcoreCommandsTest*" --tests "*RulesRenderTest*" --tests "*SoundRenderTest*" --tests "*CustomEqualizerTest*"`. Expected: PASS.
- [ ] **Step 5:** Commit: `Set noise modes and presets on Soundcore`.

### Task 5: The live connection

**Files:** Create `A/bluetooth/soundcore/SoundcoreSession.kt`. Modify `A/bluetooth/BudsController.kt` (`connect` :263, `tryLink` :382, `listen` :405, `packetQueue` :128, the 15 second loop :170, `sendEqualizer` :493, `sendNoiseControl` :574, `setModelOverride` :222), `A/ui/rules/RulesViewModel.kt:202`. Test `T/bluetooth/soundcore/SoundcoreSessionTest.kt`.

**Interfaces:**
- Consumes: everything from Tasks 1 to 4, `BudsLink`.
- Produces: `class SoundcoreSession(link: BudsLink, deviceState: DeviceStateRepository, scope: CoroutineScope, onModel: (BudsModel) -> Unit, firstWaitMs: Long = 500) { suspend fun run(); fun requestState(); fun setNoise(mode: NoiseControlMode); fun setEqualizer(preset: EqPreset, chosen: Boolean); val status: StateFlow<SoundcoreStatus?>; val lastState: ByteArray? }`. `run` reads until the link ends and throws `IOException` like `listen` does.
- Changes: `BudsController.sendEqualizer(preset: EqPreset?, chosen: Boolean = false)`. `RulesViewModel.setManualPreset` passes `chosen = true`; `RulesCoordinator` does not.
- Produces: `BudsController.soundcoreStatus: StateFlow<SoundcoreStatus?>` and `BudsController.lastSoundcoreState: ByteArray?`.

Decisions:
- `connect` picks the brand with `BudsBrand.of`. For Soundcore, `tryLink` opens `BudsBrand.soundcoreService(...)` and `listen` calls `SoundcoreSession.run()`. Reconnecting is shared and unchanged.
- The guard sits in the one place every Samsung message passes, the write loop over `_packetQueue`: it drops messages while the brand is Soundcore.
- Before the first state, the newest noise mode and the newest preset are kept and sent once the state is in. One command is on its way at a time; a newer value of the same kind replaces one still waiting.
- An answered command updates the shown value. After three silent tries the shown value goes back to what the earbuds last reported.
- If the state request gets no answer after three tries, `run` closes the link with an `IOException`, so the existing reconnect limits and the "keeps leaving" card apply.
- Ask for the state every 60 seconds instead of Samsung's 15; changes arrive by themselves in between.
- The serial decides the model, is saved with `saveDetectedModel`, and beats the name. A hand-picked model counts only within the same brand.

- [ ] **Step 1: Write the failing tests** (reuse the `FakeLink` pattern from `ReconnectTest`, moved to `T/bluetooth/FakeLink.kt`; it answers commands from a map)
  - `connectsAndShowsTheBattery`: with P30I the app is connected, model `SOUNDCORE_P30I`, battery 50 and 60, mode ANC.
  - `noSamsungBytesEverReachIt`: name "Galaxy Buds2", override `BUDS_2_PRO`; call every public command of `BudsController`; every message written starts with `08 ee`.
  - `whatIsAskedTooEarlyWaits`: transparent requested before the state arrives; afterwards exactly one `0681` with body `01 55 01 00 01 ff 01`.
  - `aRuleLeavesHearIdAlone`: Liberty 4 NC with HearID on; `sendEqualizer(ROCK)` writes nothing; `sendEqualizer(ROCK, chosen = true)` writes one `0387`; a following `sendEqualizer(JAZZ)` writes too, because HearID is now off.
  - `asksAgainAndThenGivesUp`: no answer to noise: three identical messages, then the shown mode is ANC again.
  - `changesOnTheEarbudsShow`: incoming `0601` with first byte 1 shows transparent; incoming `0103` with `ff 04` on P20I shows left unknown and right 80.
  - `anUnknownModelGetsNothingButTheStateRequest`: SPACE_A40 and LIBERTY_5_PRO, then noise and equalizer: only `0101` messages were written.
  - `samsungPresetsAreIgnored`: `sendEqualizer(SOFT, chosen = true)` on P20I writes nothing.
  - `silentEarbudsDoNotLookConnectedForever`: a link that opens and never answers sends `0101` three times and then ends; after the reconnect limit the app says why.
  - `liberty5CountsFromZero`: incoming `0103` with `09 00` shows 100 and 10.
  - `comesBackAfterADrop`: hang up, a second link opens, the state is asked for again.
- [ ] **Step 2:** Run `--tests "*SoundcoreSessionTest*"`. Expected: does not compile.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `--tests "*SoundcoreSessionTest*" --tests "*ReconnectTest*" --tests "*OlderBudsTest*"`. Expected: PASS.
- [ ] **Step 5:** Commit: `Connect to Soundcore earbuds`.

### Task 6: Screens that fit

**Files:** Modify `A/ui/home/HomeRules.kt:11-31`, `A/ui/home/HomeCards.kt:211-233`, `A/ui/home/HomeContent.kt:240,284-300`, `A/ui/search/SearchItems.kt:63-77`, `A/ui/search/SearchPage.kt:98`, `A/ui/sound/EqualizerScreen.kt`, `A/ui/connect/ConnectSheets.kt:102,269`, `A/ui/connect/ConnectingPage.kt:128`, `A/ui/buds/BudsScreen.kt:237`, `A/util/SamsungBudsApp.kt`, `app/src/main/AndroidManifest.xml:25`, the four `strings.xml`. Tests: new `T/ui/home/SoundcoreHomeTest.kt`, additions to `ConnectRenderTest`, `SoundRenderTest`.

**Interfaces:**
- Consumes: `BudsModel.supportsFind`, `reportsWearing`, `brand`; `BudsController.soundcoreStatus`.
- Produces: `SamsungBudsApp` renamed `OfficialApp` with `find(context, brand: BudsBrand)`; `BudsUiState.isHearIdOn: Boolean = false`.

Decisions:
- When `reportsWearing` is false, `anyWorn` and `bothWorn` equal `isConnected`, so the modes can be used and Home never asks to put the earbuds in.
- "Find my earbuds" hides without `supportsFind`; "Wear actions" hides without `reportsWearing`; in search as well. If no tile is left beside the equalizer, the equalizer takes the full width.
- The equalizer page shows, only while HearID is on (Liberty 4 NC and Liberty 5): "HearID is on. Choosing a preset turns it off. You can turn it back on in the Soundcore app."
- P20i, P25i and R50i share one code, as do P30i and R50i NC, so the Home title uses the pair's own Bluetooth name when it starts with "soundcore", otherwise the model name.
- The "keeps leaving" card names the right app: for Soundcore it looks for `com.oceanwing.soundcore` (added to the manifest queries) and shows the text from the table below.
- "Choose your Galaxy Buds" becomes "Choose your earbuds". The model picker lists only models of the connected brand. The intro page about Galaxy Wearable stays.

- [ ] **Step 1: Write the failing tests**
  - `p20iShowsOnlyWhatItHas`: no "Find my earbuds", "Wear state actions", balance, fit test or noise row; equalizer present. Screenshot `soundcore-p20i-light` and `-dark`.
  - `p30iModesCanBeUsed`: placement unknown, `canUse(TRANSPARENT)` is true, "wear" hint absent.
  - `samsungHomeIsUnchanged`: `BUDS_2_PRO` still shows find, wear actions, balance and fit test.
  - `hearIdNoteOnlyWhenOn` on the equalizer page.
  - `droppedCardNamesTheSoundcoreApp` in `ConnectRenderTest`.
  - `searchFindsNoMissingFeature`: search "find" on P20i has no result, on Buds2 Pro it has.
- [ ] **Step 2:** Run `--tests "*SoundcoreHomeTest*"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run `--tests "*ui.home*" --tests "*ui.connect*" --tests "*ui.sound*"`. Expected: PASS. Look at the new screenshots in `app/build/screens/`, including Russian on a small screen.
- [ ] **Step 5:** Commit: `Show Soundcore owners only what their earbuds can do`.

**New texts for Tasks 6 and 7, in English:**

| Where | Text |
|---|---|
| Home, nothing chosen | Choose your earbuds |
| Equalizer, HearID on | HearID is on. Choosing a preset turns it off. You can turn it back on in the Soundcore app. |
| Connection keeps dropping | Your earbuds answered, then left. Another app or device may be using them. If you have the Soundcore app, close it or turn it off, then try again. |
| Home, unknown model | Budzy does not know this Soundcore model yet |
| Under it | Share a report and we can add it. Your Bluetooth address is left out. |
| Button | Share a report |

### Task 7: Models we do not know yet

**Files:** Create `A/util/SoundcoreReport.kt`. Modify `A/ui/home/HomeContent.kt`, the four `strings.xml`. Test `T/util/SoundcoreReportTest.kt`, one addition to `SoundcoreHomeTest`.

**Interfaces:**
- Consumes: `BudsController.lastSoundcoreState`.
- Produces: `object SoundcoreReport { fun of(state: ByteArray, address: String, appVersion: String): String }`.

The Bluetooth address must never be in the report, and its place differs by model (Liberty 5 Pro keeps it in two other fields). So hide it by content, written as `xx`: every run of 12 or more hex letters keeps only its first 4, and the pair's own address is also hidden as 12 letters, as 6 raw bytes, and both of those in reverse order.

Home shows "Budzy does not know this Soundcore model yet" and a "Share a report" button. It opens Android's share sheet; Budzy sends nothing by itself.

- [ ] **Step 1: Write the failing tests**
  - `hidesTheSerial`: the report for SPACE_A40 contains the model code `3936`; its bytes 20..31 are `xx`.
  - `hidesTheAddressWhereverItIs`: for LIBERTY_5_PRO with address `AC:12:2F:0A:0B:0C`, put the raw bytes in field 41, the reversed bytes at the end, and `3957AC122F0A0B0C` in field 7; none of the three can be found in the report.
  - `keepsWhatWeNeed`: every other byte of LIBERTY_5_PRO is in the report unchanged, with its length.
  - `unknownModelOffersAReport` on Home; no equalizer, no modes.
- [ ] **Step 2:** Run `--tests "*SoundcoreReportTest*"`. Expected: does not compile.
- [ ] **Step 3: Implement.** Search the whole body, never fixed positions.
- [ ] **Step 4:** Run `--tests "*SoundcoreReportTest*" --tests "*SoundcoreHomeTest*"`. Expected: PASS.
- [ ] **Step 5:** Commit: `Let owners of other Soundcore pairs send a report`.

### Task 8: Pictures and credits

**Files:** Modify `tools/render-buds/models.js`, `tools/render-buds/index.html`, `A/data/model/BudsFinish.kt`, `A/ui/kit/Shapes.kt:187-211`, `A/ui/setup/SetupScreen.kt:127`, `README.md`, `NOTICE.md`, `A/ui/settings/AboutScreen.kt`. Create `bud_*` and `model_*` images in `app/src/main/res/drawable-nodpi/`. Test: `FinishPickerTest`, `HomeRenderModelsTest`.

**Interfaces:**
- Produces: `BudsFinish` entries, black first, then white, for `SOUNDCORE_P20I`, `SOUNDCORE_P30I`, `SOUNDCORE_LIBERTY_4_NC`, `SOUNDCORE_LIBERTY_5`, with `ids = emptySet()`.

Our own 3D models, made by eye from Anker's product photos, no Anker images or logo. The earbuds do not tell us their colour, so the first-connection colour choice is used. Other colours come after someone confirms the shapes.

- [ ] **Step 1:** Add tests `everySoundcorePairHasTwoColours` (4 models, 2 each) and extend the render test to the new models. Run them. Expected: FAIL.
- [ ] **Step 2:** Model and render the four shapes; add the finishes, pictures and `MODELS_IN_ORDER` entries (after the Galaxy ones).
- [ ] **Step 3:** README table rows marked untested, with a line that Liberty 5 Pro is not supported; NOTICE.md: message layouts, preset values and recorded replies come from OpenSCQ30, GPL-3.0, and "not affiliated with Anker"; the About page credits OpenSCQ30 too.
- [ ] **Step 4:** Run `--tests "*FinishPickerTest*" --tests "*HomeRenderModelsTest*"`. Expected: PASS. Show the user the renders and wait for a yes on the shapes.
- [ ] **Step 5:** Commit the named files: `Draw the first Soundcore earbuds`.

### Task 9: Whole-app check and a preview

- [ ] **Step 1:** Run `./gradlew :app:testGithubDebugUnitTest :app:assembleGithubPreview :app:compileFdroidDebugKotlin :app:compilePlaystoreDebugKotlin --continue --parallel`. Expected: `BUILD SUCCESSFUL`, at least 167 tests plus the new ones, 0 failed.
- [ ] **Step 2:** Copy `app/build/outputs/apk/github/preview/app-github-preview.apk` to `app/build/Budzy-preview-N.apk`, N being the next free number (11 was the last on 29 December 2026), and send it.
- [ ] **Step 3: Real earbuds, the only proof that counts.** On a real pair, with Anker's app closed: connects; battery roughly matches Anker's app; each noise mode is heard; Bass boost is heard; put one earbud in the case; walk out of range and back; on Liberty 4 NC and Liberty 5, HearID survives a matching rule and comes back on from Anker's app after a preset switched it off. Then on the user's Buds2 Pro: connects, modes, equalizer, gestures as before.
- [ ] **Step 4:** Only after a real pair passes, change that model from untested to supported in README.md.

## Open risks

- Nobody on the project owns a Soundcore pair yet. The recordings prove reading, and one recorded Anker command proves the preset format. Noise commands follow OpenSCQ30's tests, not a recording we can replay against hardware.
- Liberty 5 has a recording from one pair and the longest equalizer message, so it is the likeliest to need a fix. OpenSCQ30's equalizer for it was broken at first and is listed as fixed in version 2.10.0.
- A Liberty 5 Pro may show up as "Liberty 5" to its owner. Budzy will say it does not know the model.
- The pair may allow one controlling app at a time. Then Anker's app and Budzy will compete, as with Galaxy Wearable.
