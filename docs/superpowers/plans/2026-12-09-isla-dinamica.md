# Isla dinámica (Fase 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android "Martos" que dibuja una isla dinámica sobre todas las apps del Pixel 9, activada por música, carga, cronómetros, alarmas, llamadas, notificaciones, navegación y estados del sistema, y personalizable desde una pantalla de ajustes.

**Architecture:** Las fuentes de eventos (batería, notificaciones, sesiones de música, cronómetro propio, estados del sistema) convierten lo que ven en `IslandActivity` y lo publican en un `IslandRepository` en memoria. El repositorio elige la actividad principal y la secundaria por prioridad. Un foreground service (`IslandService`) dibuja la isla con Compose en una ventana `TYPE_APPLICATION_OVERLAY` que solo observa `IslandRepository.state` y `SettingsStore.settings`. La lógica pura (modelo, prioridad, clasificador, mapeo de batería, ajustes) se escribe sin dependencias de Android para probarla en JVM.

**Tech Stack:** Kotlin 2.1, Android Gradle Plugin 8.7, Jetpack Compose (BOM 2024.12), Material 3, DataStore Preferences, kotlinx-coroutines, JUnit 4 y kotlinx-coroutines-test, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-09-isla-dinamica-design.md`

## Global Constraints

- `applicationId` y paquete raíz: `com.martos`. Nombre visible de la app: "Martos".
- minSdk 31, targetSdk 35, compileSdk 35, JDK 17.
- Sin permiso `INTERNET` en el manifest.
- Permisos: `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`; listener `BIND_NOTIFICATION_LISTENER_SERVICE`.
- Ventana de la isla: `TYPE_APPLICATION_OVERLAY`, `FLAG_NOT_FOCUSABLE | FLAG_LAYOUT_NO_LIMITS | FLAG_LAYOUT_IN_SCREEN`, `WRAP_CONTENT`; nunca a pantalla completa.
- Prioridad (mayor gana): CALL 100, ALARM 90, TIMER 80, NAVIGATION 70, MEDIA 60, CHARGING 50, DOWNLOAD 40, RECORDING 40, NOTIFICATION 30, SYSTEM 10.
- Textos de la interfaz en español.
- No hay SDK de Android en el contenedor de desarrollo: la verificación de compilación y tests es `./gradlew testDebugUnitTest assembleDebug`, local si el SDK está instalado, si no en GitHub Actions (debe quedar en verde).

## Review Focus

- **Permisos sin conceder o revocados en marcha:** la app no debe cerrarse. MainActivity muestra qué falta, y el servicio se detiene limpio si pierde "mostrar sobre otras apps". Test: `PermissionStateTest` (Task 4).
- **Notificaciones de mensajes en ráfaga (20 en 1 s):** la isla muestra solo la más reciente y no apila animaciones; el repositorio sustituye por `key` del tipo. Test: `repository_burst_of_notifications_keeps_latest_only` (Task 2).
- **Una actividad que desaparece mientras está expandida** (la música se para, cuelgan la llamada): la isla vuelve a la siguiente o al reposo sin quedarse en blanco. Test: `repository_removing_primary_promotes_secondary` (Task 2).
- **Apps bloqueadas o tipos desactivados en ajustes:** nunca aparecen, ni siquiera como secundarias. Tests: `repository_disabled_kind_never_selected` (Task 2) y `classifier_blocked_package_returns_null` (Task 6).
- **Valores de ajustes fuera de rango** (DataStore corrupto, valores antiguos): se acotan a rangos válidos, sin crashear. Test: `settings_out_of_range_values_are_clamped` (Task 3).

---

### Task 1: Proyecto base + CI que genera el APK

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*` (wrapper Gradle 8.11), `gradlew`, `gradlew.bat`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` (+ `drawable/ic_launcher_foreground.xml`)
- Create: `app/src/main/java/com/martos/MainActivity.kt`, `app/src/main/java/com/martos/ui/theme/Theme.kt`
- Create: `.github/workflows/build.yml`, `.gitignore`, `README.md`
- Test: `app/src/test/java/com/martos/SmokeTest.kt`

**Interfaces:**
- Produces: módulo `:app` con Compose activo; `MartosTheme(content: @Composable () -> Unit)`; workflow que publica el artifact `Martos-debug-apk` con `app-debug.apk`.

- [ ] **Step 1:** Escribir `SmokeTest.smoke_runs()` con `assertEquals(4, 2 + 2)`; sirve para confirmar que la tarea de unit tests corre en CI.
- [ ] **Step 2:** Crear los archivos de Gradle y el manifest con los permisos de Global Constraints (el servicio y el listener se declaran en Tasks 4 y 6), y `MainActivity` con un `Text("Martos")` dentro de `MartosTheme`.
- [ ] **Step 3:** Workflow `build.yml`: en `push` y `workflow_dispatch`, `actions/setup-java@v4` (temurin 17), `gradle/actions/setup-gradle@v4`, ejecuta `./gradlew testDebugUnitTest assembleDebug` y sube `app/build/outputs/apk/debug/app-debug.apk` con `actions/upload-artifact@v4` como `Martos-debug-apk`.
- [ ] **Step 4:** README en español: cómo descargar el APK (Actions → última ejecución → Artifacts), instalarlo y conceder los permisos.
- [ ] **Step 5:** Commit y push. Verificar: el workflow termina en verde y el artifact existe (`gh run list`, `gh run view`).

### Task 2: Modelo de actividades y repositorio con prioridad

**Files:**
- Create: `app/src/main/java/com/martos/island/model/IslandActivity.kt`
- Create: `app/src/main/java/com/martos/island/IslandRepository.kt`
- Test: `app/src/test/java/com/martos/island/IslandRepositoryTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  enum class Kind(val priority: Int) { CALL(100), ALARM(90), TIMER(80), NAVIGATION(70), MEDIA(60), CHARGING(50), DOWNLOAD(40), RECORDING(40), NOTIFICATION(30), SYSTEM(10) }
  data class IslandAction(val label: String, val icon: ActionIcon, val run: () -> Unit)
  enum class ActionIcon { PLAY, PAUSE, PREV, NEXT, ANSWER, HANG_UP, SNOOZE, DISMISS, START, STOP, RESET, OPEN }
  sealed interface IslandActivity {
      val key: String; val kind: Kind; val updatedAt: Long; val expiresAt: Long?  // null = hasta que se quite
      val sourcePackage: String?; val actions: List<IslandAction>
  }
  // Subtipos (data class) con sus campos propios:
  // Call(callerName, ongoingSince: Long?), Alarm(label), Timer(label, baseElapsed: Long, countDown: Boolean, running: Boolean, own: Boolean),
  // Navigation(instruction, distance: String?), Media(title, artist, art: Any?, isPlaying, positionMs, durationMs),
  // Charging(percent: Int, charging: Boolean, minutesToFull: Int?, event: ChargeEvent?), Download(title, progress: Float?),
  // Recording(label, since: Long), Notification(appName, title, text, onOpen: (() -> Unit)?), SystemState(type: SystemType, label)
  enum class ChargeEvent { PLUGGED, UNPLUGGED, LOW }
  enum class SystemType { FLASHLIGHT, SILENT, VIBRATE, HEADPHONES }
  data class IslandState(val primary: IslandActivity?, val secondary: IslandActivity?)
  class IslandRepository(private val now: () -> Long) {
      val state: StateFlow<IslandState>
      fun upsert(activity: IslandActivity)
      fun remove(key: String)
      fun prune()                                   // quita las expiradas (expiresAt <= now())
      fun setFilter(enabled: Set<Kind>, blockedPackages: Set<String>)
      companion object { val shared: IslandRepository }  // instancia de proceso con System::currentTimeMillis
  }
  ```

- [ ] **Step 1: Escribir los tests que fallan.** Usar `now` falso.
  - `repository_empty_is_idle`: `state == IslandState(null, null)`.
  - `repository_higher_priority_is_primary`: upsert Media y luego Call → primary es la Call y secondary la Media.
  - `repository_same_priority_newest_wins`: Download (t=1) y Recording (t=2) → primary Recording.
  - `repository_secondary_is_different_kind`: dos Notification y una Media → secondary nunca es del mismo `kind` que primary.
  - `repository_burst_of_notifications_keeps_latest_only`: 20 upserts con key `"notif"` → como mucho 1 actividad NOTIFICATION, con el último título.
  - `repository_removing_primary_promotes_secondary`: Call + Media, `remove(call.key)` → primary es la Media y secondary null.
  - `repository_expired_activity_pruned`: Notification con expiresAt=100, now=101, `prune()` → idle.
  - `repository_disabled_kind_never_selected`: `setFilter(Kind.entries - Kind.MEDIA, emptySet())` y upsert de Media → idle.
  - `repository_blocked_package_never_selected`: Notification de `"com.whatsapp"` bloqueado → idle.
- [ ] **Step 2:** Ejecutar `./gradlew testDebugUnitTest --tests '*IslandRepositoryTest*'` (o CI). Esperado: FAIL de compilación.
- [ ] **Step 3:** Implementar. El repositorio guarda un `Map<String, IslandActivity>`; tras cada cambio recalcula: filtrar por filtro y no expiradas, ordenar por `kind.priority` desc y luego `updatedAt` desc; primary = primera; secondary = primera con `kind != primary.kind`.
- [ ] **Step 4:** Ejecutar los tests. Esperado: PASS.
- [ ] **Step 5:** Commit `feat: modelo de actividades e IslandRepository`.

### Task 3: Ajustes (modelo + DataStore)

**Files:**
- Create: `app/src/main/java/com/martos/settings/IslandSettings.kt`
- Create: `app/src/main/java/com/martos/settings/SettingsStore.kt`
- Test: `app/src/test/java/com/martos/settings/IslandSettingsTest.kt`

**Interfaces:**
- Consumes: `Kind` (Task 2).
- Produces:
  ```kotlin
  enum class AnimStyle { SPRING, SMOOTH, SNAPPY }
  data class IslandSettings(
      val widthDp: Int = 120, val heightDp: Int = 34, val offsetXDp: Int = 0, val offsetYDp: Int = 0,
      val cornerPercent: Int = 50, val colorArgb: Long = 0xFF000000, val alpha: Float = 1f,
      val glow: Boolean = false, val glowColorArgb: Long = 0xFF7C4DFF, val useMaterialYou: Boolean = false,
      val enabledKinds: Set<Kind> = Kind.entries.toSet(), val blockedPackages: Set<String> = emptySet(),
      val animSpeed: Float = 1f, val animStyle: AnimStyle = AnimStyle.SPRING,
      val collapseAfterMs: Long = 4000, val haptics: Boolean = true, val hideInFullscreen: Boolean = true,
  ) { fun clamped(): IslandSettings }
  // Rangos: widthDp 60..260, heightDp 24..60, offsetXDp -200..200, offsetYDp -50..300, cornerPercent 0..50,
  // alpha 0.2..1, animSpeed 0.5..2, collapseAfterMs 1000..15000
  class SettingsStore(context: Context) {
      val settings: Flow<IslandSettings>            // siempre devuelve .clamped()
      suspend fun update(transform: (IslandSettings) -> IslandSettings)
  }
  ```
- [ ] **Step 1:** Tests: `settings_defaults_are_within_range` (defaults == defaults.clamped()), `settings_out_of_range_values_are_clamped` (widthDp=9999 → 260, alpha=0f → 0.2f, collapseAfterMs=0 → 1000, cornerPercent=-5 → 0).
- [ ] **Step 2:** Ejecutar. Esperado: FAIL.
- [ ] **Step 3:** Implementar `clamped()` con `coerceIn`. `SettingsStore` usa Preferences DataStore (`preferencesDataStore("island")`); los sets se guardan como `stringSetPreferencesKey` con los `name` de los enum, y los nombres desconocidos se ignoran al leer.
- [ ] **Step 4:** Ejecutar. Esperado: PASS.
- [ ] **Step 5:** Commit `feat: ajustes de la isla`.

### Task 4: Servicio overlay + permisos + pantalla de inicio de la app

**Files:**
- Create: `app/src/main/java/com/martos/island/IslandService.kt`
- Create: `app/src/main/java/com/martos/island/OverlayLifecycleOwner.kt` (LifecycleOwner + SavedStateRegistryOwner + ViewModelStoreOwner para el `ComposeView` fuera de una Activity)
- Create: `app/src/main/java/com/martos/island/CutoutLocator.kt`
- Create: `app/src/main/java/com/martos/permissions/PermissionState.kt`
- Modify: `app/src/main/java/com/martos/MainActivity.kt`, `AndroidManifest.xml` (servicio `foregroundServiceType="specialUse"` con `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` = "Isla dinámica sobre otras apps")
- Test: `app/src/test/java/com/martos/permissions/PermissionStateTest.kt`, `app/src/test/java/com/martos/island/CutoutLocatorTest.kt`

**Interfaces:**
- Consumes: `IslandRepository.shared`, `SettingsStore`.
- Produces:
  ```kotlin
  data class PermissionState(val overlay: Boolean, val notificationListener: Boolean, val postNotifications: Boolean) {
      val canRunIsland: Boolean            // == overlay
      val missing: List<String>            // textos en español, en este orden: overlay, listener, notificaciones
  }
  object CutoutLocator { fun centerX(screenWidthPx: Int, cutoutRect: IntRectLike?): Int; fun topY(cutoutRect: IntRectLike?, statusBarPx: Int): Int }
  data class IntRectLike(val left: Int, val top: Int, val right: Int, val bottom: Int)
  class IslandService : LifecycleService() { companion object { fun start(context: Context); fun stop(context: Context) } }
  // IslandService expone a la UI (Task 5) un placeholder: @Composable fun IslandHost(state: IslandState, settings: IslandSettings, onSizeChanged: (IntSize) -> Unit)
  ```
- [ ] **Step 1:** Tests:
  - `PermissionStateTest.missing_lists_only_missing_in_order`;
  - `PermissionStateTest.cannot_run_without_overlay`;
  - `CutoutLocatorTest.centers_on_cutout` (cutout 520..560 → centerX 540);
  - `CutoutLocatorTest.no_cutout_centers_on_screen` (width 1080 → 540);
  - `CutoutLocatorTest.top_aligns_with_cutout_top`.
- [ ] **Step 2:** Ejecutar. Esperado: FAIL.
- [ ] **Step 3:** Implementar `PermissionState` y `CutoutLocator` (puros), y luego `IslandService`:
  - notificación persistente en el canal "Isla" (importancia MIN);
  - `ComposeView` añadido con `WindowManager` y los flags de Global Constraints, gravity TOP|START;
  - posición x = `centerX - ancho/2 + offsetXDp`, y = `topY + offsetYDp`;
  - `updateViewLayout` al cambiar el tamaño medido;
  - si `Settings.canDrawOverlays` es false al arrancar, `stopSelf()` sin crash;
  - para ocultar en pantalla completa, observar `WindowInsetsCompat.Type.statusBars()` en la vista y poner `alpha=0` y `FLAG_NOT_TOUCHABLE` mientras no sea visible y `hideInFullscreen` esté activo;
  - un ticker de coroutine llama a `IslandRepository.shared.prune()` cada segundo y aplica `setFilter` cuando cambian los ajustes.
- [ ] **Step 4:** MainActivity: lista de permisos con un botón para cada uno, que abre `ACTION_MANAGE_OVERLAY_PERMISSION`, `ACTION_NOTIFICATION_LISTENER_SETTINGS` y la petición de `POST_NOTIFICATIONS`. Un interruptor "Isla activada" llama a `IslandService.start/stop` (deshabilitado si `!canRunIsland`). El estado se reevalúa en `onResume`. Botón "Personalizar" (lo conecta la Task 9).
- [ ] **Step 5:** Ejecutar los tests y compilar. Esperado: PASS. Commit `feat: servicio overlay y permisos`.

### Task 5: UI de la isla (reposo, compacta, expandida, dividida)

**Files:**
- Create: `app/src/main/java/com/martos/island/ui/IslandHost.kt`, `IslandShapes.kt`, `CompactContent.kt`, `ExpandedContent.kt`, `IslandMotion.kt`
- Create: `app/src/main/java/com/martos/island/ui/IslandUiState.kt`
- Test: `app/src/test/java/com/martos/island/ui/IslandUiStateTest.kt`

**Interfaces:**
- Consumes: `IslandState`, `IslandSettings`, `IslandActivity` y subtipos, `IslandAction`.
- Produces:
  ```kotlin
  enum class Mode { IDLE, COMPACT, EXPANDED }
  class IslandUiState(private val now: () -> Long) {
      val mode: StateFlow<Mode>
      fun onState(state: IslandState)   // null→IDLE; nueva primary → COMPACT; si se va la primary estando EXPANDED → COMPACT o IDLE
      fun onTap()                       // COMPACT→EXPANDED, EXPANDED→COMPACT, IDLE→IDLE
      fun tick(collapseAfterMs: Long)   // EXPANDED sin interacción durante collapseAfterMs → COMPACT
      fun onInteraction()               // reinicia el contador de auto-contraer
  }
  fun animationSpecFor(style: AnimStyle, speed: Float): FiniteAnimationSpec<IntSize>
  ```
- [ ] **Step 1:** Tests de `IslandUiState`:
  - `idle_when_no_activity`;
  - `tap_expands_then_collapses`;
  - `auto_collapses_after_timeout` (EXPANDED, now +4001, `tick(4000)` → COMPACT);
  - `interaction_resets_timeout`;
  - `losing_primary_while_expanded_goes_compact_or_idle`;
  - `tap_when_idle_stays_idle`.
- [ ] **Step 2:** Ejecutar. Esperado: FAIL.
- [ ] **Step 3:** Implementar `IslandUiState`, y luego `IslandHost`:
  - `Box` con `animateContentSize(animationSpecFor(...))`, forma `RoundedCornerShape(cornerPercent)`, color de los ajustes (o `dynamicDarkColorScheme(context).surface` si `useMaterialYou`), borde con brillo opcional;
  - IDLE: píldora de `widthDp × heightDp`;
  - COMPACT: icono o carátula a la izquierda y dato clave a la derecha (porcentaje, tiempo de cronómetro con `Chronometer` en Compose vía ticker, onda de música…);
  - EXPANDED: ancho = ancho de pantalla − 24 dp, contenido específico por subtipo con los botones de `actions`. Cada acción llama a `onInteraction()` y, si `haptics`, a `HapticFeedbackType.LongPress`;
  - secundaria: burbuja circular de `heightDp` separada 6 dp a la derecha;
  - tocar la burbuja la convierte en primary visual (swap local).
- [ ] **Step 4:** Ejecutar tests y compilar. Esperado: PASS. Commit `feat: interfaz de la isla`.

### Task 6: Notificaciones (llamadas, alarmas, cronómetros del Reloj, Maps, descargas, grabación, mensajes)

**Files:**
- Create: `app/src/main/java/com/martos/sources/NotifInfo.kt`, `NotificationClassifier.kt`, `IslandNotificationListener.kt`
- Modify: `AndroidManifest.xml` (servicio listener con `BIND_NOTIFICATION_LISTENER_SERVICE`)
- Test: `app/src/test/java/com/martos/sources/NotificationClassifierTest.kt`

**Interfaces:**
- Consumes: `IslandActivity` y subtipos, `IslandAction`, `IslandRepository.shared`.
- Produces:
  ```kotlin
  data class NotifInfo(
      val key: String, val pkg: String, val appName: String, val category: String?, val title: String?, val text: String?,
      val ongoing: Boolean, val usesChronometer: Boolean, val chronometerCountDown: Boolean, val whenMs: Long,
      val progress: Int, val progressMax: Int, val progressIndeterminate: Boolean,
      val actions: List<Pair<String, () -> Unit>>, val onOpen: (() -> Unit)?, val postedAt: Long,
  )
  object NotificationClassifier { fun classify(n: NotifInfo, blocked: Set<String>, now: Long): IslandActivity? }
  ```
  Reglas, en este orden:
  1. `pkg in blocked` → null.
  2. Categoría TRANSPORT → null (la música la cubre la Task 7).
  3. Categoría CALL → Call. `ongoingSince = whenMs` si `usesChronometer`, si no null (entrante). Acciones mapeadas por etiqueta: contiene "contest"/"answer" → ANSWER; "colg"/"rechaz"/"decline"/"hang" → HANG_UP.
  4. Categoría ALARM → Alarm con acciones SNOOZE/DISMISS ("pospo"/"snooze", "descart"/"dismiss"/"stop").
  5. `pkg == "com.google.android.deskclock"` && `usesChronometer` → Timer(own=false, countDown=chronometerCountDown, baseElapsed=whenMs).
  6. Categoría NAVIGATION, o `pkg == "com.google.android.apps.maps" && ongoing` → Navigation(instruction=title, distance=text).
  7. `pkg == "com.android.systemui" && ongoing && usesChronometer` → Recording.
  8. `ongoing && (progressMax > 0 || progressIndeterminate)` → Download(progress = progress/progressMax o null).
  9. `!ongoing && title != null` → Notification con `expiresAt = now + 5000` y key `"notif"` (una a la vez).
  10. Lo demás → null.
- [ ] **Step 1:** Un test por regla:
  - `classifier_blocked_package_returns_null`;
  - `classifier_transport_ignored`;
  - `classifier_incoming_call_has_answer_and_hangup`;
  - `classifier_ongoing_call_has_since`;
  - `classifier_alarm_actions`;
  - `classifier_deskclock_timer`;
  - `classifier_maps_navigation`;
  - `classifier_screen_recording`;
  - `classifier_download_progress_half` (50/100 → 0.5f);
  - `classifier_message_expires_in_5s`;
  - `classifier_ongoing_unknown_returns_null`.
- [ ] **Step 2:** Ejecutar. Esperado: FAIL.
- [ ] **Step 3:** Implementar el clasificador (puro). Después, `IslandNotificationListener`:
  - `onNotificationPosted` → `NotifInfo` desde `StatusBarNotification`: `EXTRA_TITLE`, `EXTRA_TEXT`, `EXTRA_PROGRESS*`, `EXTRA_SHOW_CHRONOMETER`, `EXTRA_CHRONOMETER_COUNT_DOWN`, `when`; las acciones envían `PendingIntent.send()`.
  - Clasifica con los `blockedPackages` actuales y hace upsert, guardando `sbn.key → activity.key`.
  - `onNotificationRemoved` → `remove` de la key guardada (salvo Notification, que expira sola).
  - Ignora las notificaciones de la propia app.
- [ ] **Step 4:** Ejecutar. Esperado: PASS. Commit `feat: fuente de notificaciones`.

### Task 7: Música (MediaSession)

**Files:**
- Create: `app/src/main/java/com/martos/sources/MediaSource.kt`, `MediaMapper.kt`
- Test: `app/src/test/java/com/martos/sources/MediaMapperTest.kt`

**Interfaces:**
- Consumes: `IslandActivity.Media`, `IslandAction`, `IslandRepository.shared`; arranca desde `IslandNotificationListener.onListenerConnected` (necesita el `ComponentName` del listener).
- Produces: `object MediaMapper { fun toActivity(pkg: String, title: String?, artist: String?, art: Any?, playbackState: Int, positionMs: Long, durationMs: Long, controls: MediaControls, now: Long): IslandActivity? }` con `data class MediaControls(val play: () -> Unit, val pause: () -> Unit, val prev: () -> Unit, val next: () -> Unit)`. Key: `"media"`.
- [ ] **Step 1:** Tests:
  - `media_playing_has_pause_action`;
  - `media_paused_has_play_action`;
  - `media_without_title_returns_null`;
  - `media_stopped_returns_null` (STATE_STOPPED=1, STATE_NONE=0 → null; los valores de estado se pasan como Int para no depender de Android).
- [ ] **Step 2:** Ejecutar. Esperado: FAIL.
- [ ] **Step 3:** Implementar `MediaMapper`, y `MediaSource` con `MediaSessionManager.getActiveSessions(listenerComponent)` + `addOnActiveSessionsChangedListener`. Toma el primer controlador en estado PLAYING (o el primero si ninguno lo está), registra `MediaController.Callback` para metadatos y estado, y hace upsert o `remove("media")`. La carátula viene de `METADATA_KEY_ALBUM_ART` o `METADATA_KEY_ART`.
- [ ] **Step 4:** Ejecutar. Esperado: PASS. Commit `feat: control de música`.

### Task 8: Batería, cronómetro propio y estados del sistema

**Files:**
- Create: `app/src/main/java/com/martos/sources/BatteryMapper.kt`, `BatterySource.kt`
- Create: `app/src/main/java/com/martos/sources/OwnStopwatch.kt`
- Create: `app/src/main/java/com/martos/sources/SystemStateSource.kt`
- Modify: `IslandService.kt` (arranca y detiene estas tres fuentes en `onCreate` y `onDestroy`)
- Test: `app/src/test/java/com/martos/sources/BatteryMapperTest.kt`, `OwnStopwatchTest.kt`

**Interfaces:**
- Consumes: `IslandRepository.shared`, subtipos Charging, Timer y SystemState.
- Produces:
  ```kotlin
  data class BatterySnapshot(val percent: Int, val charging: Boolean)
  object BatteryMapper {
      // Devuelve las actividades a publicar: Charging persistente (key "charging") mientras carga, o eventos transitorios (key "charge_event", expiresAt now+3000)
      fun map(prev: BatterySnapshot?, cur: BatterySnapshot, minutesToFull: Int?, now: Long): List<IslandActivity>
      const val LOW_THRESHOLD = 15
  }
  class OwnStopwatch(private val repo: IslandRepository, private val elapsed: () -> Long) {
      fun start(); fun pause(); fun reset()        // publica Timer(own=true, key "own_timer") con acciones START/STOP/RESET; reset → remove
      val running: Boolean
  }
  ```
- [ ] **Step 1:** Tests:
  - `battery_plug_in_emits_plugged_event_and_charging`;
  - `battery_unplug_emits_unplugged_and_no_charging`;
  - `battery_crossing_15_down_emits_low_once` (16→15 emite LOW, 15→14 no);
  - `battery_steady_charging_updates_percent`;
  - `stopwatch_start_publishes_running_timer`;
  - `stopwatch_pause_keeps_elapsed`;
  - `stopwatch_reset_removes`.
- [ ] **Step 2:** Ejecutar. Esperado: FAIL.
- [ ] **Step 3:** Implementar los mappers puros y luego las fuentes:
  - `BatterySource` registra `ACTION_BATTERY_CHANGED`; `minutesToFull` sale de `BatteryManager.computeChargeTimeRemaining()`, convertido a minutos (null si es -1).
  - El estado Charging que publica `BatterySource` incluye `minutesToFull`; la quita con `remove("charging")` al desconectar.
  - `SystemStateSource`: `CameraManager.TorchCallback` (FLASHLIGHT, mientras esté encendida); `AudioManager.RINGER_MODE_CHANGED_ACTION` (SILENT o VIBRATE, transitorio de 3 s); `AudioDeviceCallback` para auriculares con cable o BT (transitorio de 3 s con el nombre del dispositivo).
  - El cronómetro propio se lanza desde un botón "Cronómetro" en la isla expandida en IDLE (añadir a `ExpandedContent`) y desde la app.
- [ ] **Step 4:** Ejecutar. Esperado: PASS. Commit `feat: batería, cronómetro y estados del sistema`.

### Task 9: Pantalla de personalización

**Files:**
- Create: `app/src/main/java/com/martos/settings/ui/SettingsScreen.kt`, `AppFilterScreen.kt`, `LivePreview.kt`
- Modify: `MainActivity.kt` (navegación simple con estado: Inicio, Personalizar, Apps)

**Interfaces:**
- Consumes: `SettingsStore.update`, `IslandSettings`, `IslandHost` (Task 5) para la vista previa.
- Produces: nada nuevo; los cambios se aplican en vivo a la overlay a través de `SettingsStore.settings`.
- [ ] **Step 1:** Secciones, cada control escribe con `update { it.copy(...) }` y se acota con los rangos de la Task 3:
  - **Forma:** sliders de ancho, alto, esquinas y offset X/Y.
  - **Color:** paleta de 12 colores + Material You + transparencia + brillo del borde y su color.
  - **Eventos:** un switch por `Kind`, con nombres en español: Llamadas, Alarmas, Cronómetros, Navegación, Música, Carga, Descargas, Grabación, Notificaciones, Sistema.
  - **Apps:** lista de apps instaladas con launcher (`queryIntentActivities(MAIN/LAUNCHER)`), con buscador y checkbox para bloquear. Requiere `<queries>` con el intent MAIN/LAUNCHER en el manifest.
  - **Animación:** estilo, velocidad, tiempo para contraerse, vibración.
  - **Pantalla completa:** ocultar en pantalla completa.
  - "Restablecer" → `IslandSettings()`.
- [ ] **Step 2:** `LivePreview` arriba de la pantalla: `IslandHost` con una Media de ejemplo, que se puede tocar para ver la isla expandida.
- [ ] **Step 3:** Compilar con `./gradlew assembleDebug` (o CI) en verde. Commit `feat: pantalla de personalización`.

### Task 10: Prueba en el teléfono y ajustes finales

- [ ] **Step 1:** CI en verde; el usuario descarga el APK, lo instala y concede los permisos.
- [ ] **Step 2:** El usuario comprueba en el Pixel 9, uno a uno:
  - música de Spotify o YouTube Music;
  - conectar el cargador;
  - temporizador de la app Reloj;
  - alarma de prueba;
  - una llamada;
  - un mensaje de WhatsApp;
  - navegación en Maps;
  - linterna;
  - auriculares;
  - un video en pantalla completa (la isla se oculta).
- [ ] **Step 3:** Corregir lo que reporte (alineación con la cámara, tamaños por defecto), una corrección por commit.
