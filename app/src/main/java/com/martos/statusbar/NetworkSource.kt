package com.martos.statusbar

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.telephony.SignalStrength
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import com.martos.island.IslandSourceHandle

/**
 * Wifi y cobertura para la barra. Solo lee el nivel (0–4), con permisos normales:
 * nada de ubicación ni del estado del teléfono. Si algo no se puede leer, su icono no sale.
 */
class NetworkSource(private val context: Context) : IslandSourceHandle {
    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val wifi = context.getSystemService(WifiManager::class.java)
    private val tm = context.getSystemService(TelephonyManager::class.java)

    private val net = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val level = if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifiLevel(caps.signalStrength) else null
            StatusBarRepository.update { it.copy(wifiLevel = level) }
        }
        override fun onLost(network: Network) = StatusBarRepository.update { it.copy(wifiLevel = null) }
    }

    private val cell = object : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener {
        override fun onSignalStrengthsChanged(s: SignalStrength) = publishCell(s.level)
    }

    private fun wifiLevel(rssi: Int): Int? {
        if (rssi == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) return 4
        val max = wifi?.maxSignalLevel ?: return null
        if (max <= 0) return null
        return (wifi.calculateSignalLevel(rssi) * 4 / max).coerceIn(0, 4)
    }

    private fun publishCell(level: Int) {
        val ready = runCatching { tm?.simState == TelephonyManager.SIM_STATE_READY }.getOrDefault(false)
        StatusBarRepository.update { it.copy(cellLevel = if (ready) level.coerceIn(0, 4) else null) }
    }

    fun start(): NetworkSource {
        runCatching { cm?.registerDefaultNetworkCallback(net) }
        runCatching {
            tm?.signalStrength?.let { publishCell(it.level) }
            tm?.registerTelephonyCallback(context.mainExecutor, cell)
        }
        return this
    }

    override fun stop() {
        runCatching { cm?.unregisterNetworkCallback(net) }
        runCatching { tm?.unregisterTelephonyCallback(cell) }
    }
}
