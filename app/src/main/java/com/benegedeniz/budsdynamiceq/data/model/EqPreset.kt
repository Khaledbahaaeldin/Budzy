package com.benegedeniz.budsdynamiceq.data.model

import androidx.annotation.StringRes
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsBrand
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel

enum class EqPreset(@param:StringRes val displayNameRes: Int, val payloadByte: Byte, val soundcoreId: Int? = null) {
    DEFAULT(R.string.eq_default, -2),
    IGNORE(R.string.eq_ignore, -1),
    NORMAL(R.string.eq_normal, 0x00, soundcoreId = 0),
    BASS_BOOST(R.string.eq_bass_boost, 0x01, soundcoreId = 2),
    SOFT(R.string.eq_soft, 0x02),
    DYNAMIC(R.string.eq_dynamic, 0x03),
    CLEAR(R.string.eq_clear, 0x04),
    TREBLE_BOOST(R.string.eq_treble_boost, 0x05, soundcoreId = 20),
    // Wearable "Custom": EQUALIZER payload 0x07 (preset index 6, sent as index+1). Buds On use 6 instead, see BudsModel.customEqualizerMode.
    CUSTOM_1(R.string.eq_custom_1, 0x07),
    CUSTOM_2(R.string.eq_custom_2, 0x07),
    CUSTOM_3(R.string.eq_custom_3, 0x07),
    // Soundcore only, by the number the earbuds know them by. Samsung pairs never get to see these.
    ACOUSTIC(R.string.eq_acoustic, -1, soundcoreId = 1),
    BASS_REDUCER(R.string.eq_bass_reducer, -1, soundcoreId = 3),
    CLASSICAL(R.string.eq_classical, -1, soundcoreId = 4),
    PODCAST(R.string.eq_podcast, -1, soundcoreId = 5),
    DANCE(R.string.eq_dance, -1, soundcoreId = 6),
    DEEP(R.string.eq_deep, -1, soundcoreId = 7),
    ELECTRONIC(R.string.eq_electronic, -1, soundcoreId = 8),
    FLAT(R.string.eq_flat, -1, soundcoreId = 9),
    HIP_HOP(R.string.eq_hip_hop, -1, soundcoreId = 10),
    JAZZ(R.string.eq_jazz, -1, soundcoreId = 11),
    LATIN(R.string.eq_latin, -1, soundcoreId = 12),
    LOUNGE(R.string.eq_lounge, -1, soundcoreId = 13),
    PIANO(R.string.eq_piano, -1, soundcoreId = 14),
    POP(R.string.eq_pop, -1, soundcoreId = 15),
    RNB(R.string.eq_rnb, -1, soundcoreId = 16),
    ROCK(R.string.eq_rock, -1, soundcoreId = 17),
    SMALL_SPEAKERS(R.string.eq_small_speakers, -1, soundcoreId = 18),
    SPOKEN_WORD(R.string.eq_spoken_word, -1, soundcoreId = 19),
    TREBLE_REDUCER(R.string.eq_treble_reducer, -1, soundcoreId = 21);

    val isCustom: Boolean get() = this == CUSTOM_1 || this == CUSTOM_2 || this == CUSTOM_3

    /** Whether a pair has this preset. "Your default" and "Do not change" fit every pair. */
    fun isFor(model: BudsModel): Boolean = when {
        this == DEFAULT || this == IGNORE -> true
        model.brand == BudsBrand.SOUNDCORE -> soundcoreId != null && model != BudsModel.SOUNDCORE_OTHER
        isCustom -> model.supportsCustomEqualizer
        else -> payloadByte >= 0
    }
}
