package com.paulhidalgo.taptophone.nfc

import android.nfc.tech.IsoDep
import com.paulhidalgo.taptophone.emv.ApduCommand
import com.paulhidalgo.taptophone.emv.ApduResponse

/**
 * Live Android IsoDep transport with conservative timeout.
 * Strictly performs read-only commands supplied by EmvSessionRunner.
 */
class IsoDepTransport(
    private val isoDep: IsoDep,
    timeoutMs: Int = 2500
) : NfcTransport {

    override val isSimulated: Boolean = false
    override val scenarioName: String = "Live NFC"
    override val transportLabel: String = "Android IsoDep (ISO 14443-4)"

    init {
        if (!isoDep.isConnected) {
            isoDep.connect()
        }
        isoDep.timeout = timeoutMs
    }

    override fun transceive(command: ApduCommand): ApduResponse {
        val start = System.nanoTime()
        val raw = isoDep.transceive(command.toByteArray())
        val elapsedMs = (System.nanoTime() - start) / 1_000_000L
        return ApduResponse.fromRaw(raw, elapsedMs.coerceAtLeast(1L))
    }

    override fun close() {
        runCatching {
            if (isoDep.isConnected) isoDep.close()
        }
    }
}
