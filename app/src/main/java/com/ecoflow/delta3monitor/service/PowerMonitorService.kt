package com.ecoflow.delta3monitor.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.ecoflow.delta3monitor.Delta3App
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PowerMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var collectorJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        val repo = (application as Delta3App).repository
        val notif = NotificationHelper.buildForegroundNotification(this, repo.state.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.SERVICE_NOTIF_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NotificationHelper.SERVICE_NOTIF_ID, notif)
        }

        collectorJob = scope.launch {
            var lastGridOnline = repo.storage.getLastGridOnline()
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            repo.state.collect { state ->
                nm.notify(
                    NotificationHelper.SERVICE_NOTIF_ID,
                    NotificationHelper.buildForegroundNotification(this@PowerMonitorService, state)
                )

                val currentGrid = state.acInputWatts > 0 && state.isGridOnline
                if (lastGridOnline && !currentGrid) {
                    NotificationHelper.sendGridOutageAlert(this@PowerMonitorService, state)
                } else if (!lastGridOnline && currentGrid) {
                    NotificationHelper.sendGridRestoredAlert(this@PowerMonitorService, state.acInputWatts)
                }

                if (lastGridOnline != currentGrid) {
                    lastGridOnline = currentGrid
                    repo.storage.setLastGridOnline(currentGrid)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        collectorJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, PowerMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
