package com.ecoflow.delta3monitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ecoflow.delta3monitor.model.AcOutletConfig
import com.ecoflow.delta3monitor.model.AcOutletState
import com.ecoflow.delta3monitor.model.ConnectionMode
import com.ecoflow.delta3monitor.model.Delta3State
import com.ecoflow.delta3monitor.model.HourlyUsagePoint
import com.ecoflow.delta3monitor.model.SmartPlugType
import com.ecoflow.delta3monitor.ui.theme.DeltaColors
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: Delta3State,
    outletConfigs: List<AcOutletConfig>,
    onOpenSetup: () -> Unit,
    onToggleAc: () -> Unit,
    onToggleUsb: () -> Unit,
    onToggleDc12v: () -> Unit,
    onToggleXBoost: () -> Unit,
    onToggleBeep: () -> Unit,
    onSetChargeLimits: (Int, Int) -> Unit,
    onSetAcChargeWatts: (Int) -> Unit,
    onSetTimers: (Int, Int) -> Unit,
    onRenameOutlet: (Int, String) -> Unit,
    onCaptureBaseline: () -> Unit,
    onCalibrateOutlet: (Int) -> Unit,
    onSaveSmartPlug: (AcOutletConfig) -> Unit,
    onSimulateOutageToggle: () -> Unit
) {
    var editingOutlet by remember { mutableStateOf<AcOutletConfig?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DeltaColors.DeepPurpleBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EcoFlow Delta 3",
                        color = DeltaColors.TextWhite,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.statusText,
                        color = if (state.isGridOnline) DeltaColors.SuccessGreen else DeltaColors.AlertRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                if (state.connectionMode == ConnectionMode.DEMO) {
                    OutlinedButton(
                        onClick = onSimulateOutageToggle,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (state.isGridOnline) "Тест откл." else "Вернуть свет",
                            color = DeltaColors.AccentGold,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                IconButton(
                    onClick = onOpenSetup,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(DeltaColors.CardIndigo)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Настройки подключения", tint = DeltaColors.AccentGold)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = DeltaColors.CardIndigo),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.batterySoc}%",
                                color = DeltaColors.AccentGold,
                                fontSize = 52.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = if (state.isCharging) "До 100%: ${state.formatRemainTime()}"
                                else "Осталось: ${state.formatRemainTime()}",
                                color = DeltaColors.TextLavender,
                                fontSize = 14.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (state.isGridOnline) Icons.Rounded.Bolt else Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = if (state.isGridOnline) DeltaColors.AccentGold else DeltaColors.AlertRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (state.isGridOnline) "Сеть 220В ОК" else "Нет сети 220В",
                                    color = if (state.isGridOnline) DeltaColors.TextWhite else DeltaColors.AlertRed,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.Thermostat,
                                    contentDescription = null,
                                    tint = DeltaColors.TextLavender,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = " ${state.batteryTempC}°C",
                                    color = DeltaColors.TextLavender,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { state.batterySoc / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = DeltaColors.AccentGold,
                        trackColor = DeltaColors.DeepPurpleBg
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PowerSummaryBox("Вход (Input)", "${state.totalInputWatts} Вт", "Сеть ${state.acInputWatts} • Солнце ${state.solarInputWatts}", Modifier.weight(1f))
                        PowerSummaryBox("Выход (Output)", "${state.totalOutputWatts} Вт", "AC ${state.acOutputWatts} Вт", Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupToggleButton("AC 220В", state.acEnabled, Icons.Rounded.ElectricalServices, onToggleAc, Modifier.weight(1f))
                GroupToggleButton("USB", state.usbEnabled, Icons.Rounded.Usb, onToggleUsb, Modifier.weight(1f))
                GroupToggleButton("12V DC", state.dc12vEnabled, Icons.Rounded.PowerSettingsNew, onToggleDc12v, Modifier.weight(1f))
            }
        }

        item {
            Text(
                text = "Розетки 220В (1–4)",
                color = DeltaColors.TextWhite,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.outlets.getOrNull(0)?.let { o ->
                        OutletCard(o, Modifier.weight(1f)) {
                            editingOutlet = outletConfigs.firstOrNull { it.index == o.index }
                        }
                    }
                    state.outlets.getOrNull(1)?.let { o ->
                        OutletCard(o, Modifier.weight(1f)) {
                            editingOutlet = outletConfigs.firstOrNull { it.index == o.index }
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.outlets.getOrNull(2)?.let { o ->
                        OutletCard(o, Modifier.weight(1f)) {
                            editingOutlet = outletConfigs.firstOrNull { it.index == o.index }
                        }
                    }
                    state.outlets.getOrNull(3)?.let { o ->
                        OutletCard(o, Modifier.weight(1f)) {
                            editingOutlet = outletConfigs.firstOrNull { it.index == o.index }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DeltaColors.CardIndigo),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Порты USB и 12V DC", color = DeltaColors.TextWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    PortRow("Type-C 1", state.usbC1Watts)
                    PortRow("Type-C 2", state.usbC2Watts)
                    PortRow("USB-A 1", state.usbA1Watts)
                    PortRow("USB-A 2", state.usbA2Watts)
                    PortRow("Автомобильный выход 12В (DC)", state.dc12vWatts)
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = DeltaColors.CardIndigo),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("График потребления за 24 часа", color = DeltaColors.TextWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Usage24hChart(state.history24h)
                }
            }
        }

        item {
            EcoFlowControlsCard(
                state = state,
                onSetChargeLimits = onSetChargeLimits,
                onSetAcChargeWatts = onSetAcChargeWatts,
                onToggleXBoost = onToggleXBoost,
                onToggleBeep = onToggleBeep,
                onSetTimers = onSetTimers
            )
        }
    }

    editingOutlet?.let { cfg ->
        OutletConfigDialog(
            config = cfg,
            onDismiss = { editingOutlet = null },
            onRename = { newName -> onRenameOutlet(cfg.index, newName) },
            onCaptureBaseline = onCaptureBaseline,
            onCalibrateDelta = { onCalibrateOutlet(cfg.index) },
            onSaveSmartPlug = { updated ->
                onSaveSmartPlug(updated)
                editingOutlet = null
            }
        )
    }
}

@Composable
private fun PowerSummaryBox(title: String, value: String, subtitle: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(DeltaColors.DeepPurpleBg)
            .padding(12.dp)
    ) {
        Text(title, color = DeltaColors.TextLavender, fontSize = 12.sp)
        Text(value, color = DeltaColors.AccentGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = DeltaColors.TextLavender, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun GroupToggleButton(
    label: String,
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (active) DeltaColors.AccentGold else DeltaColors.CardIndigo,
            contentColor = if (active) DeltaColors.DeepPurpleBg else DeltaColors.TextLavender
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun OutletCard(outlet: AcOutletState, modifier: Modifier, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DeltaColors.CardIndigo),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (outlet.isActive) DeltaColors.AccentGold else DeltaColors.DividerPurple)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Розетка ${outlet.index}",
                    color = DeltaColors.TextLavender,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Rounded.Edit, contentDescription = "Настроить", tint = DeltaColors.TextLavender, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = outlet.name,
                color = DeltaColors.TextWhite,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${outlet.watts} Вт",
                color = if (outlet.isActive) DeltaColors.AccentGold else DeltaColors.TextLavender,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = outlet.sourceLabel,
                color = DeltaColors.TextLavender,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun PortRow(name: String, watts: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DeltaColors.DeepPurpleBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = DeltaColors.TextLavender, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            text = "$watts Вт",
            color = if (watts > 0) DeltaColors.AccentGold else DeltaColors.TextWhite,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Usage24hChart(points: List<HourlyUsagePoint>) {
    if (points.isEmpty()) return
    val maxW = (points.maxOfOrNull { it.outputWatts } ?: 400).coerceAtLeast(100).toFloat()

    Column {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()

            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = size.height - (pt.outputWatts / maxW) * (size.height - 16f)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                if (idx == points.lastIndex) {
                    fillPath.lineTo(x, size.height)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x55FFD600), Color(0x00140D24))
                )
            )
            drawPath(
                path = linePath,
                color = DeltaColors.AccentGold,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = size.height - (pt.outputWatts / maxW) * (size.height - 16f)
                drawCircle(color = DeltaColors.AccentAmber, radius = 6f, center = Offset(x, y))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.first().hourLabel, color = DeltaColors.TextLavender, fontSize = 11.sp)
            Text("Пик: ${maxW.roundToInt()} Вт", color = DeltaColors.AccentGold, fontSize = 11.sp)
            Text(points.last().hourLabel, color = DeltaColors.TextLavender, fontSize = 11.sp)
        }
    }
}

@Composable
private fun EcoFlowControlsCard(
    state: Delta3State,
    onSetChargeLimits: (Int, Int) -> Unit,
    onSetAcChargeWatts: (Int) -> Unit,
    onToggleXBoost: () -> Unit,
    onToggleBeep: () -> Unit,
    onSetTimers: (Int, Int) -> Unit
) {
    var minSoc by remember(state.minDischargeSoc) { mutableFloatStateOf(state.minDischargeSoc.toFloat()) }
    var maxSoc by remember(state.maxChargeSoc) { mutableFloatStateOf(state.maxChargeSoc.toFloat()) }
    var acChargeW by remember(state.acChargeWattsLimit) { mutableFloatStateOf(state.acChargeWattsLimit.toFloat()) }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = DeltaColors.CardIndigo),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Параметры станции", color = DeltaColors.TextWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)

            Text("Лимит разряда: ${minSoc.roundToInt()}%  •  Лимит заряда: ${maxSoc.roundToInt()}%", color = DeltaColors.TextLavender, fontSize = 13.sp)
            Slider(
                value = minSoc,
                onValueChange = { minSoc = it },
                onValueChangeFinished = { onSetChargeLimits(minSoc.roundToInt(), maxSoc.roundToInt()) },
                valueRange = 0f..40f,
                colors = SliderDefaults.colors(thumbColor = DeltaColors.AccentGold, activeTrackColor = DeltaColors.AccentGold)
            )
            Slider(
                value = maxSoc,
                onValueChange = { maxSoc = it },
                onValueChangeFinished = { onSetChargeLimits(minSoc.roundToInt(), maxSoc.roundToInt()) },
                valueRange = 60f..100f,
                colors = SliderDefaults.colors(thumbColor = DeltaColors.AccentGold, activeTrackColor = DeltaColors.AccentGold)
            )

            Text("Мощность зарядки от 220В: ${acChargeW.roundToInt()} Вт", color = DeltaColors.TextLavender, fontSize = 13.sp)
            Slider(
                value = acChargeW,
                onValueChange = { acChargeW = it },
                onValueChangeFinished = { onSetAcChargeWatts(acChargeW.roundToInt()) },
                valueRange = 200f..1500f,
                steps = 12,
                colors = SliderDefaults.colors(thumbColor = DeltaColors.AccentGold, activeTrackColor = DeltaColors.AccentGold)
            )

            SettingSwitchRow("Режим X-Boost", state.xBoostEnabled, onToggleXBoost)
            SettingSwitchRow("Звуковой сигнал (Beep)", state.beepEnabled, onToggleBeep)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val next = if (state.screenTimeoutSec >= 300) 60 else 300
                        onSetTimers(next, state.unitTimeoutMin)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Экран: ${state.screenTimeoutSec}с", color = DeltaColors.TextWhite, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val next = if (state.unitTimeoutMin == 0) 60 else 0
                        onSetTimers(state.screenTimeoutSec, next)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (state.unitTimeoutMin == 0) "Станция: Не откл." else "Станция: ${state.unitTimeoutMin}м",
                        color = DeltaColors.TextWhite,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(title: String, checked: Boolean, onToggle: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = DeltaColors.TextWhite, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeltaColors.DeepPurpleBg,
                checkedTrackColor = DeltaColors.AccentGold
            )
        )
    }
}

@Composable
private fun OutletConfigDialog(
    config: AcOutletConfig,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onCaptureBaseline: () -> Unit,
    onCalibrateDelta: () -> Unit,
    onSaveSmartPlug: (AcOutletConfig) -> Unit
) {
    var name by remember { mutableStateOf(config.customName) }
    var plugIp by remember { mutableStateOf(config.smartPlugIp) }
    var plugType by remember { mutableStateOf(config.smartPlugType) }
    var calibratedMsg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeltaColors.CardIndigo,
        title = { Text("Розетка ${config.index}", color = DeltaColors.TextWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название прибора") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        onCaptureBaseline()
                        calibratedMsg = "База зафиксирована. Включите прибор."
                    }) {
                        Text("1. База", fontSize = 11.sp, color = DeltaColors.TextLavender)
                    }
                    Button(
                        onClick = {
                            onCalibrateDelta()
                            calibratedMsg = "Нагрузка запомнена по дельте!"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeltaColors.AccentGold, contentColor = DeltaColors.DeepPurpleBg)
                    ) {
                        Text("2. Запомнить нагрузку", fontSize = 11.sp)
                    }
                }
                if (calibratedMsg.isNotEmpty()) {
                    Text(calibratedMsg, color = DeltaColors.SuccessGreen, fontSize = 12.sp)
                }

                Text("Умная розетка (опционально):", color = DeltaColors.TextLavender, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        SmartPlugType.NONE to "Нет",
                        SmartPlugType.SHELLY_GEN1 to "Shelly",
                        SmartPlugType.TUYA_LOCAL_HTTP to "Tuya"
                    ).forEach { (type, label) ->
                        OutlinedButton(
                            onClick = { plugType = type },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                label,
                                color = if (plugType == type) DeltaColors.AccentGold else DeltaColors.TextLavender,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
                if (plugType != SmartPlugType.NONE) {
                    OutlinedTextField(
                        value = plugIp,
                        onValueChange = { plugIp = it },
                        label = { Text("IP умной розетки (напр. 192.168.1.80)") },
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRename(name)
                    onSaveSmartPlug(config.copy(customName = name, smartPlugType = plugType, smartPlugIp = plugIp))
                },
                colors = ButtonDefaults.buttonColors(containerColor = DeltaColors.AccentGold, contentColor = DeltaColors.DeepPurpleBg)
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = DeltaColors.TextLavender)
            }
        }
    )
}
