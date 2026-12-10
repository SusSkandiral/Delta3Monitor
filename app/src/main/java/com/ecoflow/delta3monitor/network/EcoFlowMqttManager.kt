package com.ecoflow.delta3monitor.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttClient
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import java.util.UUID

class EcoFlowMqttManager {

    private var mqttClient: MqttClient? = null
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun connectAndSubscribe(
        cert: MqttCertification,
        sn: String,
        onTelemetryJson: (Map<String, JsonElement>) -> Unit,
        onConnectionChanged: (Boolean, String) -> Unit
    ) = withContext(Dispatchers.IO) {
        disconnect()
        runCatching {
            val brokerUri = "ssl://${cert.url}:${cert.port}"
            val clientId = "ANDROID_D3_${UUID.randomUUID().toString().take(8)}"
            val client = MqttClient(brokerUri, clientId, MemoryPersistence())
            val options = MqttConnectOptions().apply {
                userName = cert.username
                password = cert.password.toCharArray()
                isAutomaticReconnect = true
                isCleanSession = true
                connectionTimeout = 15
                keepAliveInterval = 45
            }

            client.setCallback(object : MqttCallbackExtended {
                override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                    val quotaTopic = "/open/${cert.username}/$sn/quota"
                    val statusTopic = "/open/${cert.username}/$sn/status"
                    runCatching {
                        client.subscribe(quotaTopic, 0)
                        client.subscribe(statusTopic, 0)
                    }
                    onConnectionChanged(true, if (reconnect) "MQTT переподключён" else "MQTT подключён")
                }

                override fun connectionLost(cause: Throwable?) {
                    onConnectionChanged(false, "MQTT соединение потеряно")
                }

                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    val payload = message?.payload?.toString(Charsets.UTF_8) ?: return
                    runCatching {
                        val obj = json.parseToJsonElement(payload).jsonObject
                        val params = obj["params"]?.jsonObject ?: obj
                        onTelemetryJson(params)
                    }
                }

                override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
            })

            client.connect(options)
            mqttClient = client
        }.onFailure { err ->
            onConnectionChanged(false, "Ошибка MQTT: ${err.message}")
        }
    }

    fun disconnect() {
        runCatching {
            mqttClient?.let {
                if (it.isConnected) it.disconnect()
                it.close()
            }
        }
        mqttClient = null
    }
}
