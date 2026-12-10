# Barra de arriba + avisos estilo isla — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Martos dibuja su propia barra de estado, que se aparta de la isla con un fundido, y enseña los avisos en la isla con botones, respuesta y sin la ventanita de Android.

**Architecture:** Una tercera ventana de accesibilidad (no tocable, por debajo de la isla) pinta la barra con un `StatusBarHost` en Compose. Los datos llegan de un `StatusBarRepository` compartido que alimentan las fuentes existentes y dos nuevas (red, cobertura). La isla publica sus bordes en `IslandBounds`; una función pura decide qué grupos de iconos caben. Los avisos ganan acciones (`NotifActions`), modo respuesta (ventana enfocable) y un `SnoozeTracker` puro para ocultar la ventanita.

**Tech Stack:** Kotlin 2.1, Jetpack Compose, DataStore, JUnit 4. Sin librerías nuevas.

**Spec:** `docs/superpowers/specs/2026-12-10-barra-y-avisos-design.md`

## Global Constraints

- Sin `when` con guardas (`is X if …`): no compila con Kotlin 2.1 sin opt-in.
- Ningún permiso peligroso nuevo; solo `ACCESS_NETWORK_STATE` (normal).
- La barra nunca recibe toques (`FLAG_NOT_TOUCHABLE`).
- Fundido de la barra: 220 ms; margen isla-iconos: 6 dp.
- Hora: tic por minuto; por segundo solo con "segundos" activado. 12/24 h según el sistema.
- Textos de la app en español; nada de marcas de Apple.
- Build: `gradle assembleDebug testDebugUnitTest --console=plain -q`.

## Review Focus

1. Isla expandida a todo el ancho: ambos lados de la barra ocultos, ningún solape.
2. Aviso pospuesto por Martos: su retirada temporal no borra nada de la isla y su vuelta no se re-anuncia.
3. "Borrar" sobre un aviso pospuesto: al volver se cancela.
4. Aviso sin acciones: solo sale "Borrar".
5. Respuesta cancelada (tocar fuera): la ventana vuelve a no enfocable.

---

### Task 1: Lógica de apartarse de la isla
**Files:** Create `statusbar/StatusBarLayout.kt`; Test `statusbar/StatusBarLayoutTest.kt`
**Produces:** `data class SideFit(val full: Boolean, val compact: Boolean)` (full = todo el grupo cabe; compact = cabe sin lo opcional); `object StatusBarLayout { fun fit(sideEdgeDp: Float, fullWidthDp: Float, compactWidthDp: Float, islandEdgeDp: Float, left: Boolean): SideFit; const val GAP_DP = 6f; const val FADE_MS = 220 }`.
- [ ] Tests: isla compacta deja todo; isla media quita lo opcional; isla a todo el ancho quita ambos lados; simetría izquierda/derecha.
- [ ] RED, implementar, GREEN, commit.

### Task 2: Estado de la barra y formato
**Files:** Create `statusbar/StatusBarState.kt` (model + `StatusBarRepository` con `MutableStateFlow`), `statusbar/StatusBarFormat.kt`; Test `StatusBarFormatTest.kt`
**Produces:** `data class StatusBarState(val battery: Int?, val charging: Boolean, val wifiLevel: Int?, val cellLevel: Int?, val ringer: Ringer, val notifIcons: List<NotifIcon>)`, `data class NotifIcon(val key: String, val pkg: String, val icon: Any?)`; `StatusBarFormat.time(epochMs, is24h, seconds): String`, `date(epochMs): String` ("mié 10"), `visibleIcons(list, max)` (sin duplicar app, recientes primero).
- [ ] Tests de formato y de `visibleIcons`; RED, GREEN, commit.

### Task 3: Ajustes de la barra y avisos
**Files:** Modify `settings/IslandSettings.kt`, `settings/SettingsStore.kt`; Test `SettingsDefaultsTest` (o el existente)
**Produces:** campos `barEnabled=true, barColorArgb=0xFF000000, barIconColorArgb=0xFFFFFFFF, barTextSp=13, barSeconds=false, barDate=false, barBatteryPercent=true, barNotifIcons=true, barMaxNotifIcons=4, barWifi=true, barCell=true, barRinger=true, barSidePaddingDp=16, hideHeadsUp=true`; clamped: textSp 10..18, maxIcons 0..8, padding 4..32.
- [ ] Test de valores por defecto y límites; RED, GREEN, commit.

### Task 4: Fuentes y ventana de la barra
**Files:** Create `statusbar/NetworkSource.kt`, `statusbar/StatusBarHost.kt`, `island/IslandBounds.kt`; Modify `IslandAccessibilityService.kt`, `ui/IslandHost.kt`, `BatterySource.kt`, `SystemStateSource.kt`, `IslandNotificationListener.kt`, `AndroidManifest.xml`
- `IslandBounds`: `MutableStateFlow<Pair<Float,Float>?>` (bordes izq./der. en dp respecto al centro de pantalla), publicado desde `IslandHost` con el ancho animado y el offset.
- `StatusBarHost(state, settings, bounds, now)`: fondo, grupos izquierda/derecha medidos con `onSizeChanged`, `AnimatedVisibility(fadeIn+scaleIn / fadeOut+scaleOut, FADE_MS)` según `StatusBarLayout.fit`.
- Ventana: añadida antes que la isla; alto = inset de barra de Android; oculta en horizontal o con `barEnabled=false`.
- [ ] Compila, suite verde, commit.

### Task 5: Pantalla "Barra de arriba"
**Files:** Create `settings/ui/StatusBarSettingsScreen.kt`; Modify `MainActivity.kt`, `home/HomeScreen.kt`
- Vista previa con `StatusBarHost` y una isla de muestra; controles de cada ajuste de Task 3; sección "Avisos" con `hideHeadsUp` y botón a `Settings.ACTION_APP_NOTIFICATION_SETTINGS`/`ACTION_NOTIFICATION_SETTINGS`.
- [ ] Compila, suite verde, commit.

### Task 6: Acciones de los avisos
**Files:** Create `sources/NotifActions.kt`; Modify `IslandActivity.kt` (`IslandAction.reply: ((String) -> Unit)?`), `NotificationClassifier.kt`, `NotifInfo.kt`, listener, `ExpandedContent.kt`; Test `NotifActionsTest.kt`
**Produces:** `NotifActions.build(actions: List<RawAction>, dismiss: () -> Unit): List<IslandAction>` con `RawAction(label, isReply, run, reply)`; "Borrar" siempre al final; máximo 3 de la app.
- [ ] Tests: sin acciones → solo Borrar; reply marcado; recorte a 3+Borrar; RED, GREEN.
- [ ] Vista expandida: icono, app, título, texto 3 líneas, píldoras. Commit.

### Task 7: Responder desde la isla
**Files:** Modify `IslandUiState.kt` (`replying` flow, `startReply/endReply`, no auto-cierre mientras responde), `ExpandedContent.kt`, `IslandHost.kt`, `IslandAccessibilityService.kt`, `IslandGeometry.kt` (alto extra en respuesta); Test `IslandUiStateTest`
- [ ] Tests: `tick` no cierra mientras `replying`; `onOutsideTap` termina la respuesta; RED, GREEN.
- [ ] Ventana de toques enfocable mientras `replying`; campo + Enviar. Commit.

### Task 8: Ocultar la ventanita
**Files:** Create `sources/SnoozeTracker.kt`; Modify listener; Test `SnoozeTrackerTest.kt`
**Produces:** `class SnoozeTracker { fun shouldSnooze(key, isMessage, enabled): Boolean; fun onSnoozed(key); fun isOurRemoval(key, reason): Boolean; fun onRepost(key): Repost /* NEW, SILENT_RETURN, CANCEL */; fun requestCancel(key) }`; `SNOOZE_MS = 1500L`.
- [ ] Tests de Review Focus 2 y 3; RED, GREEN; cableado; commit.

### Task 9: Web, CI y publicación
- [ ] Noticia en `docs/index.html`, commit, push, CI (reintentar 429), republicar artefacto.
