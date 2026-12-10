package com.martos.sources

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.martos.island.IslandRepository
import com.martos.island.IslandSourceHandle
import com.martos.island.model.IslandActivity
import com.martos.island.model.SystemType

/** Linterna, modo silencio/vibración y auriculares. */
class SystemStateSource(private val context: Context) : IslandSourceHandle {
    private val repo get() = IslandRepository.shared
    private val handler = Handler(Looper.getMainLooper())
    private val camera = context.getSystemService(CameraManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val torchOn = HashSet<String>()
    private var lastRinger = -1

    private val torch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (enabled) torchOn += cameraId else torchOn -= cameraId
            if (torchOn.isNotEmpty()) publishTorch(cameraId) else repo.remove(KEY_TORCH)
        }

        override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
            if (cameraId in torchOn) publishTorch(cameraId, newStrengthLevel)
        }
    }

    /** Linterna encendida: con barra de brillo si el móvil lo permite (Pixel 9 sí) y botón de apagar. */
    private fun publishTorch(id: String, knownLevel: Int? = null) {
        val max = runCatching {
            camera.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL)
        }.getOrNull() ?: 1
        val level = knownLevel ?: runCatching { camera.getTorchStrengthLevel(id) }.getOrDefault(max)
        val off = com.martos.island.model.IslandAction("Apagar", com.martos.island.model.ActionIcon.DISMISS) {
            runCatching { camera.setTorchMode(id, false) }
        }
        repo.upsert(
            IslandActivity.SystemState(
                KEY_TORCH, System.currentTimeMillis(), null, SystemType.FLASHLIGHT, "Linterna",
                level = if (max > 1) TorchLevels.toFraction(level, max) else null,
                onLevel = if (max > 1) { f -> runCatching { camera.turnOnTorchWithStrengthLevel(id, TorchLevels.toLevel(f, max)) } } else null,
                actions = listOf(off),
            )
        )
    }

    private fun publishRinger(mode: Int) = com.martos.statusbar.StatusBarRepository.update {
        it.copy(ringer = when (mode) {
            AudioManager.RINGER_MODE_SILENT -> com.martos.volume.Ringer.SILENT
            AudioManager.RINGER_MODE_VIBRATE -> com.martos.volume.Ringer.VIBRATE
            else -> com.martos.volume.Ringer.SOUND
        })
    }

    private val ringer = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val mode = audio.ringerMode
            publishRinger(mode)
            if (mode == lastRinger) return
            val first = lastRinger == -1
            lastRinger = mode
            if (first) return
            // Vibración y Silencio salen siempre en la isla, también al cambiarlos desde la barra de volumen.
            val (type, label) = when (mode) {
                AudioManager.RINGER_MODE_SILENT -> SystemType.SILENT to "Silencio"
                AudioManager.RINGER_MODE_VIBRATE -> SystemType.VIBRATE to "Vibración"
                else -> return
            }
            transient(type, label)
        }
    }

    private val devices = object : AudioDeviceCallback() {
        private var ready = false
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            // La primera llamada lista lo que ya estaba conectado: no es un evento nuevo.
            if (!ready) { ready = true; return }
            added.firstOrNull { it.isSink && it.type in HEADPHONES }?.let {
                transient(SystemType.HEADPHONES, it.productName?.toString()?.takeIf { n -> n.isNotBlank() } ?: "Auriculares")
            }
        }
    }

    fun start(): SystemStateSource {
        camera.registerTorchCallback(torch, handler)
        publishRinger(audio.ringerMode)
        context.registerReceiver(ringer, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION))
        audio.registerAudioDeviceCallback(devices, handler)
        return this
    }

    private fun transient(type: SystemType, label: String) {
        val now = System.currentTimeMillis()
        repo.upsert(IslandActivity.SystemState("system_event", now, null, type, label, expiresAt = now + 3_000))
    }

    override fun stop() {
        runCatching { camera.unregisterTorchCallback(torch) }
        runCatching { context.unregisterReceiver(ringer) }
        runCatching { audio.unregisterAudioDeviceCallback(devices) }
        repo.remove(KEY_TORCH)
    }

    companion object {
        private const val KEY_TORCH = "torch"
        private val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET,
        )
    }
}
