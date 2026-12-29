package com.benegedeniz.budsdynamiceq.util

import android.content.Context
import android.content.Intent

/** Hands [text] to an app the owner picks. Budzy sends nothing by itself. */
fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
