package com.martos.sources

import com.martos.island.model.ChargeEvent
import com.martos.island.model.IslandActivity

data class BatterySnapshot(val percent: Int, val charging: Boolean)

/** Qué publicar y qué quitar del repositorio tras una lectura de batería. */
data class BatteryUpdate(val publish: List<IslandActivity>, val remove: List<String>)

object BatteryMapper {
    const val LOW_THRESHOLD = 15
    const val EVENT_MS = 3_000L
    const val CHARGING_KEY = "charging"
    const val EVENT_KEY = "charge_event"

    fun map(prev: BatterySnapshot?, cur: BatterySnapshot, minutesToFull: Int?, now: Long): BatteryUpdate {
        fun event(e: ChargeEvent) = IslandActivity.Charging(
            key = EVENT_KEY, updatedAt = now, sourcePackage = null, percent = cur.percent,
            charging = cur.charging, minutesToFull = null, event = e, expiresAt = now + EVENT_MS,
        )
        if (cur.charging) {
            val plugged = prev != null && !prev.charging
            return BatteryUpdate(
                publish = listOfNotNull(
                    IslandActivity.Charging(
                        key = CHARGING_KEY, updatedAt = now, sourcePackage = null, percent = cur.percent,
                        charging = true, minutesToFull = minutesToFull, event = null,
                    ),
                    if (plugged) event(ChargeEvent.PLUGGED) else null,
                ),
                remove = if (plugged) emptyList() else listOf(EVENT_KEY),
            )
        }
        val unplugged = prev != null && prev.charging
        val crossedLow = prev != null && prev.percent > LOW_THRESHOLD && cur.percent <= LOW_THRESHOLD
        val publish = when {
            unplugged -> listOf(event(ChargeEvent.UNPLUGGED))
            crossedLow -> listOf(event(ChargeEvent.LOW))
            else -> emptyList()
        }
        return BatteryUpdate(publish, remove = listOf(CHARGING_KEY))
    }
}
