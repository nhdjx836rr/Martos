package com.martos.sources

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.martos.island.IslandRepository
import com.martos.island.IslandSourceHandle

/** Lee la batería del sistema (no necesita permisos). */
class BatterySource(private val context: Context) : IslandSourceHandle {
    private val repo get() = IslandRepository.shared
    private val bm = context.getSystemService(BatteryManager::class.java)
    private var prev: BatterySnapshot? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = onBattery(i)
    }

    fun start(): BatterySource {
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { onBattery(it) }
        return this
    }

    private fun onBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val cur = BatterySnapshot(level * 100 / scale, charging)
        com.martos.statusbar.StatusBarRepository.update { it.copy(battery = cur.percent, charging = charging) }
        if (cur == prev) return
        val remaining = runCatching { bm.computeChargeTimeRemaining() }.getOrDefault(-1L)
        val minutes = if (remaining > 0) ((remaining + 59_999) / 60_000).toInt() else null
        val update = BatteryMapper.map(prev, cur, minutes, System.currentTimeMillis())
        update.remove.forEach { repo.remove(it) }
        update.publish.forEach { repo.upsert(it) }
        prev = cur
    }

    override fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        repo.remove(BatteryMapper.CHARGING_KEY)
    }
}
