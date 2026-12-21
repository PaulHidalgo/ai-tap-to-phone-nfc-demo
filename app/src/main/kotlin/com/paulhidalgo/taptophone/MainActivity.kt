package com.paulhidalgo.taptophone

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.paulhidalgo.taptophone.nfc.NfcReaderController
import com.paulhidalgo.taptophone.security.AndroidPostureChecker
import com.paulhidalgo.taptophone.ui.MainViewModel
import com.paulhidalgo.taptophone.ui.screens.TapToPhoneApp
import com.paulhidalgo.taptophone.ui.theme.TapToPhoneTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private lateinit var nfcController: NfcReaderController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // OpenSec control (MASVS-PLATFORM): block screenshots and screen recording of traces.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        nfcController = NfcReaderController(this)
        refreshPosture()

        setContent {
            val state by viewModel.uiState.collectAsState()
            TapToPhoneTheme(darkTheme = state.darkTheme) {
                TapToPhoneApp(
                    state = state,
                    onSelectTab = viewModel::selectTab,
                    onToggleTheme = viewModel::toggleTheme,
                    onSelectMode = viewModel::selectMode,
                    onSelectScenario = viewModel::selectScenario,
                    onSelectAmount = viewModel::selectAmount,
                    onRunSimulatedTap = viewModel::runSimulatedTap,
                    onClearSession = viewModel::clearSession,
                    onTogglePromptPreview = viewModel::togglePromptPreview
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPosture()
        nfcController.enable(this) { isoDep ->
            viewModel.onLiveIsoDepTag(isoDep)
        }
    }

    override fun onPause() {
        nfcController.disable(this)
        super.onPause()
    }

    private fun refreshPosture() {
        val flagSecure = (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        val posture = AndroidPostureChecker.inspect(
            context = this,
            nfcHardwarePresent = nfcController.hasNfcHardware,
            nfcEnabled = nfcController.isNfcEnabled,
            flagSecureEnabled = flagSecure
        )
        viewModel.updatePosture(posture)
    }
}
