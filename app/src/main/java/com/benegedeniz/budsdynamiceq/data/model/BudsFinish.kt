package com.benegedeniz.budsdynamiceq.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.bluetooth.BudsModel

/**
 * The colours each pair was sold in; the first one of a model stands in until the real one is known.
 *
 * [left] shows the touch face, [right] the side that goes in the ear; both are rendered by tools/render-buds.
 * [colors] fill the swatch, side by side. [ids] are the codes the earbuds use for themselves (from GalaxyBudsClient).
 * Names are saved in the settings, so do not rename them.
 */
enum class BudsFinish(
    val model: BudsModel,
    @param:StringRes val nameRes: Int,
    @param:DrawableRes val left: Int,
    @param:DrawableRes val right: Int,
    val colors: List<Long>,
    val ids: Set<Int>,
) {
    BUDS_WHITE(
        BudsModel.BUDS, R.string.finish_white, R.drawable.bud_buds_white_left, R.drawable.bud_buds_white_right,
        colors = listOf(0xFFECEEF0), ids = emptySet(),
    ),
    BUDS_BLACK(
        BudsModel.BUDS, R.string.finish_black, R.drawable.bud_buds_black_left, R.drawable.bud_buds_black_right,
        colors = listOf(0xFF1B1C1F), ids = emptySet(),
    ),
    BUDS_SILVER(
        BudsModel.BUDS, R.string.finish_silver, R.drawable.bud_buds_silver_left, R.drawable.bud_buds_silver_right,
        colors = listOf(0xFFC3C8D0), ids = emptySet(),
    ),
    BUDS_YELLOW(
        BudsModel.BUDS, R.string.finish_yellow, R.drawable.bud_buds_yellow_left, R.drawable.bud_buds_yellow_right,
        colors = listOf(0xFFF2DC3C), ids = emptySet(),
    ),
    BUDS_PLUS_BLACK(
        BudsModel.BUDS_PLUS, R.string.finish_black, R.drawable.bud_buds_plus_black_left, R.drawable.bud_buds_plus_black_right,
        colors = listOf(0xFF1B1C1F), ids = setOf(260),
    ),
    BUDS_PLUS_WHITE(
        BudsModel.BUDS_PLUS, R.string.finish_white, R.drawable.bud_buds_plus_white_left, R.drawable.bud_buds_plus_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(261),
    ),
    BUDS_PLUS_LIGHT_BLUE(
        BudsModel.BUDS_PLUS, R.string.finish_light_blue, R.drawable.bud_buds_plus_light_blue_left, R.drawable.bud_buds_plus_light_blue_right,
        colors = listOf(0xFFA9CFE8), ids = setOf(258),
    ),
    BUDS_PLUS_PINK(
        BudsModel.BUDS_PLUS, R.string.finish_pink, R.drawable.bud_buds_plus_pink_left, R.drawable.bud_buds_plus_pink_right,
        colors = listOf(0xFFF79DB0), ids = setOf(259),
    ),
    BUDS_PLUS_RED(
        BudsModel.BUDS_PLUS, R.string.finish_red, R.drawable.bud_buds_plus_red_left, R.drawable.bud_buds_plus_red_right,
        colors = listOf(0xFFBD1622), ids = setOf(263),
    ),
    BUDS_PLUS_DEEP_BLUE(
        BudsModel.BUDS_PLUS, R.string.finish_deep_blue, R.drawable.bud_buds_plus_deep_blue_left, R.drawable.bud_buds_plus_deep_blue_right,
        colors = listOf(0xFF262A86), ids = setOf(264),
    ),
    BUDS_PLUS_BTS(
        BudsModel.BUDS_PLUS, R.string.finish_bts, R.drawable.bud_buds_plus_bts_left, R.drawable.bud_buds_plus_bts_right,
        colors = listOf(0xFF26272B, 0xFF5A249E), ids = setOf(266),
    ),
    BUDS_PLUS_THOM_BROWNE(
        BudsModel.BUDS_PLUS, R.string.finish_thom_browne, R.drawable.bud_buds_plus_thom_browne_left, R.drawable.bud_buds_plus_thom_browne_right,
        colors = listOf(0xFF85878B, 0xFFC01530, 0xFFF6F6F4, 0xFF14213F, 0xFF85878B), ids = setOf(262),
    ),
    BUDS_LIVE_BRONZE(
        BudsModel.BUDS_LIVE, R.string.finish_bronze, R.drawable.bud_buds_live_bronze_left, R.drawable.bud_buds_live_bronze_right,
        colors = listOf(0xFFCF7F5E), ids = setOf(280),
    ),
    BUDS_LIVE_BLACK(
        BudsModel.BUDS_LIVE, R.string.finish_black, R.drawable.bud_buds_live_black_left, R.drawable.bud_buds_live_black_right,
        colors = listOf(0xFF6B727D), ids = setOf(278),
    ),
    BUDS_LIVE_WHITE(
        BudsModel.BUDS_LIVE, R.string.finish_white, R.drawable.bud_buds_live_white_left, R.drawable.bud_buds_live_white_right,
        colors = listOf(0xFFEFF0F2), ids = setOf(279),
    ),
    BUDS_LIVE_ONYX(
        BudsModel.BUDS_LIVE, R.string.finish_onyx, R.drawable.bud_buds_live_onyx_left, R.drawable.bud_buds_live_onyx_right,
        colors = listOf(0xFF1B1D1F), ids = setOf(284),
    ),
    BUDS_LIVE_RED(
        BudsModel.BUDS_LIVE, R.string.finish_red, R.drawable.bud_buds_live_red_left, R.drawable.bud_buds_live_red_right,
        colors = listOf(0xFFB3141C), ids = setOf(281),
    ),
    BUDS_LIVE_BLUE(
        BudsModel.BUDS_LIVE, R.string.finish_blue, R.drawable.bud_buds_live_blue_left, R.drawable.bud_buds_live_blue_right,
        colors = listOf(0xFF1B2590), ids = setOf(282),
    ),
    BUDS_LIVE_THOM_BROWNE(
        BudsModel.BUDS_LIVE, R.string.finish_thom_browne, R.drawable.bud_buds_live_thom_browne_left, R.drawable.bud_buds_live_thom_browne_right,
        colors = listOf(0xFF85878B, 0xFFC01530, 0xFFF6F6F4, 0xFF14213F, 0xFF85878B), ids = setOf(283),
    ),
    BUDS_PRO_BLACK(
        BudsModel.BUDS_PRO, R.string.finish_black, R.drawable.bud_buds_pro_black_left, R.drawable.bud_buds_pro_black_right,
        colors = listOf(0xFF1D1E22), ids = setOf(298),
    ),
    BUDS_PRO_SILVER(
        BudsModel.BUDS_PRO, R.string.finish_silver, R.drawable.bud_buds_pro_silver_left, R.drawable.bud_buds_pro_silver_right,
        colors = listOf(0xFFC9CBCF), ids = setOf(299),
    ),
    BUDS_PRO_VIOLET(
        BudsModel.BUDS_PRO, R.string.finish_violet, R.drawable.bud_buds_pro_violet_left, R.drawable.bud_buds_pro_violet_right,
        colors = listOf(0xFFA9A4E6), ids = setOf(300),
    ),
    BUDS_PRO_WHITE(
        BudsModel.BUDS_PRO, R.string.finish_white, R.drawable.bud_buds_pro_white_left, R.drawable.bud_buds_pro_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(301),
    ),
    BUDS_2_WHITE(
        BudsModel.BUDS_2, R.string.finish_white, R.drawable.bud_buds_2_white_left, R.drawable.bud_buds_2_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(313),
    ),
    BUDS_2_GRAPHITE(
        BudsModel.BUDS_2, R.string.finish_graphite, R.drawable.bud_buds_2_graphite_left, R.drawable.bud_buds_2_graphite_right,
        colors = listOf(0xFF4A4B50), ids = setOf(314),
    ),
    BUDS_2_ONYX(
        BudsModel.BUDS_2, R.string.finish_onyx, R.drawable.bud_buds_2_onyx_left, R.drawable.bud_buds_2_onyx_right,
        colors = listOf(0xFF141517), ids = setOf(320, 321),
    ),
    BUDS_2_OLIVE(
        BudsModel.BUDS_2, R.string.finish_olive, R.drawable.bud_buds_2_olive_left, R.drawable.bud_buds_2_olive_right,
        colors = listOf(0xFFC3C49C), ids = setOf(316),
    ),
    BUDS_2_LAVENDER(
        BudsModel.BUDS_2, R.string.finish_lavender, R.drawable.bud_buds_2_lavender_left, R.drawable.bud_buds_2_lavender_right,
        colors = listOf(0xFFCBBCDC), ids = setOf(317),
    ),
    BUDS_2_THOM_BROWNE(
        BudsModel.BUDS_2, R.string.finish_thom_browne, R.drawable.bud_buds_2_thom_browne_left, R.drawable.bud_buds_2_thom_browne_right,
        colors = listOf(0xFFEEEEEC, 0xFFC01530, 0xFFF6F6F4, 0xFF14213F, 0xFFEEEEEC), ids = setOf(318),
    ),
    BUDS_2_MAISON_KITSUNE(
        BudsModel.BUDS_2, R.string.finish_maison_kitsune, R.drawable.bud_buds_2_maison_kitsune_left, R.drawable.bud_buds_2_maison_kitsune_right,
        colors = listOf(0xFFECEBD6), ids = setOf(319),
    ),
    BUDS_2_PRO_GRAPHITE(
        BudsModel.BUDS_2_PRO, R.string.finish_graphite, R.drawable.bud_buds_2_pro_graphite_left, R.drawable.bud_buds_2_pro_graphite_right,
        colors = listOf(0xFF3D3F45), ids = setOf(325, 326),
    ),
    BUDS_2_PRO_WHITE(
        BudsModel.BUDS_2_PRO, R.string.finish_white, R.drawable.bud_buds_2_pro_white_left, R.drawable.bud_buds_2_pro_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(327),
    ),
    BUDS_2_PRO_VIOLET(
        BudsModel.BUDS_2_PRO, R.string.finish_violet, R.drawable.bud_buds_2_pro_violet_left, R.drawable.bud_buds_2_pro_violet_right,
        colors = listOf(0xFFB3A1CF), ids = setOf(328),
    ),
    BUDS_FE_WHITE(
        BudsModel.BUDS_FE, R.string.finish_white, R.drawable.bud_buds_fe_white_left, R.drawable.bud_buds_fe_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(331),
    ),
    BUDS_FE_GRAPHITE(
        BudsModel.BUDS_FE, R.string.finish_graphite, R.drawable.bud_buds_fe_graphite_left, R.drawable.bud_buds_fe_graphite_right,
        colors = listOf(0xFF3E3F42), ids = setOf(330),
    ),
    BUDS_CORE_BLACK(
        BudsModel.BUDS_CORE, R.string.finish_black, R.drawable.bud_buds_core_black_left, R.drawable.bud_buds_core_black_right,
        colors = listOf(0xFF17181A), ids = setOf(322),
    ),
    BUDS_CORE_WHITE(
        BudsModel.BUDS_CORE, R.string.finish_white, R.drawable.bud_buds_core_white_left, R.drawable.bud_buds_core_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(323),
    ),
    BUDS_3_SILVER(
        BudsModel.BUDS_3, R.string.finish_silver, R.drawable.bud_buds_3_silver_left, R.drawable.bud_buds_3_silver_right,
        colors = listOf(0xFFB9BBBE), ids = setOf(333),
    ),
    BUDS_3_WHITE(
        BudsModel.BUDS_3, R.string.finish_white, R.drawable.bud_buds_3_white_left, R.drawable.bud_buds_3_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(334),
    ),
    BUDS_3_PRO_SILVER(
        BudsModel.BUDS_3_PRO, R.string.finish_silver, R.drawable.bud_buds_3_pro_silver_left, R.drawable.bud_buds_3_pro_silver_right,
        colors = listOf(0xFFB9BBBE), ids = setOf(340),
    ),
    BUDS_3_PRO_WHITE(
        BudsModel.BUDS_3_PRO, R.string.finish_white, R.drawable.bud_buds_3_pro_white_left, R.drawable.bud_buds_3_pro_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(341),
    ),
    BUDS_3_FE_BLACK(
        BudsModel.BUDS_3_FE, R.string.finish_black, R.drawable.bud_buds_3_fe_black_left, R.drawable.bud_buds_3_fe_black_right,
        colors = listOf(0xFF3F434B), ids = setOf(347),
    ),
    BUDS_3_FE_GRAY(
        BudsModel.BUDS_3_FE, R.string.finish_gray, R.drawable.bud_buds_3_fe_gray_left, R.drawable.bud_buds_3_fe_gray_right,
        colors = listOf(0xFFD2D3D2), ids = setOf(348),
    ),
    // White (364) and beige (365) exist in Samsung's software, but only black is on sale.
    BUDS_ON_BLACK(
        BudsModel.BUDS_ON, R.string.finish_black, R.drawable.bud_buds_on_black_left, R.drawable.bud_buds_on_black_right,
        colors = listOf(0xFF17181A), ids = setOf(363),
    ),
    BUDS_4_WHITE(
        BudsModel.BUDS_4, R.string.finish_white, R.drawable.bud_buds_4_white_left, R.drawable.bud_buds_4_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(356),
    ),
    BUDS_4_BLACK(
        BudsModel.BUDS_4, R.string.finish_black, R.drawable.bud_buds_4_black_left, R.drawable.bud_buds_4_black_right,
        colors = listOf(0xFF2B2F33), ids = setOf(355),
    ),
    BUDS_4_PRO_BLACK(
        BudsModel.BUDS_4_PRO, R.string.finish_black, R.drawable.bud_buds_4_pro_black_left, R.drawable.bud_buds_4_pro_black_right,
        colors = listOf(0xFF1F2125), ids = setOf(359),
    ),
    BUDS_4_PRO_WHITE(
        BudsModel.BUDS_4_PRO, R.string.finish_white, R.drawable.bud_buds_4_pro_white_left, R.drawable.bud_buds_4_pro_white_right,
        colors = listOf(0xFFECEEF0), ids = setOf(360),
    ),
    BUDS_4_PRO_PINK_GOLD(
        BudsModel.BUDS_4_PRO, R.string.finish_pink_gold, R.drawable.bud_buds_4_pro_pink_gold_left, R.drawable.bud_buds_4_pro_pink_gold_right,
        colors = listOf(0xFFF0D3C9), ids = setOf(361),
    ),
    // Soundcore pairs do not tell us their colour. They come in more than these two.
    SOUNDCORE_P20I_BLACK(
        BudsModel.SOUNDCORE_P20I, R.string.finish_black, R.drawable.bud_soundcore_p20i_black_left, R.drawable.bud_soundcore_p20i_black_right,
        colors = listOf(0xFF1C1D20), ids = emptySet(),
    ),
    SOUNDCORE_P20I_WHITE(
        BudsModel.SOUNDCORE_P20I, R.string.finish_white, R.drawable.bud_soundcore_p20i_white_left, R.drawable.bud_soundcore_p20i_white_right,
        colors = listOf(0xFFEEF0F2), ids = emptySet(),
    ),
    SOUNDCORE_P30I_BLACK(
        BudsModel.SOUNDCORE_P30I, R.string.finish_black, R.drawable.bud_soundcore_p30i_black_left, R.drawable.bud_soundcore_p30i_black_right,
        colors = listOf(0xFF26272B), ids = emptySet(),
    ),
    SOUNDCORE_P30I_WHITE(
        BudsModel.SOUNDCORE_P30I, R.string.finish_white, R.drawable.bud_soundcore_p30i_white_left, R.drawable.bud_soundcore_p30i_white_right,
        colors = listOf(0xFFF1F2F4), ids = emptySet(),
    ),
    SOUNDCORE_LIBERTY_4_NC_BLACK(
        BudsModel.SOUNDCORE_LIBERTY_4_NC, R.string.finish_black, R.drawable.bud_soundcore_liberty_4_nc_black_left, R.drawable.bud_soundcore_liberty_4_nc_black_right,
        colors = listOf(0xFF24262B), ids = emptySet(),
    ),
    SOUNDCORE_LIBERTY_4_NC_WHITE(
        BudsModel.SOUNDCORE_LIBERTY_4_NC, R.string.finish_white, R.drawable.bud_soundcore_liberty_4_nc_white_left, R.drawable.bud_soundcore_liberty_4_nc_white_right,
        colors = listOf(0xFFF1F2F3), ids = emptySet(),
    ),
    SOUNDCORE_LIBERTY_5_BLACK(
        BudsModel.SOUNDCORE_LIBERTY_5, R.string.finish_black, R.drawable.bud_soundcore_liberty_5_black_left, R.drawable.bud_soundcore_liberty_5_black_right,
        colors = listOf(0xFF14161B), ids = emptySet(),
    ),
    SOUNDCORE_LIBERTY_5_WHITE(
        BudsModel.SOUNDCORE_LIBERTY_5, R.string.finish_white, R.drawable.bud_soundcore_liberty_5_white_left, R.drawable.bud_soundcore_liberty_5_white_right,
        colors = listOf(0xFFF3F4F5), ids = emptySet(),
    ),
    SOUNDCORE_LIBERTY_5_BLUE(
        BudsModel.SOUNDCORE_LIBERTY_5, R.string.finish_blue, R.drawable.bud_soundcore_liberty_5_blue_left, R.drawable.bud_soundcore_liberty_5_blue_right,
        colors = listOf(0xFF1B3F7D), ids = emptySet(),
    ),
    SOUNDCORE_LIBERTY_5_APRICOT(
        BudsModel.SOUNDCORE_LIBERTY_5, R.string.finish_apricot, R.drawable.bud_soundcore_liberty_5_apricot_left, R.drawable.bud_soundcore_liberty_5_apricot_right,
        colors = listOf(0xFFEFC6B2), ids = emptySet(),
    ),
    ;

    companion object {
        fun of(model: BudsModel): List<BudsFinish> = entries.filter { it.model == model }

        /** The colour a pair gives for itself in its extended status message (0x61). The first Buds do not say. */
        fun fromStatus(model: BudsModel, payload: ByteArray): BudsFinish? {
            if (model == BudsModel.BUDS) return null
            val at = if (model == BudsModel.BUDS_PLUS) 15 else 14
            if (payload.size < at + 4) return null
            fun id(i: Int) = (payload[i].toInt() and 0xFF) or ((payload[i + 1].toInt() and 0xFF) shl 8)
            fun find(id: Int) = entries.find { id in it.ids }
            return find(id(at + 2)) ?: find(id(at))
        }
    }
}
