package com.paulhidalgo.taptophone.security

import com.paulhidalgo.taptophone.emv.EmvExchange
import com.paulhidalgo.taptophone.emv.EmvSessionResult
import com.paulhidalgo.taptophone.emv.HexUtils.toAsciiSafe
import com.paulhidalgo.taptophone.emv.HexUtils.toHex
import com.paulhidalgo.taptophone.emv.TagSensitivity
import com.paulhidalgo.taptophone.emv.TlvNode

/**
 * Redaction-First sanitizer.
 *
 * Guarantees that sensitive EMV fields (PAN, Track 1/2, cardholder name, expiry date,
 * cryptograms, issuer application data) are masked or stripped both in parsed TLV nodes
 * AND inside raw APDU response hex strings before the trace reaches the UI or any AI provider.
 */
object RedactionPipeline {

    const val REDACTED_PLACEHOLDER = "[REDACTED]"
    private const val HEX_REDACT_TOKEN = "••"

    fun redact(session: EmvSessionResult): RedactedSessionTrace {
        var totalRedacted = 0
        val redactedExchanges = session.exchanges.map { exchange ->
            val sanitized = redactExchange(exchange)
            totalRedacted += sanitized.redactedFieldCount
            sanitized
        }

        return RedactedSessionTrace(
            sessionId = session.sessionId,
            amountDisplay = session.amountDisplay,
            isSimulated = session.isSimulated,
            scenarioName = session.scenarioName,
            transportLabel = session.transportLabel,
            totalLatencyMs = session.totalLatencyMs,
            maxStepLatencyMs = session.maxStepLatencyMs,
            detectedApps = session.detectedApps,
            selectedApp = session.selectedApp,
            exchanges = redactedExchanges,
            totalRedactedFields = totalRedacted,
            completedReadOnlyFlow = session.completedReadOnlyFlow,
            fatalError = session.fatalError
        )
    }

    /**
     * Masks an EMV BCD/hex PAN strictly to last 4 digits (e.g. "•••• •••• •••• 1111").
     * Trailing 'F' padding nibbles are removed before determining the last 4 digits.
     */
    fun maskPanHex(panHex: String): String {
        val digits = panHex.uppercase().trimEnd('F').filter { it.isDigit() }
        if (digits.length < 4) return "••••"
        val lastFour = digits.takeLast(4)
        return "•••• •••• •••• $lastFour"
    }

    private fun redactExchange(exchange: EmvExchange): RedactedExchange {
        val sensitiveHexValues = mutableListOf<String>()
        val tlvItems = mutableListOf<RedactedTlvItem>()
        var redactedCount = 0

        fun visit(nodes: List<TlvNode>, depth: Int) {
            for (node in nodes) {
                val meta = node.meta
                val (displayValue, wasRedacted) = when (meta.sensitivity) {
                    TagSensitivity.MASKED_PAN -> {
                        val rawHex = node.valueHex
                        if (rawHex.isNotEmpty()) sensitiveHexValues.add(rawHex)
                        redactedCount++
                        maskPanHex(rawHex) to true
                    }

                    TagSensitivity.REDACTED -> {
                        val rawHex = node.valueHex
                        if (rawHex.isNotEmpty()) sensitiveHexValues.add(rawHex)
                        redactedCount++
                        "$REDACTED_PLACEHOLDER (${node.length}B)" to true
                    }

                    TagSensitivity.PUBLIC -> {
                        val formatted = if (node.isConstructed) {
                            "${node.children.size} nested tag(s)"
                        } else if (meta.preferAscii) {
                            val ascii = node.value.toAsciiSafe().trim()
                            if (ascii.isNotEmpty()) ascii else node.value.toHex(spaced = true)
                        } else {
                            node.value.toHex(spaced = true)
                        }
                        formatted to false
                    }
                }

                tlvItems.add(
                    RedactedTlvItem(
                        tagHex = node.tagHex,
                        tagName = meta.name,
                        displayValue = displayValue,
                        wasRedacted = wasRedacted,
                        depth = depth
                    )
                )

                if (node.children.isNotEmpty()) {
                    visit(node.children, depth + 1)
                }
            }
        }

        visit(exchange.tlvResult.nodes, depth = 0)

        // Also scrub raw response hex bytes (spaced format) whenever a sensitive value appears.
        val rawResponseHex = exchange.response?.rawHex ?: ""
        val scrubbedHex = scrubRawHex(rawResponseHex, sensitiveHexValues)

        return RedactedExchange(
            index = exchange.index,
            stepType = exchange.command.stepType,
            label = exchange.command.label,
            commandHex = exchange.command.toHex(spaced = true),
            redactedResponseHex = scrubbedHex,
            statusWordHex = exchange.response?.statusWord?.hex,
            statusDescription = exchange.response?.statusWord?.description,
            isSuccess = exchange.response?.statusWord?.isSuccess == true,
            latencyMs = exchange.response?.latencyMs ?: 0L,
            tlvItems = tlvItems,
            isMalformedTlv = exchange.tlvResult.isMalformed,
            tlvErrorMessage = exchange.tlvResult.errorMessage,
            transportError = exchange.error,
            redactedFieldCount = redactedCount
        )
    }

    private fun scrubRawHex(rawSpacedHex: String, sensitiveCompactHexValues: List<String>): String {
        if (rawSpacedHex.isEmpty() || sensitiveCompactHexValues.isEmpty()) return rawSpacedHex
        var scrubbed = rawSpacedHex
        // Scrub longest sensitive values first so substrings don't mask larger matches partially.
        for (compact in sensitiveCompactHexValues.distinct().sortedByDescending { it.length }) {
            if (compact.length < 2) continue
            val spaced = compact.chunked(2).joinToString(" ")
            val masked = compact.chunked(2).joinToString(" ") { HEX_REDACT_TOKEN }
            if (scrubbed.contains(spaced, ignoreCase = true)) {
                scrubbed = scrubbed.replace(spaced, masked, ignoreCase = true)
            }
            // Fallback for unaligned byte matches inside compact form
            val compactScrubbed = scrubbed.replace(" ", "")
            if (compactScrubbed.contains(compact, ignoreCase = true)) {
                scrubbed = maskedFallback(scrubbed, compact)
            }
        }
        return scrubbed
    }

    private fun maskedFallback(spacedHex: String, targetCompact: String): String {
        val tokens = spacedHex.split(" ").toMutableList()
        val flat = tokens.joinToString("")
        val startNibble = flat.indexOf(targetCompact, ignoreCase = true)
        if (startNibble < 0) return spacedHex
        val endNibble = startNibble + targetCompact.length
        var nibbleCursor = 0
        for (i in tokens.indices) {
            val tokenLen = tokens[i].length
            val tokenEnd = nibbleCursor + tokenLen
            if (tokenEnd > startNibble && nibbleCursor < endNibble) {
                tokens[i] = HEX_REDACT_TOKEN
            }
            nibbleCursor = tokenEnd
        }
        return tokens.joinToString(" ")
    }
}
