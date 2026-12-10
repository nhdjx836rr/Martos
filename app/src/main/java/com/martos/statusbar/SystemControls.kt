package com.martos.statusbar

import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.provider.Settings
import android.telephony.TelephonyManager

/** Cómo están los interruptores del panel. */
data class Toggles(
    val wifi: Boolean = false,
    val data: Boolean = false,
    val bluetooth: Boolean = false,
    val airplane: Boolean = false,
    val torch: Boolean = false,
    val dnd: Boolean = false,
    /** AudioManager.RINGER_MODE_* */
    val ringer: Int = AudioManager.RINGER_MODE_NORMAL,
    val location: Boolean = false,
)

/**
 * Lo que el panel de Martos puede leer y cambiar sin permisos raros. Lo que Android no deja
 * cambiar a una app (wifi, Bluetooth, modo avión…) abre su ajuste rápido de Android.
 */
class SystemControls(context: Context) {
    private val ctx = context.applicationContext
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val nm = ctx.getSystemService(NotificationManager::class.java)
    private val cam = ctx.getSystemService(CameraManager::class.java)
    @Volatile private var torchOn = false
    private val torchId: String? = runCatching {
        cam?.cameraIdList?.firstOrNull { cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
    }.getOrNull()
    private val torchCb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == torchId) torchOn = enabled }
    }

    init { runCatching { cam?.registerTorchCallback(torchCb, android.os.Handler(android.os.Looper.getMainLooper())) } }

    fun release() { runCatching { cam?.unregisterTorchCallback(torchCb) } }

    fun read(): Toggles = Toggles(
        wifi = runCatching { ctx.getSystemService(WifiManager::class.java)?.isWifiEnabled == true }.getOrDefault(false),
        data = runCatching { ctx.getSystemService(TelephonyManager::class.java)?.isDataEnabled == true }.getOrDefault(false),
        bluetooth = runCatching { ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true }.getOrDefault(false),
        airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
        torch = torchOn,
        dnd = runCatching { nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL }.getOrDefault(false),
        ringer = runCatching { audio.ringerMode }.getOrDefault(AudioManager.RINGER_MODE_NORMAL),
        location = runCatching { ctx.getSystemService(LocationManager::class.java)?.isLocationEnabled == true }.getOrDefault(false),
    )

    fun toggleTorch() { torchId?.let { id -> runCatching { cam?.setTorchMode(id, !torchOn); torchOn = !torchOn } } }

    /** No molestar. Si Martos no tiene el permiso, abre su ajuste y devuelve false. */
    fun toggleDnd(): Boolean {
        if (!nm.isNotificationPolicyAccessGranted) { open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); return false }
        val on = nm.currentInterruptionFilter > NotificationManager.INTERRUPTION_FILTER_ALL
        runCatching { nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
        return true
    }

    /** Sonido → vibración → silencio → sonido (silencio solo con permiso de No molestar). */
    fun cycleRinger() {
        val next = when (audio.ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> if (nm.isNotificationPolicyAccessGranted) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        runCatching { audio.ringerMode = next }
    }

    fun canWriteSettings(): Boolean = Settings.System.canWrite(ctx)

    fun brightness(): Float = runCatching {
        PanelControls.brightnessFraction(Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS), 255)
    }.getOrDefault(0.5f)

    fun setBrightness(f: Float) {
        if (!canWriteSettings()) return
        runCatching { Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, PanelControls.brightnessValue(f, 255).coerceAtLeast(1)) }
    }

    fun askWriteSettings() = open(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}")))

    fun volume(): Float = runCatching {
        audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }.getOrDefault(0f)

    fun setVolume(f: Float) {
        runCatching {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(f.coerceIn(0f, 1f) * max), 0)
        }
    }

    fun open(i: Intent): Boolean = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    fun openWifi() = open(Intent(Settings.Panel.ACTION_WIFI)) || open(Intent(Settings.ACTION_WIFI_SETTINGS))
    fun openData() = open(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) || open(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS))
    fun openBluetooth() = open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openAirplane() = open(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
    fun openLocation() = open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    fun openSound() = open(Intent(Settings.ACTION_SOUND_SETTINGS))
    fun openSettings() = open(Intent(Settings.ACTION_SETTINGS))
}
