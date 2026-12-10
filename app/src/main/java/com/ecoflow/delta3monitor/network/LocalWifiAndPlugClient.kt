package com.ecoflow.delta3monitor.network

import com.ecoflow.delta3monitor.model.AcOutletConfig
import com.ecoflow.delta3monitor.model.SmartPlugType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class LocalWifiAndPlugClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchLocalStationTelemetry(stationIp: String): Result<Map<String, JsonElement>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanIp = stationIp.trim().removePrefix("http://").removePrefix("https://")
                val request = Request.Builder()
                    .url("http://$cleanIp:8080/api/delta3/status")
                    .get()
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) error("Локальный HTTP ${resp.code}")
                    val body = resp.body?.string().orEmpty()
                    json.parseToJsonElement(body).jsonObject.toMap()
                }
            }
        }

    suspend fun fetchSmartPlugWatts(config: AcOutletConfig): Int? = withContext(Dispatchers.IO) {
        if (config.smartPlugType == SmartPlugType.NONE || config.smartPlugIp.isBlank()) {
            return@withContext null
        }
        val ip = config.smartPlugIp.trim().removePrefix("http://").removePrefix("https://")
        runCatching {
            when (config.smartPlugType) {
                SmartPlugType.SHELLY_GEN1 -> {
                    val req = Request.Builder().url("http://$ip/meter/0").get().build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        root["power"]?.jsonPrimitive?.doubleOrNull?.roundToInt()
                    }
                }
                SmartPlugType.SHELLY_GEN2 -> {
                    val req = Request.Builder().url("http://$ip/rpc/Switch.GetStatus?id=0").get().build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        root["apower"]?.jsonPrimitive?.doubleOrNull?.roundToInt()
                    }
                }
                SmartPlugType.TUYA_LOCAL_HTTP -> {
                    val req = Request.Builder()
                        .url("http://$ip/power")
                        .apply {
                            if (config.smartPlugToken.isNotBlank()) {
                                addHeader("Authorization", "Bearer ${config.smartPlugToken}")
                            }
                        }
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        root["watts"]?.jsonPrimitive?.doubleOrNull?.roundToInt()
                            ?: root["power"]?.jsonPrimitive?.doubleOrNull?.roundToInt()
                    }
                }
                SmartPlugType.NONE -> null
            }
        }.getOrNull()
    }
}
