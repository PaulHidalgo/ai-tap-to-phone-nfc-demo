package com.paulhidalgo.taptophone.emv

import com.paulhidalgo.taptophone.emv.HexUtils.hexToBytes

object EmvCommands {
    const val PPSE_NAME = "2PAY.SYS.DDF01"

    /**
     * Builds read-only SELECT PPSE command (EMV Contactless Book B).
     */
    fun selectPpse(): ApduCommand = ApduCommand(
        stepType = EmvStepType.SELECT_PPSE,
        label = "SELECT PPSE (2PAY.SYS.DDF01)",
        cla = 0x00,
        ins = 0xA4,
        p1 = 0x04,
        p2 = 0x00,
        data = PPSE_NAME.toByteArray(Charsets.US_ASCII),
        le = 0x00
    )

    /**
     * Builds read-only SELECT AID command.
     */
    fun selectAid(aidHex: String, appLabel: String? = null): ApduCommand {
        val labelSuffix = appLabel?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        return ApduCommand(
            stepType = EmvStepType.SELECT_AID,
            label = "SELECT AID $aidHex$labelSuffix",
            cla = 0x00,
            ins = 0xA4,
            p1 = 0x04,
            p2 = 0x00,
            data = aidHex.hexToBytes(),
            le = 0x00
        )
    }

    /**
     * Builds a minimal read-only GET PROCESSING OPTIONS command with empty PDOL template (83 00).
     * Never requests cryptograms or authorizes any payment.
     */
    fun getProcessingOptionsEmptyPdol(): ApduCommand = ApduCommand(
        stepType = EmvStepType.GET_PROCESSING_OPTIONS,
        label = "GET PROCESSING OPTIONS (empty PDOL)",
        cla = 0x80,
        ins = 0xA8,
        p1 = 0x00,
        p2 = 0x00,
        data = byteArrayOf(0x83.toByte(), 0x00.toByte()),
        le = 0x00
    )

    /**
     * Builds a read-only READ RECORD command for the given SFI and record number.
     */
    fun readRecord(sfi: Int, recordNumber: Int): ApduCommand {
        require(sfi in 1..30) { "SFI out of range: $sfi" }
        require(recordNumber in 1..255) { "Record number out of range: $recordNumber" }
        val p2 = (sfi shl 3) or 0x04
        return ApduCommand(
            stepType = EmvStepType.READ_RECORD,
            label = "READ RECORD (SFI $sfi, Rec $recordNumber)",
            cla = 0x00,
            ins = 0xB2,
            p1 = recordNumber,
            p2 = p2,
            data = ByteArray(0),
            le = 0x00
        )
    }
}
