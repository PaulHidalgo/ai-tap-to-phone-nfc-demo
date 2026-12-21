package com.paulhidalgo.taptophone.emv

import com.paulhidalgo.taptophone.emv.HexUtils.toHex

data class TlvNode(
    val tagHex: String,
    val length: Int,
    val value: ByteArray,
    val isConstructed: Boolean,
    val children: List<TlvNode> = emptyList()
) {
    val valueHex: String
        get() = value.toHex(spaced = false)

    val meta: EmvTagMeta
        get() = EmvTags.lookup(tagHex)

    fun flatten(): List<TlvNode> = listOf(this) + children.flatMap { it.flatten() }

    fun findFirst(targetTagHex: String): TlvNode? {
        val target = targetTagHex.uppercase()
        if (tagHex == target) return this
        for (child in children) {
            child.findFirst(target)?.let { return it }
        }
        return null
    }

    fun findAll(targetTagHex: String): List<TlvNode> {
        val target = targetTagHex.uppercase()
        val matches = mutableListOf<TlvNode>()
        if (tagHex == target) matches.add(this)
        children.forEach { matches.addAll(it.findAll(target)) }
        return matches
    }
}

data class TlvParseResult(
    val nodes: List<TlvNode>,
    val isMalformed: Boolean,
    val errorMessage: String? = null
)

/**
 * Recursive BER-TLV decoder compliant with EMV Book 3 Annex B.
 * Never throws on malformed/truncated card responses; reports isMalformed=true instead.
 */
object BerTlvParser {
    private const val MAX_DEPTH = 12

    fun parse(data: ByteArray): TlvParseResult {
        if (data.isEmpty()) {
            return TlvParseResult(nodes = emptyList(), isMalformed = false)
        }
        val state = ParseErrorState()
        val nodes = parseRange(data, 0, data.size, 0, state)
        return TlvParseResult(
            nodes = nodes,
            isMalformed = state.message != null,
            errorMessage = state.message
        )
    }

    private class ParseErrorState(var message: String? = null)

    private fun parseRange(
        data: ByteArray,
        start: Int,
        end: Int,
        depth: Int,
        error: ParseErrorState
    ): List<TlvNode> {
        if (depth > MAX_DEPTH) {
            error.message = error.message ?: "Maximum TLV nesting depth ($MAX_DEPTH) exceeded"
            return emptyList()
        }

        val nodes = mutableListOf<TlvNode>()
        var idx = start

        while (idx < end) {
            // Skip EMV padding bytes (0x00 or 0xFF) between TLVs
            val firstByte = data[idx].toInt() and 0xFF
            if (firstByte == 0x00 || firstByte == 0xFF) {
                idx++
                continue
            }

            // 1. Tag
            val tagStart = idx
            val isConstructed = (firstByte and 0x20) != 0
            idx++
            if ((firstByte and 0x1F) == 0x1F) {
                var moreBytes = true
                var tagBytesRead = 1
                while (moreBytes) {
                    if (idx >= end) {
                        error.message = error.message ?: "Truncated multi-byte TLV tag at offset $tagStart"
                        return nodes
                    }
                    val next = data[idx].toInt() and 0xFF
                    idx++
                    tagBytesRead++
                    if (tagBytesRead > 4) {
                        error.message = error.message ?: "TLV tag too long at offset $tagStart"
                        return nodes
                    }
                    moreBytes = (next and 0x80) != 0
                }
            }
            val tagHex = data.copyOfRange(tagStart, idx).toHex(spaced = false)

            // 2. Length
            if (idx >= end) {
                error.message = error.message ?: "Missing length byte for tag $tagHex at offset $idx"
                return nodes
            }
            val lenByte = data[idx].toInt() and 0xFF
            idx++
            val length: Int = if ((lenByte and 0x80) == 0) {
                lenByte
            } else {
                val numLenBytes = lenByte and 0x7F
                if (numLenBytes == 0 || numLenBytes > 3) {
                    error.message = error.message ?: "Unsupported length encoding (0x${"%02X".format(lenByte)}) for tag $tagHex"
                    return nodes
                }
                if (idx + numLenBytes > end) {
                    error.message = error.message ?: "Truncated length bytes for tag $tagHex"
                    return nodes
                }
                var computed = 0
                repeat(numLenBytes) {
                    computed = (computed shl 8) or (data[idx].toInt() and 0xFF)
                    idx++
                }
                computed
            }

            // 3. Value bounds check
            if (idx + length > end) {
                error.message = error.message ?: "Truncated value for tag $tagHex: declared $length bytes, only ${end - idx} available"
                return nodes
            }

            val value = data.copyOfRange(idx, idx + length)
            val children = if (isConstructed && value.isNotEmpty()) {
                parseRange(value, 0, value.size, depth + 1, error)
            } else {
                emptyList()
            }
            nodes.add(
                TlvNode(
                    tagHex = tagHex,
                    length = length,
                    value = value,
                    isConstructed = isConstructed,
                    children = children
                )
            )
            idx += length
        }

        return nodes
    }
}
