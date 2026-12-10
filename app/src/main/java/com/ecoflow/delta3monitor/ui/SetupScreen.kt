package com.ecoflow.delta3monitor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ecoflow.delta3monitor.model.ApiRegion
import com.ecoflow.delta3monitor.model.ConnectionConfig
import com.ecoflow.delta3monitor.model.ConnectionMode
import com.ecoflow.delta3monitor.ui.theme.DeltaColors
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(
    initialConfig: ConnectionConfig,
    onTestConnection: suspend (ConnectionConfig) -> Result<String>,
    onSaveAndContinue: (ConnectionConfig) -> Unit
) {
    var mode by remember { mutableStateOf(initialConfig.mode) }
    var region by remember { mutableStateOf(initialConfig.region) }
    var accessKey by remember { mutableStateOf(initialConfig.accessKey) }
    var secretKey by remember { mutableStateOf(initialConfig.secretKey) }
    var sn by remember { mutableStateOf(initialConfig.deviceSn) }
    var localIp by remember { mutableStateOf(initialConfig.localStationIp) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var testIsError by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    fun buildConfig() = ConnectionConfig(
        mode = mode,
        region = region,
        accessKey = accessKey,
        secretKey = secretKey,
        deviceSn = sn,
        localStationIp = localIp,
        isSetupCompleted = true
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeltaColors.DeepPurpleBg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Подключение Delta 3",
            color = DeltaColors.TextWhite,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Выберите режим работы. Демо-режим работает сразу с живой симуляцией.",
            color = DeltaColors.TextLavender,
            fontSize = 14.sp
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeButton("Демо", mode == ConnectionMode.DEMO, Modifier.weight(1f)) { mode = ConnectionMode.DEMO }
            ModeButton("Open API", mode == ConnectionMode.CLOUD_OPEN_API, Modifier.weight(1f)) { mode = ConnectionMode.CLOUD_OPEN_API }
            ModeButton("Wi-Fi", mode == ConnectionMode.LOCAL_WIFI, Modifier.weight(1f)) { mode = ConnectionMode.LOCAL_WIFI }
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = DeltaColors.CardIndigo),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (mode) {
                    ConnectionMode.DEMO -> {
                        Text(
                            text = "Полная симуляция EcoFlow Delta 3: живой заряд, 4 розетки 220В, порты USB/DC и тест уведомлений об отключении света.",
                            color = DeltaColors.TextLavender,
                            fontSize = 14.sp
                        )
                    }
                    ConnectionMode.CLOUD_OPEN_API -> {
                        Text("Регион сервера:", color = DeltaColors.TextLavender, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ApiRegion.entries.forEach { r ->
                                OutlinedButton(onClick = { region = r }) {
                                    Text(
                                        r.name,
                                        color = if (region == r) DeltaColors.AccentGold else DeltaColors.TextLavender,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = accessKey,
                            onValueChange = { accessKey = it },
                            label = { Text("AccessKey") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = secretKey,
                            onValueChange = { secretKey = it },
                            label = { Text("SecretKey") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = sn,
                            onValueChange = { sn = it },
                            label = { Text("Серийный номер (SN)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    ConnectionMode.LOCAL_WIFI -> {
                        OutlinedTextField(
                            value = localIp,
                            onValueChange = { localIp = it },
                            label = { Text("Локальный IP станции в сети Wi-Fi") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            }
        }

        testStatus?.let { msg ->
            Text(
                text = msg,
                color = if (testIsError) DeltaColors.AlertRed else DeltaColors.SuccessGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }

        OutlinedButton(
            onClick = {
                scope.launch {
                    val res = onTestConnection(buildConfig())
                    testIsError = res.isFailure
                    testStatus = res.getOrElse { it.message ?: "Ошибка проверки" }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(18.dp)
        ) {
            Text("Проверить подключение", color = DeltaColors.AccentGold, fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = { onSaveAndContinue(buildConfig()) },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DeltaColors.AccentGold,
                contentColor = DeltaColors.DeepPurpleBg
            )
        ) {
            Text("Сохранить и открыть мониторинг", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ModeButton(title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) DeltaColors.AccentGold else DeltaColors.CardIndigo,
            contentColor = if (selected) DeltaColors.DeepPurpleBg else DeltaColors.TextLavender
        )
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}
