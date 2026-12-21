package com.paulhidalgo.taptophone.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.paulhidalgo.taptophone.R
import com.paulhidalgo.taptophone.nfc.SimulatedScenario
import com.paulhidalgo.taptophone.ui.AppTab
import com.paulhidalgo.taptophone.ui.MainUiState
import com.paulhidalgo.taptophone.ui.TransportMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapToPhoneApp(
    state: MainUiState,
    onSelectTab: (AppTab) -> Unit,
    onToggleTheme: () -> Unit,
    onSelectMode: (TransportMode) -> Unit,
    onSelectScenario: (SimulatedScenario) -> Unit,
    onSelectAmount: (String) -> Unit,
    onRunSimulatedTap: () -> Unit,
    onClearSession: () -> Unit,
    onTogglePromptPreview: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.poc_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (state.darkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = "Toggle theme",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = state.activeTab == AppTab.TAP,
                    onClick = { onSelectTab(AppTab.TAP) },
                    icon = { Icon(Icons.Filled.Contactless, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_tap)) }
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.INSPECTOR,
                    onClick = { onSelectTab(AppTab.INSPECTOR) },
                    icon = { Icon(Icons.Filled.Terminal, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_trace)) }
                )
                NavigationBarItem(
                    selected = state.activeTab == AppTab.AI_SECURITY,
                    onClick = { onSelectTab(AppTab.AI_SECURITY) },
                    icon = { Icon(Icons.Filled.Psychology, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_ai)) }
                )
            }
        }
    ) { innerPadding ->
        when (state.activeTab) {
            AppTab.TAP -> TapConsoleScreen(
                state = state,
                onSelectMode = onSelectMode,
                onSelectScenario = onSelectScenario,
                onSelectAmount = onSelectAmount,
                onRunSimulatedTap = onRunSimulatedTap,
                onOpenInspector = { onSelectTab(AppTab.INSPECTOR) },
                onOpenAi = { onSelectTab(AppTab.AI_SECURITY) },
                onClearSession = onClearSession,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            AppTab.INSPECTOR -> TraceInspectorScreen(
                state = state,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            AppTab.AI_SECURITY -> AiSecurityScreen(
                state = state,
                onTogglePromptPreview = onTogglePromptPreview,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}
