package com.paulhidalgo.taptophone.emv

import com.paulhidalgo.taptophone.emv.HexUtils.toHex

enum class EmvStepType {
    SELECT_PPSE,
    SELECT_AID,
    GET_PROCESSING_OPTIONS,
    READ_RECORD,
    OTHER
}

data class ApduCommand(
    val stepType: EmvStepType,
    val label: String,
    val cla: Int,
    val ins: Int,
    val p1: Int,
    val p2: Int,
    val data: ByteArray = ByteArray(0),
    val le: Int? = 0x00
) {
    fun toByteArray(): ByteArray {
        val header = byteArrayOf(cla.toByte(), ins.toByte(), p1.toByte(), p2.toByte())
        val lcPart = if (data.isNotEmpty()) byteArrayOf(data.size.toByte()) else ByteArray(0)
        val lePart = if (le != null) byteArrayOf(le.toByte()) else ByteArray(0)
        return header + lcPart + data + lePart
    }

    fun toHex(spaced: Boolean = true): String = toByteArray().toHex(spaced)
}

data class StatusWord(val sw1: Int, val sw2: Int) {
    val hex: String
        get() = "%02X%02X".format(sw1 and 0xFF, sw2 and 0xFF)

    val isSuccess: Boolean
        get() = (sw1 and 0xFF) == 0x90 && (sw2 and 0xFF) == 0x00

    val description: String
        get() = when (hex) {
            "9000" -> "OK — Command completed normally"
            "6A82" -> "File or application not found"
            "6A81" -> "Function not supported"
            "6A86" -> "Incorrect P1/P2 parameters"
            "6985" -> "Conditions of use not satisfied"
            "6982" -> "Security status not satisfied"
            "6984" -> "Data invalidated"
            "6D00" -> "Instruction code not supported"
            "6E00" -> "Class not supported"
            "6700" -> "Wrong length"
            "6283" -> "Selected file invalidated"
            "6300" -> "No precise diagnosis"
            else -> when (sw1 and 0xFF) {
                0x61 -> "More data available (${sw2 and 0xFF} bytes)"
                0x6C -> "Wrong Le length (expected ${sw2 and 0xFF})"
                0x69 -> "Command not allowed"
                0x6A -> "Wrong parameters"
                else -> "Unknown status word"
            }
        }
}

data class ApduResponse(
    val payload: ByteArray,
    val statusWord: StatusWord,
    val latencyMs: Long
) {
    val rawHex: String
        get() = (payload + byteArrayOf(statusWord.sw1.toByte(), statusWord.sw2.toByte())).toHex(spaced = true)

    val payloadHex: String
        get() = payload.toHex(spaced = true)

    companion object {
        fun fromRaw(raw: ByteArray, latencyMs: Long): ApduResponse {
            require(raw.size >= 2) { "APDU response too short: ${raw.size} bytes" }
            val payload = raw.copyOfRange(0, raw.size - 2)
            val sw = StatusWord(raw[raw.size - 2].toInt() and 0xFF, raw[raw.size - 1].toInt() and 0xFF)
            return ApduResponse(payload = payload, statusWord = sw, latencyMs = latencyMs)
        }
    }
}
