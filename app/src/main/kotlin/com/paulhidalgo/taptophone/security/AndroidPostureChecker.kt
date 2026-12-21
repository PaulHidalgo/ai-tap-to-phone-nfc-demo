package com.paulhidalgo.taptophone.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build

object AndroidPostureChecker {

    fun inspect(
        context: Context,
        nfcHardwarePresent: Boolean,
        nfcEnabled: Boolean,
        flagSecureEnabled: Boolean
    ): DevicePosture {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val isEmulator = detectEmulatorHeuristics()
        return DevicePosture(
            nfcHardwarePresent = nfcHardwarePresent,
            nfcEnabled = nfcEnabled,
            isDebuggableBuild = isDebuggable,
            isEmulatorSuspected = isEmulator,
            flagSecureEnabled = flagSecureEnabled,
            persistenceDisabled = true
        )
    }

    private fun detectEmulatorHeuristics(): Boolean {
        val fp = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val product = Build.PRODUCT.lowercase()
        val brand = Build.BRAND.lowercase()
        return fp.contains("generic") ||
            fp.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for x86") ||
            product.contains("sdk_gphone") ||
            (brand.startsWith("generic") && Build.DEVICE.lowercase().startsWith("generic"))
    }
}
