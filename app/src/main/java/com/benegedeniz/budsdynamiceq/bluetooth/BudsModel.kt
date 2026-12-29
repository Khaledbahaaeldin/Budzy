package com.benegedeniz.budsdynamiceq.bluetooth

import com.benegedeniz.budsdynamiceq.data.model.NoiseControlMode

enum class BudsModel(
    @param:androidx.annotation.StringRes val displayNameRes: Int,
    val supportsAdaptiveNC: Boolean,
    val supportsTransparencyNC: Boolean,
    val supportsConversationDetection: Boolean,
    val supportsFitTest: Boolean,
    val supportsHeadGestures: Boolean,
    val isExperimentalGestures: Boolean,
    val supportsFmgRingWhileWearing: Boolean,
    val supportsDoubleTapEdge: Boolean,
    val supportsCustomEqualizer: Boolean,
    val supportsTransparentVolume: Boolean = false,
    val maxAmbientVolume: Int = 0,
    val supportsAncLevel: Boolean = false,
    val maxAncLevel: Int = 0,
    val wire: BudsWire = BudsWire.MODERN,
    val supportsAnc: Boolean = true,
    val supportsOneEarbudNoiseControl: Boolean = true,
    val supportsInEarForCalls: Boolean = true,
    val supportsAmbientDuringCalls: Boolean = supportsTransparencyNC,
    val supportsBalance: Boolean = true,
    val brand: BudsBrand = BudsBrand.SAMSUNG,
    /** The first four letters of a Soundcore serial number. */
    val soundcoreCode: String? = null,
    val supportsFind: Boolean = true,
    /** Whether the pair says if it is in the ears, the case or neither. */
    val reportsWearing: Boolean = true
) {
    BUDS_4_PRO(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_4_pro,
        supportsAdaptiveNC = true,
        supportsTransparencyNC = true,
        supportsConversationDetection = true,
        supportsFitTest = true,
        supportsHeadGestures = true,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = true,
        supportsTransparentVolume = true,
        maxAmbientVolume = 4,
        supportsAncLevel = true,
        maxAncLevel = 4
    ),
    BUDS_4(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_4,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = false,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = true,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = true,
        supportsTransparentVolume = false,
        maxAmbientVolume = 0,
        supportsAncLevel = false,
        maxAncLevel = 0
    ),
    BUDS_3_PRO(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_3_pro,
        supportsAdaptiveNC = true,
        supportsTransparencyNC = true,
        supportsConversationDetection = true,
        supportsFitTest = true,
        supportsHeadGestures = true,
        isExperimentalGestures = true,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = true,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = true,
        maxAncLevel = 4
    ),
    BUDS_3(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_3,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = false,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = true,
        isExperimentalGestures = true,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = true,
        supportsTransparentVolume = false,
        maxAmbientVolume = 0,
        supportsAncLevel = false,
        maxAncLevel = 0
    ),
    BUDS_3_FE(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_3_fe,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = true,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = true,
        maxAncLevel = 1
    ),
    BUDS_2_PRO(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_2_pro,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = true,
        supportsFitTest = true,
        supportsHeadGestures = true,
        isExperimentalGestures = true,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = true,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = false,
        maxAncLevel = 0
    ),
    BUDS_2(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_2,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = true,
        supportsHeadGestures = true,
        isExperimentalGestures = true,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = true,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = false,
        maxAncLevel = 0
    ),
    BUDS_FE(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_fe,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = true,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = true,
        maxAncLevel = 1
    ),
    /** Taken to be a Buds FE inside, as GalaxyBudsClient does; not tried on a real pair yet. */
    BUDS_CORE(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_core,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = true,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = true,
        maxAncLevel = 1
    ),
    /**
     * The open-ear clip-on pair: no noise control of any kind. Its commands follow GalaxyBudsClient's notes on SM-U600;
     * not tried on a real pair yet. Samsung's head gestures run inside the earbuds, and nothing says whether they share their motion data.
     */
    BUDS_ON(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_on,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = false,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = true,
        supportsAnc = false,
        supportsOneEarbudNoiseControl = false
    ),
    BUDS_PRO(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_pro,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = true,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 3,
        supportsAncLevel = true,
        maxAncLevel = 1,
        wire = BudsWire.STANDARD,
        supportsAnc = true,
        supportsOneEarbudNoiseControl = true,
        supportsInEarForCalls = true,
        supportsAmbientDuringCalls = true,
        supportsBalance = true
    ),
    BUDS_LIVE(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_live,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = false,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = false,
        maxAmbientVolume = 0,
        supportsAncLevel = false,
        maxAncLevel = 0,
        wire = BudsWire.STANDARD,
        supportsAnc = true,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = true,
        supportsAmbientDuringCalls = false,
        supportsBalance = true
    ),
    BUDS_PLUS(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_plus,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 2,
        supportsAncLevel = false,
        maxAncLevel = 0,
        wire = BudsWire.STANDARD,
        supportsAnc = false,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = true,
        supportsAmbientDuringCalls = true,
        supportsBalance = false
    ),
    BUDS(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsTransparentVolume = true,
        maxAmbientVolume = 4,
        supportsAncLevel = false,
        maxAncLevel = 0,
        wire = BudsWire.ORIGINAL,
        supportsAnc = false,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = false,
        supportsAmbientDuringCalls = false,
        supportsBalance = false
    ),
    UNKNOWN(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_buds_unknown,
        supportsAdaptiveNC = true,
        supportsTransparencyNC = true,
        supportsConversationDetection = true,
        supportsFitTest = true,
        supportsHeadGestures = true,
        isExperimentalGestures = true,
        supportsFmgRingWhileWearing = true,
        supportsDoubleTapEdge = true,
        supportsCustomEqualizer = true,
        supportsTransparentVolume = true,
        maxAmbientVolume = 4,
        supportsAncLevel = true,
        maxAncLevel = 4
    ),
    /** Also sold as P25i and R50i. None of the Soundcore pairs has been tried for real yet. */
    SOUNDCORE_P20I(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_soundcore_p20i,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = false,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsAnc = false,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = false,
        supportsAmbientDuringCalls = false,
        supportsBalance = false,
        brand = BudsBrand.SOUNDCORE,
        soundcoreCode = "3949",
        supportsFind = false,
        reportsWearing = false
    ),
    /** Also sold as R50i NC. */
    SOUNDCORE_P30I(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_soundcore_p30i,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsAnc = true,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = false,
        supportsAmbientDuringCalls = false,
        supportsBalance = false,
        brand = BudsBrand.SOUNDCORE,
        soundcoreCode = "3959",
        supportsFind = false,
        reportsWearing = false
    ),
    SOUNDCORE_LIBERTY_4_NC(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_soundcore_liberty_4_nc,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsAnc = true,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = false,
        supportsAmbientDuringCalls = false,
        supportsBalance = false,
        brand = BudsBrand.SOUNDCORE,
        soundcoreCode = "3947",
        supportsFind = false,
        reportsWearing = false
    ),
    SOUNDCORE_LIBERTY_5(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_soundcore_liberty_5,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = true,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsAnc = true,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = false,
        supportsAmbientDuringCalls = false,
        supportsBalance = false,
        brand = BudsBrand.SOUNDCORE,
        soundcoreCode = "3957",
        supportsFind = false,
        reportsWearing = false
    ),
    /** A Soundcore pair this app cannot read, so it offers no controls. */
    SOUNDCORE_OTHER(
        displayNameRes = com.benegedeniz.budsdynamiceq.R.string.model_soundcore_other,
        supportsAdaptiveNC = false,
        supportsTransparencyNC = false,
        supportsConversationDetection = false,
        supportsFitTest = false,
        supportsHeadGestures = false,
        isExperimentalGestures = false,
        supportsFmgRingWhileWearing = false,
        supportsDoubleTapEdge = false,
        supportsCustomEqualizer = false,
        supportsAnc = false,
        supportsOneEarbudNoiseControl = false,
        supportsInEarForCalls = false,
        supportsAmbientDuringCalls = false,
        supportsBalance = false,
        brand = BudsBrand.SOUNDCORE,
        supportsFind = false,
        reportsWearing = false
    );

    /** Buds, Buds+, Buds Live and Buds Pro; see [OlderBuds]. */
    val isOlder: Boolean get() = wire != BudsWire.MODERN

    /** False for open-ear pairs, which have no noise modes to switch between. */
    val hasNoiseControl: Boolean get() = supportsAnc || supportsTransparencyNC || supportsAdaptiveNC

    /** False for a Soundcore pair nobody has described yet, which could be harmed by a guess. */
    val hasEqualizer: Boolean get() = this != SOUNDCORE_OTHER

    /** The equalizer mode that plays the custom bands. */
    val customEqualizerMode: Byte get() = if (this == BUDS_ON) 6 else 7

    /** Pairs that can let sound in while only one earbud is worn. */
    val allowsAmbientWithOneEarbud: Boolean
        get() = this == BUDS_3_PRO || this == BUDS_4_PRO || this == BUDS_PLUS || this == BUDS

    fun supports(mode: NoiseControlMode): Boolean = when (mode) {
        NoiseControlMode.NOISE_CANCELLATION -> supportsAnc
        NoiseControlMode.TRANSPARENT -> supportsTransparencyNC
        NoiseControlMode.ADAPTIVE -> supportsAdaptiveNC
        else -> true
    }

    /** What a noise button should do on pairs without noise cancelling; null leaves it to the usual cycle. */
    fun ambientToggle(current: NoiseControlMode?): NoiseControlMode? = when {
        !hasNoiseControl -> NoiseControlMode.OFF
        supportsAnc -> null
        current == NoiseControlMode.TRANSPARENT -> NoiseControlMode.OFF
        else -> NoiseControlMode.TRANSPARENT
    }

    companion object {
        /** The model a pair's Bluetooth name gives away. Specific names come first, since "Galaxy Buds" is part of all of them. */
        fun fromName(name: String): BudsModel {
            fun has(part: String) = name.contains(part, ignoreCase = true)
            return when {
                has("soundcore") -> when {
                    has("R50i NC") || has("P30i") -> SOUNDCORE_P30I
                    has("P20i") || has("P25i") || has("R50i") -> SOUNDCORE_P20I
                    has("Liberty 4 NC") -> SOUNDCORE_LIBERTY_4_NC
                    has("Liberty 5") && !has("Liberty 5 Pro") -> SOUNDCORE_LIBERTY_5
                    else -> SOUNDCORE_OTHER
                }
                has("Buds4 Pro") -> BUDS_4_PRO
                has("Buds4") -> BUDS_4
                has("Buds3 Pro") -> BUDS_3_PRO
                has("Buds3 FE") -> BUDS_3_FE
                has("Buds3") -> BUDS_3
                has("Buds2 Pro") -> BUDS_2_PRO
                has("Buds2") -> BUDS_2
                has("Buds FE") -> BUDS_FE
                has("Buds Core") -> BUDS_CORE
                has("Buds On") -> BUDS_ON
                has("Buds Pro") -> BUDS_PRO
                has("Buds Live") -> BUDS_LIVE
                has("Buds+") -> BUDS_PLUS
                // The first pair is just "Galaxy Buds (A1B2)"; other words after it mean a model this app does not know.
                Regex("""Galaxy Buds\s*(\(.*)?""", RegexOption.IGNORE_CASE).matches(name.trim()) -> BUDS
                else -> UNKNOWN
            }
        }

        /** A Soundcore serial is 16 letters and digits, and starts with the model's code. */
        fun fromSoundcoreSerial(serial: String): BudsModel =
            entries.find { it.soundcoreCode == serial.take(4) && serial.matches(SERIAL) } ?: SOUNDCORE_OTHER

        private val SERIAL = Regex("[0-9A-Za-z]{16}")
    }
}
