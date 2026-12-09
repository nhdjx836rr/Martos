# Martos

Isla dinámica para el Pixel 9: una píldora sobre la cámara que reacciona a la
música, la carga, los cronómetros, las alarmas, las llamadas, los mensajes, la
navegación y más. Se personaliza por completo desde la app.
Después vendrá un launcher propio con la misma estética.

## Descargar e instalar

1. En GitHub, abre la pestaña **Actions** de este repo.
2. Entra en la última ejecución con ✓ verde de **Build APK**.
3. Abajo, en **Artifacts**, descarga **Martos-debug-apk**. Es un `.zip` que
   contiene `app-debug.apk`.
4. En el Pixel, abre el `.zip`, toca `app-debug.apk` y permite
   "instalar apps desconocidas" cuando te lo pida.
5. **Antes de dar permisos:** Android bloquea ("ajuste restringido") los permisos
   especiales en apps instaladas desde un APK. Ve a Ajustes → Apps → Martos, toca
   **⋮** arriba a la derecha → **Permitir ajustes restringidos**.
6. Abre **Martos** y concede los permisos que se piden en la pantalla de inicio:
   - **Accesibilidad**: la isla se dibuja con una ventana de accesibilidad, la única que
     puede ir encima de la barra de estado. No lee ni cambia el contenido de otras apps.
   - **Acceso a notificaciones**: música, llamadas, mensajes, Maps, Reloj.

Para actualizar, instala el APK nuevo encima del anterior; los ajustes se conservan.

## Desarrollo

- Kotlin + Jetpack Compose, minSdk 31, targetSdk 35.
- `./gradlew testDebugUnitTest assembleDebug`
- Diseño: `docs/superpowers/specs/2026-12-09-isla-dinamica-design.md`
- Plan: `docs/superpowers/plans/2026-12-09-isla-dinamica.md`
