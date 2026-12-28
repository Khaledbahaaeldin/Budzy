package com.benegedeniz.budsdynamiceq.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.benegedeniz.budsdynamiceq.R

@OptIn(ExperimentalTextApi::class)
private fun flexFont(weight: Int, width: Float) = Font(
    resId = R.font.roboto_flex,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

/** Text family: normal width at every weight the screens use. */
val RobotoFlex = FontFamily(listOf(400, 500, 600, 700, 800).map { flexFont(it, 100f) })

private val displayFamilies = HashMap<Int, FontFamily>()

/**
 * Heavy display cut at a given width axis (25 to 151). Widths are rounded to steps of 4 and cached, so a
 * spring can drive the axis without building a typeface on every frame.
 */
fun robotoFlexDisplay(width: Float): FontFamily {
    val step = (width / 4f).toInt().coerceIn(7, 37) * 4
    return displayFamilies.getOrPut(step) { FontFamily(flexFont(800, step.toFloat())) }
}
