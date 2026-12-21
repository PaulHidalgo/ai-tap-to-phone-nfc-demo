package com.paulhidalgo.taptophone.emv

object HexUtils {
    private const val HEX_CHARS = "0123456789ABCDEF"

    fun ByteArray.toHex(spaced: Boolean = false): String {
        if (isEmpty()) return ""
        val sb = StringBuilder(if (spaced) size * 3 - 1 else size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
            if (spaced && i < lastIndex) sb.append(' ')
        }
        return sb.toString()
    }

    fun String.hexToBytes(): ByteArray {
        val cleaned = filterNot { it.isWhitespace() || it == ':' || it == '-' }.uppercase()
        require(cleaned.length % 2 == 0) { "Hex string must have even length: ${cleaned.length}" }
        val result = ByteArray(cleaned.length / 2)
        for (i in result.indices) {
            val hi = HEX_CHARS.indexOf(cleaned[i * 2])
            val lo = HEX_CHARS.indexOf(cleaned[i * 2 + 1])
            require(hi >= 0 && lo >= 0) { "Invalid hex character in input" }
            result[i] = ((hi shl 4) or lo).toByte()
        }
        return result
    }

    fun ByteArray.toAsciiSafe(): String =
        map { b ->
            val v = b.toInt() and 0xFF
            if (v in 0x20..0x7E) v.toChar() else '.'
        }.joinToString("")
}
