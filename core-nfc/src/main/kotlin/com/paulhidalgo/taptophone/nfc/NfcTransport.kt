package com.paulhidalgo.taptophone.nfc

import com.paulhidalgo.taptophone.emv.ApduCommand
import com.paulhidalgo.taptophone.emv.ApduResponse
import java.io.Closeable

/**
 * Abstraction over ISO 14443-4 / IsoDep APDU transport so live NFC cards
 * and simulated security scenarios execute the exact same EmvSessionRunner.
 */
interface NfcTransport : Closeable {
    val isSimulated: Boolean
    val scenarioName: String
    val transportLabel: String

    fun transceive(command: ApduCommand): ApduResponse

    override fun close() {}
}
