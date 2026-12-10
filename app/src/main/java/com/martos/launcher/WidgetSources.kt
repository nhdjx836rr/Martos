package com.martos.launcher

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.BatteryManager
import com.martos.island.model.IslandActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale

/** Lo que está sonando ahora (lo publica MediaSource), para el widget de música. */
object NowPlaying {
    val media = MutableStateFlow<IslandActivity.Media?>(null)
}

data class Battery(val level: Int, val charging: Boolean)

/** Batería al momento, con el aviso del sistema de cada cambio. */
fun batteryFlow(ctx: Context): Flow<Battery> = callbackFlow {
    fun read(i: Intent?): Battery? {
        i ?: return null
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (lvl < 0) return null
        return Battery(lvl * 100 / scale, st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL)
    }
    val r = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { read(i)?.let { trySend(it) } }
    }
    read(ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))?.let { trySend(it) }
    awaitClose { runCatching { ctx.unregisterReceiver(r) } }
}

data class DayForecast(val day: String, val sky: Sky, val hi: Int, val lo: Int)
data class Weather(val temp: Int, val sky: Sky, val isDay: Boolean, val hi: Int, val lo: Int, val city: String?, val days: List<DayForecast>, val at: Long)

/**
 * El tiempo de Open-Meteo (gratis y sin cuenta). Solo se envía la ubicación aproximada.
 * Se guarda la última respuesta para que el widget salga al momento, y se renueva cada 30 minutos.
 */
object WeatherRepo {
    private val _now = MutableStateFlow<Weather?>(null)
    val now: StateFlow<Weather?> = _now.asStateFlow()
    private val _needsPermission = MutableStateFlow(false)
    val needsPermission: StateFlow<Boolean> = _needsPermission.asStateFlow()
    private const val PREFS = "martos_weather"
    private const val MAX_AGE = 30 * 60_000L

    fun hasPermission(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    suspend fun refresh(ctx: Context, force: Boolean = false) {
        if (_now.value == null) _now.value = withContext(Dispatchers.IO) { runCatching { cached(ctx) }.getOrNull() }
        _needsPermission.value = !hasPermission(ctx)
        if (_needsPermission.value) return
        val old = _now.value
        if (!force && old != null && System.currentTimeMillis() - old.at < MAX_AGE) return
        val fresh = withContext(Dispatchers.IO) { runCatching { fetch(ctx) }.getOrNull() } ?: return
        _now.value = fresh
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun fetch(ctx: Context): Weather? {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
        val loc = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.GPS_PROVIDER)
            .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            .maxByOrNull { it.time } ?: currentLocation(lm) ?: return null
        val lat = "%.2f".format(Locale.US, loc.latitude)
        val lon = "%.2f".format(Locale.US, loc.longitude)
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&forecast_days=5&timezone=auto",
        )
        val body = (url.openConnection() as HttpURLConnection).run {
            connectTimeout = 8000; readTimeout = 8000
            try { inputStream.bufferedReader().readText() } finally { disconnect() }
        }
        val city = runCatching { Geocoder(ctx, Locale("es", "ES")).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()?.locality }.getOrNull()
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("json", body).putString("city", city).putLong("at", System.currentTimeMillis()).apply()
        return parse(body, city, System.currentTimeMillis())
    }

    /** Si el móvil no tiene ninguna ubicación guardada, pide una (aproximada) y espera hasta 10 s. */
    @Suppress("MissingPermission")
    private fun currentLocation(lm: LocationManager): android.location.Location? {
        val latch = java.util.concurrent.CountDownLatch(1)
        var out: android.location.Location? = null
        val provider = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
        runCatching {
            lm.getCurrentLocation(provider, null, java.util.concurrent.Executors.newSingleThreadExecutor()) { out = it; latch.countDown() }
        }.onFailure { return null }
        latch.await(10, java.util.concurrent.TimeUnit.SECONDS)
        return out
    }

    private fun cached(ctx: Context): Weather? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val json = p.getString("json", null) ?: return null
        return parse(json, p.getString("city", null), p.getLong("at", 0))
    }

    private fun parse(body: String, city: String?, at: Long): Weather {
        val o = JSONObject(body)
        val cur = o.getJSONObject("current")
        val d = o.getJSONObject("daily")
        val codes = d.getJSONArray("weather_code")
        val max = d.getJSONArray("temperature_2m_max")
        val min = d.getJSONArray("temperature_2m_min")
        val times = d.getJSONArray("time")
        val names = arrayOf("dom", "lun", "mar", "mié", "jue", "vie", "sáb")
        val days = (0 until codes.length()).map { i ->
            val label = if (i == 0) "Hoy" else runCatching {
                val (y, m, dd) = times.getString(i).split("-").map { it.toInt() }
                val c = Calendar.getInstance().apply { set(y, m - 1, dd) }
                names[c.get(Calendar.DAY_OF_WEEK) - 1]
            }.getOrDefault("")
            DayForecast(label, Sky.of(codes.getInt(i)), Math.round(max.getDouble(i)).toInt(), Math.round(min.getDouble(i)).toInt())
        }
        return Weather(
            temp = Math.round(cur.getDouble("temperature_2m")).toInt(),
            sky = Sky.of(cur.getInt("weather_code")),
            isDay = cur.optInt("is_day", 1) == 1,
            hi = days.firstOrNull()?.hi ?: 0, lo = days.firstOrNull()?.lo ?: 0,
            city = city, days = days, at = at,
        )
    }
}

data class AppTime(val pkg: String, val ms: Long)
data class Usage(val totalMs: Long, val top: List<AppTime>)

/** Tiempo de pantalla de hoy (necesita el permiso "Acceso a datos de uso"). */
object ScreenTimeRepo {
    private val _now = MutableStateFlow<Usage?>(null)
    val now: StateFlow<Usage?> = _now.asStateFlow()
    private val _allowed = MutableStateFlow(true)
    val allowed: StateFlow<Boolean> = _allowed.asStateFlow()

    fun hasAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java) ?: return false
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    }

    suspend fun refresh(ctx: Context) {
        _allowed.value = hasAccess(ctx)
        if (!_allowed.value) return
        _now.value = withContext(Dispatchers.IO) { runCatching { read(ctx) }.getOrNull() } ?: _now.value
    }

    private fun read(ctx: Context): Usage {
        val um = ctx.getSystemService(UsageStatsManager::class.java)
        val start = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
        val now = System.currentTimeMillis()
        val ev = um.queryEvents(start, now)
        val list = ArrayList<UsageEv>()
        val e = UsageEvents.Event()
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            val t = when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> UsageEv.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> UsageEv.PAUSED
                else -> continue
            }
            list += UsageEv(e.packageName, t, e.timeStamp)
        }
        val per = ScreenTime.perApp(list, start, now, ignore = setOf(ctx.packageName, "com.android.systemui"))
        val top = per.entries.sortedByDescending { it.value }.take(3).map { AppTime(it.key, it.value) }
        return Usage(per.values.sum(), top)
    }
}
