package com.benegedeniz.budsdynamiceq.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.benegedeniz.budsdynamiceq.R
import com.benegedeniz.budsdynamiceq.data.model.BudsFinish
import com.benegedeniz.budsdynamiceq.ui.home.RadialShape
import com.benegedeniz.budsdynamiceq.ui.kit.EarbudStage
import com.benegedeniz.budsdynamiceq.ui.kit.Page
import com.benegedeniz.budsdynamiceq.ui.kit.Rows
import com.benegedeniz.budsdynamiceq.ui.kit.Statement
import com.benegedeniz.budsdynamiceq.ui.kit.SubHead

private const val SOURCE = "https://github.com/Khaledbahaaeldin/Budzy"

@Composable
fun AboutScreen(finish: BudsFinish?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val links = LocalUriHandler.current
    val open = { url: String -> { runCatching { links.openUri(url) }; Unit } }
    val out = Icons.AutoMirrored.Rounded.OpenInNew
    Page(stringResource(R.string.about_title), modifier, onBack = onBack) {
        EarbudStage(finish, RadialShape.Cookie9, MaterialTheme.colorScheme.primary, 260.dp)
        Statement("Budzy", stringResource(R.string.about_text), Modifier.padding(top = 6.dp, bottom = 22.dp))
        val code = stringResource(R.string.about_code)
        val license = stringResource(R.string.about_license)
        val licenseText = stringResource(R.string.about_license_text)
        Rows {
            link(code, "GitHub", Icons.Rounded.Code, out, onClick = open(SOURCE))
            link(license, licenseText, Icons.Rounded.Balance, out, onClick = open("https://www.gnu.org/licenses/gpl-3.0.html"))
        }
        SubHead(stringResource(R.string.about_built))
        val budBuddy = stringResource(R.string.about_budbuddy)
        val client = stringResource(R.string.about_client)
        Rows {
            link("BudBuddy", budBuddy, end = out, onClick = open("https://github.com/BenEgeDeniz/BudBuddy"))
            link("GalaxyBudsClient", client, end = out, onClick = open("https://github.com/timschneeb/GalaxyBudsClient"))
        }
    }
}
