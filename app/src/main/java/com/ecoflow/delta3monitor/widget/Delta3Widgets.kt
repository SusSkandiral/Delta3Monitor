package com.ecoflow.delta3monitor.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ecoflow.delta3monitor.Delta3App
import com.ecoflow.delta3monitor.MainActivity
import com.ecoflow.delta3monitor.model.Delta3State

private object WidgetColors {
    val BgDark = ColorProvider(Color(0xFF140D24))
    val CardIndigo = ColorProvider(Color(0xFF22173B))
    val Gold = ColorProvider(Color(0xFFFFD600))
    val Amber = ColorProvider(Color(0xFFFFC107))
    val White = ColorProvider(Color(0xFFFFFFFF))
    val Lavender = ColorProvider(Color(0xFFD1C4E9))
    val Green = ColorProvider(Color(0xFF4ADE80))
    val Red = ColorProvider(Color(0xFFFF5252))
    val OffBg = ColorProvider(Color(0xFF332652))
}

private fun loadState(context: Context): Delta3State {
    val app = context.applicationContext as? Delta3App
    return app?.repository?.state?.value ?: Delta3State()
}

class Delta3WidgetMinimal : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent { MinimalContent(state) }
    }

    @Composable
    private fun MinimalContent(state: Delta3State) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetColors.BgDark)
                .cornerRadius(20.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.batterySoc}%",
                    style = TextStyle(
                        color = WidgetColors.Gold,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = if (state.isGridOnline) "⚡ Сеть" else "🔋 Бат",
                    style = TextStyle(
                        color = if (state.isGridOnline) WidgetColors.Green else WidgetColors.Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = "Осталось: ${state.formatRemainTime()}",
                style = TextStyle(color = WidgetColors.Lavender, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

class Delta3WidgetMinimalReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = Delta3WidgetMinimal()
}

class Delta3WidgetMedium : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent { MediumContent(state) }
    }

    @Composable
    private fun MediumContent(state: Delta3State) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetColors.BgDark)
                .cornerRadius(22.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Delta 3 • ${state.batterySoc}%",
                    style = TextStyle(color = WidgetColors.Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = if (state.isGridOnline) "⚡ От сети" else "🔋 От батареи",
                    style = TextStyle(
                        color = if (state.isGridOnline) WidgetColors.Green else WidgetColors.Red,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            LinearProgressIndicator(
                progress = state.batterySoc / 100f,
                modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                color = WidgetColors.Gold,
                backgroundColor = WidgetColors.CardIndigo
            )
            Spacer(GlanceModifier.height(8.dp))
            Text(
                text = "Время: ${state.formatRemainTime()}",
                style = TextStyle(color = WidgetColors.Lavender, fontSize = 12.sp)
            )
            Spacer(GlanceModifier.height(8.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                StatChip("Вход", "${state.totalInputWatts} Вт", GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(8.dp))
                StatChip("Выход", "${state.totalOutputWatts} Вт", GlanceModifier.defaultWeight())
            }
        }
    }
}

class Delta3WidgetMediumReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = Delta3WidgetMedium()
}

class Delta3WidgetExtended : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent { ExtendedContent(state) }
    }

    @Composable
    private fun ExtendedContent(state: Delta3State) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetColors.BgDark)
                .cornerRadius(22.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.batterySoc}% • ${state.formatRemainTime()}",
                    style = TextStyle(color = WidgetColors.Gold, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "${state.batteryTempC}°C  |  In ${state.totalInputWatts}W / Out ${state.totalOutputWatts}W",
                    style = TextStyle(color = WidgetColors.Lavender, fontSize = 11.sp)
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                state.outlets.forEachIndexed { idx, outlet ->
                    if (idx > 0) Spacer(GlanceModifier.width(4.dp))
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(WidgetColors.CardIndigo)
                            .cornerRadius(10.dp)
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Р${outlet.index}",
                            style = TextStyle(color = WidgetColors.Lavender, fontSize = 10.sp)
                        )
                        Text(
                            text = "${outlet.watts} Вт",
                            style = TextStyle(
                                color = if (outlet.isActive) WidgetColors.Gold else WidgetColors.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
            Spacer(GlanceModifier.height(8.dp))
            OutputControlRow(state)
        }
    }
}

class Delta3WidgetExtendedReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = Delta3WidgetExtended()
}

class Delta3WidgetHub : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = loadState(context)
        provideContent { HubContent(state) }
    }

    @Composable
    private fun HubContent(state: Delta3State) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(WidgetColors.BgDark)
                .cornerRadius(24.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "EcoFlow Delta 3 • ${state.batterySoc}%",
                        style = TextStyle(color = WidgetColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${if (state.isGridOnline) "⚡ Сеть" else "🔋 Батарея"} • ${state.formatRemainTime()} • ${state.batteryTempC}°C",
                        style = TextStyle(color = WidgetColors.Lavender, fontSize = 11.sp)
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "In ${state.totalInputWatts}W\nOut ${state.totalOutputWatts}W",
                    style = TextStyle(color = WidgetColors.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            LinearProgressIndicator(
                progress = state.batterySoc / 100f,
                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                color = WidgetColors.Gold,
                backgroundColor = WidgetColors.CardIndigo
            )
            Spacer(GlanceModifier.height(8.dp))

            val portRows = buildList {
                state.outlets.forEach { add("Розетка ${it.index} (${it.name})" to it.watts) }
                add("Type-C 1" to state.usbC1Watts)
                add("Type-C 2" to state.usbC2Watts)
                add("USB-A 1" to state.usbA1Watts)
                add("USB-A 2" to state.usbA2Watts)
                add("Авто 12V DC" to state.dc12vWatts)
            }

            LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxWidth()) {
                items(portRows.size) { index ->
                    val (label, watts) = portRows[index]
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp, horizontal = 6.dp)
                            .background(WidgetColors.CardIndigo)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = TextStyle(color = WidgetColors.Lavender, fontSize = 11.sp),
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1
                        )
                        Text(
                            text = "$watts Вт",
                            style = TextStyle(
                                color = if (watts > 0) WidgetColors.Gold else WidgetColors.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(GlanceModifier.height(8.dp))
            OutputControlRow(state)
        }
    }
}

class Delta3WidgetHubReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = Delta3WidgetHub()
}

@Composable
private fun StatChip(title: String, value: String, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .background(WidgetColors.CardIndigo)
            .cornerRadius(12.dp)
            .padding(8.dp)
    ) {
        Text(text = title, style = TextStyle(color = WidgetColors.Lavender, fontSize = 11.sp))
        Text(
            text = value,
            style = TextStyle(color = WidgetColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun OutputControlRow(state: Delta3State) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        ToggleButton("AC 220V", state.acEnabled, "ac", GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        ToggleButton("USB", state.usbEnabled, "usb", GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(6.dp))
        ToggleButton("12V DC", state.dc12vEnabled, "dc", GlanceModifier.defaultWeight())
    }
}

@Composable
private fun ToggleButton(
    label: String,
    active: Boolean,
    target: String,
    modifier: GlanceModifier
) {
    Button(
        text = if (active) "$label ON" else "$label OFF",
        onClick = actionRunCallback<ToggleOutputAction>(
            actionParametersOf(WidgetParamKeys.OUTPUT_TARGET to target)
        ),
        modifier = modifier.height(34.dp),
        colors = ButtonDefaults.buttonColors(
            backgroundColor = if (active) WidgetColors.Gold else WidgetColors.OffBg,
            contentColor = if (active) WidgetColors.BgDark else WidgetColors.White
        )
    )
}
