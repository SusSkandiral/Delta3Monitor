package com.ecoflow.delta3monitor.model

import kotlinx.serialization.Serializable

enum class ConnectionMode {
    DEMO,
    CLOUD_OPEN_API,
    LOCAL_WIFI
}

enum class ApiRegion(val label: String, val baseUrl: String) {
    EU("Европа (api-e.ecoflow.com)", "https://api-e.ecoflow.com"),
    US("США (api-a.ecoflow.com)", "https://api-a.ecoflow.com"),
    GLOBAL("Global (api.ecoflow.com)", "https://api.ecoflow.com")
}

enum class SmartPlugType {
    NONE,
    SHELLY_GEN1,
    SHELLY_GEN2,
    TUYA_LOCAL_HTTP
}

@Serializable
data class AcOutletConfig(
    val index: Int,
    val customName: String,
    val calibratedWatts: Int = 0,
    val smartPlugType: SmartPlugType = SmartPlugType.NONE,
    val smartPlugIp: String = "",
    val smartPlugToken: String = ""
)

@Serializable
data class AcOutletState(
    val index: Int,
    val name: String,
    val watts: Int,
    val isActive: Boolean,
    val sourceLabel: String
)

@Serializable
data class HourlyUsagePoint(
    val hourLabel: String,
    val outputWatts: Int,
    val inputWatts: Int
)

@Serializable
data class ConnectionConfig(
    val mode: ConnectionMode = ConnectionMode.DEMO,
    val region: ApiRegion = ApiRegion.EU,
    val accessKey: String = "",
    val secretKey: String = "",
    val deviceSn: String = "EF-D3-DEMO-001",
    val localStationIp: String = "192.168.1.55",
    val isSetupCompleted: Boolean = false
)

@Serializable
data class Delta3State(
    val isConnected: Boolean = true,
    val connectionMode: ConnectionMode = ConnectionMode.DEMO,
    val statusText: String = "Демо-режим",
    val batterySoc: Int = 84,
    val remainMinutes: Int = 342,
    val isCharging: Boolean = true,
    val isGridOnline: Boolean = true,
    val batteryTempC: Int = 27,

    val totalInputWatts: Int = 620,
    val acInputWatts: Int = 620,
    val solarInputWatts: Int = 0,
    val totalOutputWatts: Int = 318,
    val acOutputWatts: Int = 245,

    val acEnabled: Boolean = true,
    val usbEnabled: Boolean = true,
    val dc12vEnabled: Boolean = true,

    val usbC1Watts: Int = 45,
    val usbC2Watts: Int = 12,
    val usbA1Watts: Int = 8,
    val usbA2Watts: Int = 0,
    val dc12vWatts: Int = 8,

    val outlets: List<AcOutletState> = listOf(
        AcOutletState(1, "Холодильник", 118, true, "Демо"),
        AcOutletState(2, "Котёл", 72, true, "Демо"),
        AcOutletState(3, "Ноутбук", 45, true, "Демо"),
        AcOutletState(4, "Освещение", 10, true, "Демо")
    ),

    val minDischargeSoc: Int = 10,
    val maxChargeSoc: Int = 90,
    val acChargeWattsLimit: Int = 800,
    val xBoostEnabled: Boolean = true,
    val beepEnabled: Boolean = false,
    val screenTimeoutSec: Int = 300,
    val unitTimeoutMin: Int = 0,

    val history24h: List<HourlyUsagePoint> = emptyList(),
    val lastUpdatedEpochMs: Long = System.currentTimeMillis()
) {
    fun formatRemainTime(): String {
        val h = remainMinutes / 60
        val m = remainMinutes % 60
        return if (h > 0) "$h ч $m мин" else "$m мин"
    }
}
