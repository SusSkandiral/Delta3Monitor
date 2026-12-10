package com.ecoflow.delta3monitor.data

import com.ecoflow.delta3monitor.model.AcOutletConfig
import com.ecoflow.delta3monitor.model.AcOutletState
import kotlin.math.max
import kotlin.math.roundToInt

object OutletLoadAllocator {

    fun allocate(
        totalAcWatts: Int,
        acEnabled: Boolean,
        configs: List<AcOutletConfig>,
        smartPlugReadings: Map<Int, Int?>
    ): List<AcOutletState> {
        if (!acEnabled || totalAcWatts <= 0) {
            return configs.sortedBy { it.index }.map { cfg ->
                AcOutletState(
                    index = cfg.index,
                    name = cfg.customName,
                    watts = 0,
                    isActive = false,
                    sourceLabel = if (cfg.smartPlugIp.isNotBlank()) "Умная розетка" else "Профиль"
                )
            }
        }

        val sorted = configs.sortedBy { it.index }
        val resultMap = mutableMapOf<Int, AcOutletState>()
        var measuredSum = 0
        val unmeasured = mutableListOf<AcOutletConfig>()

        for (cfg in sorted) {
            val plugWatts = smartPlugReadings[cfg.index]
            if (plugWatts != null) {
                val safeW = max(0, plugWatts)
                measuredSum += safeW
                resultMap[cfg.index] = AcOutletState(
                    index = cfg.index,
                    name = cfg.customName,
                    watts = safeW,
                    isActive = safeW > 1,
                    sourceLabel = when (cfg.smartPlugType.name) {
                        "TUYA_LOCAL_HTTP" -> "Tuya"
                        else -> "Shelly"
                    }
                )
            } else {
                unmeasured.add(cfg)
            }
        }

        val remainingAc = max(0, totalAcWatts - measuredSum)
        val totalProfileWeight = unmeasured.sumOf { max(0, it.calibratedWatts) }

        for ((idx, cfg) in unmeasured.withIndex()) {
            val watts = when {
                remainingAc == 0 -> 0
                totalProfileWeight > 0 -> {
                    if (idx == unmeasured.lastIndex) {
                        val alreadyAssigned = unmeasured.dropLast(1).sumOf {
                            resultMap[it.index]?.watts ?: 0
                        }
                        max(0, remainingAc - alreadyAssigned)
                    } else {
                        ((remainingAc.toDouble() * max(0, cfg.calibratedWatts)) / totalProfileWeight)
                            .roundToInt()
                    }
                }
                else -> if (idx == 0) remainingAc else 0
            }

            resultMap[cfg.index] = AcOutletState(
                index = cfg.index,
                name = cfg.customName,
                watts = watts,
                isActive = watts > 1,
                sourceLabel = if (cfg.calibratedWatts > 0) "Профиль (${cfg.calibratedWatts} Вт)" else "Оценка"
            )
        }

        return sorted.map { resultMap.getValue(it.index) }
    }
}
