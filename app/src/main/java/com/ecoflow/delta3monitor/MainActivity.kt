package com.ecoflow.delta3monitor

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ecoflow.delta3monitor.service.PowerMonitorService
import com.ecoflow.delta3monitor.ui.DashboardScreen
import com.ecoflow.delta3monitor.ui.SetupScreen
import com.ecoflow.delta3monitor.ui.theme.Delta3Theme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val notificationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        PowerMonitorService.start(this)

        val repo = (application as Delta3App).repository

        setContent {
            Delta3Theme {
                val state by repo.state.collectAsState()
                val config by repo.connectionConfig.collectAsState()
                val outletConfigs by repo.outletConfigs.collectAsState()
                val scope = rememberCoroutineScope()

                var showSetup by remember(config.isSetupCompleted) {
                    mutableStateOf(!config.isSetupCompleted)
                }

                Box(modifier = Modifier.safeDrawingPadding()) {
                    if (showSetup) {
                        SetupScreen(
                            initialConfig = config,
                            onTestConnection = { testCfg -> repo.testConnection(testCfg) },
                            onSaveAndContinue = { savedCfg ->
                                scope.launch {
                                    repo.applyConnectionConfig(savedCfg)
                                    showSetup = false
                                }
                            }
                        )
                    } else {
                        DashboardScreen(
                            state = state,
                            outletConfigs = outletConfigs,
                            onOpenSetup = { showSetup = true },
                            onToggleAc = { repo.toggleAcOutput() },
                            onToggleUsb = { repo.toggleUsbOutput() },
                            onToggleDc12v = { repo.toggleDc12vOutput() },
                            onToggleXBoost = { repo.toggleXBoost() },
                            onToggleBeep = { repo.toggleBeep() },
                            onSetChargeLimits = { minS, maxS -> repo.setChargeLimits(minS, maxS) },
                            onSetAcChargeWatts = { w -> repo.setAcChargeWattsLimit(w) },
                            onSetTimers = { scr, unit -> repo.setTimers(scr, unit) },
                            onRenameOutlet = { idx, name -> scope.launch { repo.renameOutlet(idx, name) } },
                            onCaptureBaseline = { repo.captureBaselineForCalibration() },
                            onCalibrateOutlet = { idx -> scope.launch { repo.calibrateOutletDelta(idx) } },
                            onSaveSmartPlug = { plugCfg -> scope.launch { repo.updateSmartPlugConfig(plugCfg) } },
                            onSimulateOutageToggle = { repo.simulateGridOutageToggle() }
                        )
                    }
                }
            }
        }
    }
}
