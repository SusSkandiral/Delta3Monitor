package com.ecoflow.delta3monitor.data

import android.content.Context
import com.ecoflow.delta3monitor.model.AcOutletConfig
import com.ecoflow.delta3monitor.model.AcOutletState
import com.ecoflow.delta3monitor.model.ConnectionConfig
import com.ecoflow.delta3monitor.model.ConnectionMode
import com.ecoflow.delta3monitor.model.Delta3State
import com.ecoflow.delta3monitor.model.HourlyUsagePoint
import com.ecoflow.delta3monitor.network.EcoFlowMqttManager
import com.ecoflow.delta3monitor.network.EcoFlowOpenApiClient
import com.ecoflow.delta3monitor.network.LocalWifiAndPlugClient
import com.ecoflow.delta3monitor.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

class Delta3Repository(private val context: Context) {

    val storage = PreferencesStorage(context)
    private val openApi = EcoFlowOpenApiClient()
    private val mqttManager = EcoFlowMqttManager()
    private val localClient = LocalWifiAndPlugClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(Delta3State(history24h = generateInitialHistory()))
    val state: StateFlow<Delta3State> = _state.asStateFlow()

    private val _connectionConfig = MutableStateFlow(ConnectionConfig())
    val connectionConfig: StateFlow<ConnectionConfig> = _connectionConfig.asStateFlow()

    private val _outletConfigs = MutableStateFlow(PreferencesStorage.defaultOutlets())
    val outletConfigs: StateFlow<List<AcOutletConfig>> = _outletConfigs.asStateFlow()

    private var loopJob: Job? = null
    private var previousTotalAcWatts: Int = 245

    init {
        scope.launch {
            _connectionConfig.value = storage.connectionConfigFlow.first()
            _outletConfigs.value = storage.outletConfigsFlow.first()
            val cached = storage.cachedStateFlow.first()
            if (cached.history24h.isEmpty()) {
                _state.value = cached.copy(history24h = generateInitialHistory())
            } else {
                _state.value = cached
            }
            restartLiveLoop()
        }
    }

    fun restartLiveLoop() {
        loopJob?.cancel()
        mqttManager.disconnect()
        loopJob = scope.launch {
            val cfg = _connectionConfig.value
            when (cfg.mode) {
                ConnectionMode.DEMO -> runDemoSimulationLoop()
                ConnectionMode.CLOUD_OPEN_API -> runCloudOpenApiLoop(cfg)
                ConnectionMode.LOCAL_WIFI -> runLocalWifiLoop(cfg)
            }
        }
    }

    suspend fun testConnection(cfg: ConnectionConfig): Result<String> {
        return when (cfg.mode) {
            ConnectionMode.DEMO -> Result.success("Демо-симуляция EcoFlow Delta 3 активна")
            ConnectionMode.CLOUD_OPEN_API -> {
                if (cfg.accessKey.isBlank() || cfg.secretKey.isBlank() || cfg.deviceSn.isBlank()) {
                    return Result.failure(IllegalArgumentException("Заполните AccessKey, SecretKey и SN"))
                }
                val cert = openApi.getMqttCertification(cfg.region, cfg.accessKey, cfg.secretKey)
                if (cert.isFailure) {
                    return Result.failure(cert.exceptionOrNull() ?: Exception("Ошибка сертификации"))
                }
                val quota = openApi.getAllQuota(cfg.region, cfg.accessKey, cfg.secretKey, cfg.deviceSn)
                if (quota.isSuccess) {
                    Result.success("Связь установлена! Получено параметров: ${quota.getOrNull()?.size ?: 0}")
                } else {
                    Result.failure(quota.exceptionOrNull() ?: Exception("Станция не отвечает"))
                }
            }
            ConnectionMode.LOCAL_WIFI -> {
                if (cfg.localStationIp.isBlank()) {
                    return Result.failure(IllegalArgumentException("Укажите локальный IP станции"))
                }
                val res = localClient.fetchLocalStationTelemetry(cfg.localStationIp)
                if (res.isSuccess) {
                    Result.success("Локальный Wi-Fi шлюз доступен (${cfg.localStationIp})")
                } else {
                    Result.failure(res.exceptionOrNull() ?: Exception("Локальный адрес недоступен"))
                }
            }
        }
    }

    suspend fun applyConnectionConfig(cfg: ConnectionConfig) {
        storage.saveConnectionConfig(cfg)
        _connectionConfig.value = cfg
        restartLiveLoop()
    }

    suspend fun renameOutlet(index: Int, newName: String) {
        val updated = _outletConfigs.value.map {
            if (it.index == index) it.copy(customName = newName.ifBlank { "Розетка $index" }) else it
        }
        _outletConfigs.value = updated
        storage.saveOutletConfigs(updated)
        refreshOutletsOnCurrentState()
    }

    suspend fun calibrateOutletDelta(index: Int): Int {
        val currentAc = _state.value.acOutputWatts
        val delta = max(5, currentAc - previousTotalAcWatts).let { d ->
            if (d <= 5) max(10, currentAc / 2) else d
        }
        val updated = _outletConfigs.value.map {
            if (it.index == index) it.copy(calibratedWatts = delta) else it
        }
        _outletConfigs.value = updated
        storage.saveOutletConfigs(updated)
        refreshOutletsOnCurrentState()
        return delta
    }

    fun captureBaselineForCalibration() {
        previousTotalAcWatts = _state.value.acOutputWatts
    }

    suspend fun updateSmartPlugConfig(updatedConfig: AcOutletConfig) {
        val updated = _outletConfigs.value.map {
            if (it.index == updatedConfig.index) updatedConfig else it
        }
        _outletConfigs.value = updated
        storage.saveOutletConfigs(updated)
        refreshOutletsOnCurrentState()
    }

    fun toggleAcOutput() = updateSwitch("acEnabled") { !it.acEnabled }
    fun toggleUsbOutput() = updateSwitch("usbEnabled") { !it.usbEnabled }
    fun toggleDc12vOutput() = updateSwitch("dc12vEnabled") { !it.dc12vEnabled }
    fun toggleXBoost() = updateSwitch("xBoostEnabled") { !it.xBoostEnabled }
    fun toggleBeep() = updateSwitch("beepEnabled") { !it.beepEnabled }

    fun setChargeLimits(minSoc: Int, maxSoc: Int) {
        val safeMin = minSoc.coerceIn(0, 50)
        val safeMax = maxSoc.coerceIn(50, 100)
        scope.launch {
            val cur = _state.value.copy(minDischargeSoc = safeMin, maxChargeSoc = safeMax)
            emitState(cur)
            sendCloudCommandIfNeeded(
                "WN511_SET_MIN_DSG_SOC",
                buildJsonObject { put("minDsgSoc", JsonPrimitive(safeMin)) }
            )
            sendCloudCommandIfNeeded(
                "WN511_SET_MAX_CHG_SOC",
                buildJsonObject { put("maxChgSoc", JsonPrimitive(safeMax)) }
            )
        }
    }

    fun setAcChargeWattsLimit(watts: Int) {
        val clamped = watts.coerceIn(200, 1500)
        scope.launch {
            val cur = _state.value.copy(acChargeWattsLimit = clamped)
            emitState(cur)
            sendCloudCommandIfNeeded(
                "WN511_SET_AC_CHG_POWER",
                buildJsonObject { put("chgWatts", JsonPrimitive(clamped)) }
            )
        }
    }

    fun setTimers(screenTimeoutSec: Int, unitTimeoutMin: Int) {
        scope.launch {
            val cur = _state.value.copy(
                screenTimeoutSec = screenTimeoutSec,
                unitTimeoutMin = unitTimeoutMin
            )
            emitState(cur)
            sendCloudCommandIfNeeded(
                "WN511_SET_STANDBY_TIME",
                buildJsonObject {
                    put("lcdOffTime", JsonPrimitive(screenTimeoutSec))
                    put("standbyMin", JsonPrimitive(unitTimeoutMin))
                }
            )
        }
    }

    fun simulateGridOutageToggle() {
        scope.launch {
            val cur = _state.value
            val nextGrid = !cur.isGridOnline
            val nextAcIn = if (nextGrid) cur.acChargeWattsLimit.coerceAtMost(750) else 0
            val nextTotalIn = nextAcIn + cur.solarInputWatts
            emitState(
                cur.copy(
                    isGridOnline = nextGrid,
                    acInputWatts = nextAcIn,
                    totalInputWatts = nextTotalIn,
                    isCharging = nextTotalIn > cur.totalOutputWatts
                )
            )
        }
    }

    private fun updateSwitch(field: String, toggle: (Delta3State) -> Boolean) {
        scope.launch {
            val cur = _state.value
            val newVal = toggle(cur)
            val updated = when (field) {
                "acEnabled" -> cur.copy(acEnabled = newVal)
                "usbEnabled" -> cur.copy(usbEnabled = newVal)
                "dc12vEnabled" -> cur.copy(dc12vEnabled = newVal)
                "xBoostEnabled" -> cur.copy(xBoostEnabled = newVal)
                "beepEnabled" -> cur.copy(beepEnabled = newVal)
                else -> cur
            }
            emitState(updated)
            val cmdCode = when (field) {
                "acEnabled" -> "WN511_SET_AC_OUT_ENABLED"
                "usbEnabled" -> "WN511_SET_USB_OUT_ENABLED"
                "dc12vEnabled" -> "WN511_SET_DC_OUT_ENABLED"
                "xBoostEnabled" -> "WN511_SET_XBOOST"
                "beepEnabled" -> "WN511_SET_BEEP"
                else -> return@launch
            }
            sendCloudCommandIfNeeded(
                cmdCode,
                buildJsonObject { put("enabled", JsonPrimitive(if (newVal) 1 else 0)) }
            )
        }
    }

    private suspend fun sendCloudCommandIfNeeded(cmdCode: String, params: kotlinx.serialization.json.JsonObject) {
        val cfg = _connectionConfig.value
        if (cfg.mode == ConnectionMode.CLOUD_OPEN_API && cfg.accessKey.isNotBlank()) {
            openApi.setDeviceCommand(cfg.region, cfg.accessKey, cfg.secretKey, cfg.deviceSn, cmdCode, params)
        }
    }

    private suspend fun runDemoSimulationLoop() {
        var tick = 0
        while (true) {
            val cur = _state.value
            val cfgs = _outletConfigs.value

            val w1 = if (cur.acEnabled) (110 + Random.nextInt(-8, 15)) else 0
            val w2 = if (cur.acEnabled) (68 + Random.nextInt(-5, 9)) else 0
            val w3 = if (cur.acEnabled) (42 + Random.nextInt(-6, 12)) else 0
            val w4 = if (cur.acEnabled) (10 + Random.nextInt(-2, 4)) else 0
            val acOut = w1 + w2 + w3 + w4

            val c1 = if (cur.usbEnabled) (42 + Random.nextInt(-3, 6)) else 0
            val c2 = if (cur.usbEnabled) (12 + Random.nextInt(-1, 3)) else 0
            val a1 = if (cur.usbEnabled) 8 else 0
            val a2 = if (cur.usbEnabled) (if (tick % 4 == 0) 5 else 0) else 0
            val dc12 = if (cur.dc12vEnabled) (8 + Random.nextInt(0, 3)) else 0

            val totalOut = acOut + c1 + c2 + a1 + a2 + dc12
            val acIn = if (cur.isGridOnline) {
                if (cur.batterySoc < cur.maxChargeSoc) cur.acChargeWattsLimit.coerceAtMost(680 + Random.nextInt(-20, 25))
                else totalOut
            } else 0
            val totalIn = acIn + cur.solarInputWatts

            var soc = cur.batterySoc
            if (tick % 12 == 0) {
                soc = if (totalIn > totalOut && soc < cur.maxChargeSoc) (soc + 1)
                else if (totalOut > totalIn && soc > cur.minDischargeSoc) (soc - 1)
                else soc
            }

            val netPower = (totalIn - totalOut)
            val capacityWh = 1024.0
            val remainMin = if (netPower > 20) {
                (((cur.maxChargeSoc - soc).coerceAtLeast(1) / 100.0) * capacityWh / netPower * 60.0).roundToInt()
            } else {
                (((soc - cur.minDischargeSoc).coerceAtLeast(1) / 100.0) * capacityWh / max(25, totalOut - totalIn) * 60.0).roundToInt()
            }.coerceIn(15, 5999)

            val demoOutlets = listOf(
                AcOutletState(1, cfgs.getOrNull(0)?.customName ?: "Холодильник", w1, w1 > 0, "Демо"),
                AcOutletState(2, cfgs.getOrNull(1)?.customName ?: "Котёл", w2, w2 > 0, "Демо"),
                AcOutletState(3, cfgs.getOrNull(2)?.customName ?: "Ноутбук", w3, w3 > 0, "Демо"),
                AcOutletState(4, cfgs.getOrNull(3)?.customName ?: "Освещение", w4, w4 > 0, "Демо")
            )

            emitState(
                cur.copy(
                    isConnected = true,
                    connectionMode = ConnectionMode.DEMO,
                    statusText = if (cur.isGridOnline) "Демо • От сети 220В" else "Демо • От батареи",
                    batterySoc = soc,
                    remainMinutes = remainMin,
                    isCharging = totalIn > totalOut,
                    totalInputWatts = totalIn,
                    acInputWatts = acIn,
                    totalOutputWatts = totalOut,
                    acOutputWatts = acOut,
                    usbC1Watts = c1,
                    usbC2Watts = c2,
                    usbA1Watts = a1,
                    usbA2Watts = a2,
                    dc12vWatts = dc12,
                    outlets = demoOutlets,
                    lastUpdatedEpochMs = System.currentTimeMillis()
                )
            )
            tick++
            delay(3000)
        }
    }

    private suspend fun runCloudOpenApiLoop(cfg: ConnectionConfig) {
        val certResult = openApi.getMqttCertification(cfg.region, cfg.accessKey, cfg.secretKey)
        certResult.onSuccess { cert ->
            mqttManager.connectAndSubscribe(
                cert = cert,
                sn = cfg.deviceSn,
                onTelemetryJson = { params ->
                    scope.launch { mergeTelemetryMap(params, ConnectionMode.CLOUD_OPEN_API, "MQTT Live") }
                },
                onConnectionChanged = { connected, msg ->
                    scope.launch {
                        emitState(_state.value.copy(isConnected = connected, statusText = msg))
                    }
                }
            )
        }

        while (true) {
            val quota = openApi.getAllQuota(cfg.region, cfg.accessKey, cfg.secretKey, cfg.deviceSn)
            quota.onSuccess { map ->
                mergeTelemetryMap(map, ConnectionMode.CLOUD_OPEN_API, "Open API + MQTT")
            }.onFailure { err ->
                emitState(_state.value.copy(isConnected = false, statusText = "API: ${err.message}"))
            }
            delay(10_000)
        }
    }

    private suspend fun runLocalWifiLoop(cfg: ConnectionConfig) {
        while (true) {
            val res = localClient.fetchLocalStationTelemetry(cfg.localStationIp)
            res.onSuccess { map ->
                mergeTelemetryMap(map, ConnectionMode.LOCAL_WIFI, "Wi-Fi ${cfg.localStationIp}")
            }.onFailure { err ->
                emitState(_state.value.copy(isConnected = false, statusText = "Wi-Fi: ${err.message}"))
            }
            delay(4_000)
        }
    }

    private suspend fun refreshOutletsOnCurrentState() {
        val cur = _state.value
        val plugs = pollSmartPlugs()
        val allocated = OutletLoadAllocator.allocate(
            totalAcWatts = cur.acOutputWatts,
            acEnabled = cur.acEnabled,
            configs = _outletConfigs.value,
            smartPlugReadings = plugs
        )
        emitState(cur.copy(outlets = allocated))
    }

    private suspend fun pollSmartPlugs(): Map<Int, Int?> {
        val map = mutableMapOf<Int, Int?>()
        for (cfg in _outletConfigs.value) {
            map[cfg.index] = localClient.fetchSmartPlugWatts(cfg)
        }
        return map
    }

    private suspend fun mergeTelemetryMap(
        map: Map<String, JsonElement>,
        mode: ConnectionMode,
        statusLabel: String
    ) {
        fun intOf(vararg keys: String): Int? {
            for (k in keys) {
                val v = map[k]?.jsonPrimitive
                val parsed = v?.intOrNull ?: v?.doubleOrNull?.roundToInt()
                if (parsed != null) return parsed
            }
            return null
        }

        val cur = _state.value
        val soc = intOf("bms_bmsStatus.soc", "pd.soc", "soc", "cmsBattSoc") ?: cur.batterySoc
        val acIn = intOf("inv.inputWatts", "pd.acInWatts", "powInSumW", "acInWatts") ?: cur.acInputWatts
        val solarIn = intOf("mppt.inWatts", "pd.pvInWatts", "pvInWatts") ?: cur.solarInputWatts
        val totalIn = intOf("pd.wattsInSum", "powInSumW") ?: (acIn + solarIn)
        val acOut = intOf("inv.outputWatts", "pd.acOutWatts", "acOutWatts") ?: cur.acOutputWatts
        val totalOut = intOf("pd.wattsOutSum", "powOutSumW") ?: cur.totalOutputWatts
        val remain = intOf("pd.remainTime", "bms_emsStatus.chgRemainTime", "bms_emsStatus.dsgRemainTime", "remainTime")
            ?: cur.remainMinutes
        val temp = intOf("bms_bmsStatus.temp", "pd.temp", "temp") ?: cur.batteryTempC

        val c1 = intOf("pd.typec1Watts", "typec1Watts") ?: cur.usbC1Watts
        val c2 = intOf("pd.typec2Watts", "typec2Watts") ?: cur.usbC2Watts
        val a1 = intOf("pd.usb1Watts", "usb1Watts") ?: cur.usbA1Watts
        val a2 = intOf("pd.usb2Watts", "usb2Watts") ?: cur.usbA2Watts
        val dc12 = intOf("pd.carWatts", "carWatts") ?: cur.dc12vWatts

        val acOn = intOf("inv.cfgAcEnabled", "cfgAcEnabled")?.let { it == 1 } ?: cur.acEnabled
        val usbOn = intOf("pd.dcOutState", "usbEnabled")?.let { it == 1 } ?: cur.usbEnabled
        val dcOn = intOf("pd.carState", "carState")?.let { it == 1 } ?: cur.dc12vEnabled

        val plugs = pollSmartPlugs()
        val outlets = OutletLoadAllocator.allocate(acOut, acOn, _outletConfigs.value, plugs)

        emitState(
            cur.copy(
                isConnected = true,
                connectionMode = mode,
                statusText = statusLabel,
                batterySoc = soc.coerceIn(0, 100),
                remainMinutes = remain.coerceAtLeast(1),
                isGridOnline = acIn > 0,
                isCharging = totalIn > totalOut,
                batteryTempC = temp,
                totalInputWatts = totalIn,
                acInputWatts = acIn,
                solarInputWatts = solarIn,
                totalOutputWatts = totalOut,
                acOutputWatts = acOut,
                acEnabled = acOn,
                usbEnabled = usbOn,
                dc12vEnabled = dcOn,
                usbC1Watts = c1,
                usbC2Watts = c2,
                usbA1Watts = a1,
                usbA2Watts = a2,
                dc12vWatts = dc12,
                outlets = outlets,
                lastUpdatedEpochMs = System.currentTimeMillis()
            )
        )
    }

    private suspend fun emitState(newState: Delta3State) {
        _state.value = newState
        storage.saveCachedState(newState)
        WidgetUpdater.updateAllWidgets(context)
    }

    private fun generateInitialHistory(): List<HourlyUsagePoint> {
        val base = listOf(180, 165, 160, 155, 170, 210, 290, 340, 310, 260, 240, 285)
        return base.mapIndexed { idx, outW ->
            HourlyUsagePoint(
                hourLabel = "${(idx * 2).toString().padStart(2, '0')}:00",
                outputWatts = outW,
                inputWatts = if (idx % 3 == 0) 620 else 300
            )
        }
    }
}
