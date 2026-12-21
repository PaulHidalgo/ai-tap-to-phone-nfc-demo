package com.paulhidalgo.taptophone.nfc

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.IsoDep

/**
 * Lifecycle-safe wrapper around NfcAdapter.enableReaderMode.
 */
class NfcReaderController(activity: Activity) {
    private val nfcAdapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)

    val hasNfcHardware: Boolean
        get() = nfcAdapter != null

    val isNfcEnabled: Boolean
        get() = nfcAdapter?.isEnabled == true

    fun enable(activity: Activity, onIsoDepDetected: (IsoDep) -> Unit) {
        val adapter = nfcAdapter ?: return
        if (!adapter.isEnabled) return

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

        adapter.enableReaderMode(
            activity,
            { tag: Tag ->
                val isoDep = IsoDep.get(tag) ?: return@enableReaderMode
                onIsoDepDetected(isoDep)
            },
            flags,
            null
        )
    }

    fun disable(activity: Activity) {
        runCatching { nfcAdapter?.disableReaderMode(activity) }
    }
}
