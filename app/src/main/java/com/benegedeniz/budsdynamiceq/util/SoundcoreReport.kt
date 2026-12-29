package com.benegedeniz.budsdynamiceq.util

import java.util.Locale

/**
 * What a Soundcore pair Budzy does not know answered, ready to be posted in public.
 *
 * The second half of a serial number is the pair's Bluetooth address, and newer models keep the address in other places too.
 * So it is looked for in the whole answer instead of at fixed places, and what is hidden is written as xx.
 */
object SoundcoreReport {
    /** Letters of a serial number that name the model. */
    private const val CODE = 4
    private const val ADDRESS = 12
    private const val SERIAL = CODE + ADDRESS
    private const val PER_LINE = 16

    fun of(state: ByteArray, address: String, appVersion: String): String {
        val hidden = BooleanArray(state.size)
        val codes = mutableListOf<String>()
        // One letter for each byte, so places in the text are places in the answer.
        val text = String(state, Charsets.ISO_8859_1)
        for (run in Regex("[0-9A-Fa-f]{$ADDRESS,}").findAll(text)) {
            // A version like 04.19 may stand right in front of the serial, and its last two digits are not part of it.
            val version = if (run.value.length >= SERIAL + 2 && text.getOrNull(run.range.first - 1) == '.') 2 else 0
            val from = run.range.first + version
            codes += text.substring(from, from + CODE)
            hidden.fill(true, from + CODE, run.range.last + 1)
        }
        for (secret in waysToWrite(address)) {
            var at = text.indexOf(secret, ignoreCase = true)
            while (at >= 0) {
                hidden.fill(true, at, at + secret.length)
                at = text.indexOf(secret, at + 1, ignoreCase = true)
            }
        }
        val bytes = state.indices.map { if (hidden[it]) "xx" else "%02x".format(Locale.ROOT, state[it]) }
        return buildString {
            appendLine("Budzy $appVersion, unknown Soundcore model")
            if (codes.isNotEmpty()) appendLine("Model code: ${codes.distinct().joinToString()}")
            appendLine("${state.size} bytes:")
            bytes.chunked(PER_LINE).forEach { appendLine(it.joinToString(" ")) }
        }.trim()
    }

    /** The address as raw bytes and as letters with every usual separator, forwards and backwards. */
    private fun waysToWrite(address: String): List<String> {
        val parts = address.split(':')
        if (parts.size != 6) return emptyList()
        return listOf(parts, parts.reversed()).flatMap { order ->
            listOf(String(CharArray(6) { order[it].toInt(16).toChar() }), order.joinToString(""), order.joinToString(":"), order.joinToString("-"))
        }
    }
}
