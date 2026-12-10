package com.ecoflow.delta3monitor.network

import com.ecoflow.delta3monitor.model.ApiRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import java.util.TreeMap
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

data class MqttCertification(
    val url: String,
    val port: Int,
    val username: String,
    val password: String
)

class EcoFlowOpenApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    private fun hmacSha256Hex(data: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        val keySpec = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256")
        mac.init(keySpec)
        val raw = mac.doFinal(data.toByteArray(Charsets.UTF_8))
        return raw.joinToString("") { "%02x".format(it) }
    }

    private fun buildSignedHeaders(
        accessKey: String,
        secretKey: String,
        params: Map<String, String> = emptyMap()
    ): Map<String, String> {
        val nonce = (100000 + random.nextInt(900000)).toString()
        val timestamp = System.currentTimeMillis().toString()

        val sortedParams = TreeMap<String, String>(params)
        val paramPart = if (sortedParams.isNotEmpty()) {
            sortedParams.entries.joinToString("&") { "${it.key}=${it.value}" } + "&"
        } else {
            ""
        }
        val signPayload = "${paramPart}accessKey=$accessKey&nonce=$nonce&timestamp=$timestamp"
        val sign = hmacSha256Hex(signPayload, secretKey)

        return mapOf(
            "accessKey" to accessKey,
            "nonce" to nonce,
            "timestamp" to timestamp,
            "sign" to sign,
            "Content-Type" to "application/json;charset=UTF-8"
        )
    }

    private fun flattenJson(prefix: String, element: JsonElement, out: TreeMap<String, String>) {
        when (element) {
            is JsonObject -> {
                element.entries.forEach { (k, v) ->
                    val nextKey = if (prefix.isEmpty()) k else "$prefix.$k"
                    flattenJson(nextKey, v, out)
                }
            }
            is JsonPrimitive -> {
                out[prefix] = element.content
            }
            else -> {
                out[prefix] = element.toString()
            }
        }
    }

    suspend fun getMqttCertification(
        region: ApiRegion,
        accessKey: String,
        secretKey: String
    ): Result<MqttCertification> = withContext(Dispatchers.IO) {
        runCatching {
            val headers = buildSignedHeaders(accessKey, secretKey)
            val reqBuilder = Request.Builder()
                .url("${region.baseUrl}/iot-open/sign/certification")
                .get()
            headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val root = json.parseToJsonElement(body).jsonObject
                val code = root["code"]?.jsonPrimitive?.content ?: "-1"
                if (code != "0") error(root["message"]?.jsonPrimitive?.content ?: "Ошибка API $code")
                val data = root["data"]?.jsonObject ?: error("Пустой блок data")
                MqttCertification(
                    url = data["url"]?.jsonPrimitive?.content ?: "mqtt-e.ecoflow.com",
                    port = data["port"]?.jsonPrimitive?.intOrNull ?: 8883,
                    username = data["certificateAccount"]?.jsonPrimitive?.content ?: "",
                    password = data["certificatePassword"]?.jsonPrimitive?.content ?: ""
                )
            }
        }
    }

    suspend fun getAllQuota(
        region: ApiRegion,
        accessKey: String,
        secretKey: String,
        sn: String
    ): Result<Map<String, JsonElement>> = withContext(Dispatchers.IO) {
        runCatching {
            val headers = buildSignedHeaders(accessKey, secretKey, mapOf("sn" to sn))
            val reqBuilder = Request.Builder()
                .url("${region.baseUrl}/iot-open/sign/device/quota/all?sn=$sn")
                .get()
            headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $body")
                val root = json.parseToJsonElement(body).jsonObject
                val code = root["code"]?.jsonPrimitive?.content ?: "-1"
                if (code != "0") error(root["message"]?.jsonPrimitive?.content ?: "Ошибка API $code")
                root["data"]?.jsonObject?.toMap() ?: emptyMap()
            }
        }
    }

    suspend fun setDeviceCommand(
        region: ApiRegion,
        accessKey: String,
        secretKey: String,
        sn: String,
        cmdCode: String,
        params: JsonObject
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("id", JsonPrimitive(System.currentTimeMillis()))
                put("version", JsonPrimitive("1.0"))
                put("sn", JsonPrimitive(sn))
                put("cmdCode", JsonPrimitive(cmdCode))
                put("params", params)
            }
            val flat = TreeMap<String, String>()
            flattenJson("", payload, flat)
            val headers = buildSignedHeaders(accessKey, secretKey, flat)

            val body = payload.toString().toRequestBody("application/json".toMediaType())
            val reqBuilder = Request.Builder()
                .url("${region.baseUrl}/iot-open/sign/device/quota")
                .put(body)
            headers.forEach { (k, v) -> reqBuilder.addHeader(k, v) }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val respStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: $respStr")
                val root = json.parseToJsonElement(respStr).jsonObject
                val code = root["code"]?.jsonPrimitive?.content ?: "-1"
                if (code != "0") error(root["message"]?.jsonPrimitive?.content ?: "Ошибка команды $code")
            }
        }
    }
}
