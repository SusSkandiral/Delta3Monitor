package com.ecoflow.delta3monitor.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.ecoflow.delta3monitor.Delta3App

object WidgetParamKeys {
    val OUTPUT_TARGET = ActionParameters.Key<String>("output_target")
}

class ToggleOutputAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val repo = (context.applicationContext as Delta3App).repository
        when (parameters[WidgetParamKeys.OUTPUT_TARGET]) {
            "ac" -> repo.toggleAcOutput()
            "usb" -> repo.toggleUsbOutput()
            "dc" -> repo.toggleDc12vOutput()
        }
        WidgetUpdater.updateAllWidgets(context)
    }
}

object WidgetUpdater {
    suspend fun updateAllWidgets(context: Context) {
        runCatching { Delta3WidgetMinimal().updateAll(context) }
        runCatching { Delta3WidgetMedium().updateAll(context) }
        runCatching { Delta3WidgetExtended().updateAll(context) }
        runCatching { Delta3WidgetHub().updateAll(context) }
    }
}
