package com.ecoflow.delta3monitor

import android.app.Application
import com.ecoflow.delta3monitor.data.Delta3Repository
import com.ecoflow.delta3monitor.service.NotificationHelper
import com.ecoflow.delta3monitor.service.PowerWatchdogWorker

class Delta3App : Application() {

    lateinit var repository: Delta3Repository
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
        repository = Delta3Repository(this)
        PowerWatchdogWorker.schedule(this)
    }
}
