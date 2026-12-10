package com.ecoflow.delta3monitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.ecoflow.delta3monitor.MainActivity
import com.ecoflow.delta3monitor.model.Delta3State

object NotificationHelper {

    const val CHANNEL_MONITOR = "delta3_monitor_silent"
    const val CHANNEL_ALERTS = "delta3_grid_alerts"
    const val SERVICE_NOTIF_ID = 1001
    private const val ALERT_NOTIF_ID = 2001

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val silentChannel = NotificationChannel(
            CHANNEL_MONITOR,
            "Мониторинг EcoFlow Delta 3",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Постоянный фоновый контроль электросети"
            setShowBadge(false)
        }

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttr = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .build()

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Отключение и восстановление электросети",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Мгновенные приоритетные уведомления при пропадании 220В"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 200, 500)
            setSound(soundUri, audioAttr)
        }

        nm.createNotificationChannel(silentChannel)
        nm.createNotificationChannel(alertChannel)
    }

    fun buildForegroundNotification(context: Context, state: Delta3State): Notification {
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val gridLabel = if (state.isGridOnline) "От сети (${state.acInputWatts} Вт)" else "От батареи"
        return NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("EcoFlow Delta 3 • ${state.batterySoc}%")
            .setContentText("$gridLabel • Выход ${state.totalOutputWatts} Вт • ${state.formatRemainTime()}")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
    }

    fun sendGridOutageAlert(context: Context, state: Delta3State) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            1,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = "Внимание! Отключилась электросеть. EcoFlow Delta 3 перешла на батарею " +
            "(заряд: ${state.batterySoc}%, осталось ${state.formatRemainTime()})"

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Отключение электросети!")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        nm.notify(ALERT_NOTIF_ID, notif)
    }

    fun sendGridRestoredAlert(context: Context, inputWatts: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context,
            2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = "Электросеть восстановлена! Станция заряжается ($inputWatts Вт)"

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentTitle("Свет появился!")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        nm.notify(ALERT_NOTIF_ID, notif)
    }
}
