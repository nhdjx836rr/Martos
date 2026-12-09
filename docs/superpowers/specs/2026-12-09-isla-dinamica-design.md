# Martos: isla dinámica + launcher propio (diseño)

Fecha: 2026-12-09 · Dispositivo objetivo: Google Pixel 9 (Android 15/16)

## Intención

El usuario quiere personalizar su Pixel 9 con "un estilo OS a su estilo". La pieza
central es una **isla dinámica** como la del iPhone: una píldora sobre la cámara
que se activa sola con lo que está pasando en el teléfono, que se expande al
tocarla y que se puede personalizar a fondo desde la app. Después llegará un
**launcher** propio con la misma estética.

## Objetivos

- Que la isla se vea **encima de todo** (sobre cualquier app), no solo en el inicio.
- Que se active con **todo lo relevante**:
  - música y podcasts de cualquier app (carátula, título, ⏮ ⏯ ⏭, barra de progreso);
  - carga (porcentaje, anillo de progreso y tiempo estimado; eventos de conectar y
    desconectar; batería baja);
  - cronómetro y temporizador, los propios de la app y los de la app Reloj;
  - alarmas (posponer o apagar);
  - llamadas (entrante con contestar o colgar; en curso con su duración);
  - mensajes y notificaciones (aparecen un momento y se abren con un toque);
  - navegación de Google Maps (siguiente indicación);
  - estados del sistema: descargas, grabación de pantalla, linterna, silencio o
    vibración, auriculares conectados.
- **Tocar** la isla la expande con sus controles; otro toque, o un tiempo sin uso,
  la contrae.
- Con dos actividades a la vez, la isla se divide en una píldora principal y una
  burbuja secundaria.
- App de **ajustes** para personalizarlo todo:
  - tamaño, posición, forma y radio de las esquinas, con edición en vivo sobre la cámara;
  - colores, transparencia, brillo del borde, y opción de seguir Material You
    (los colores del fondo de pantalla);
  - un interruptor para cada tipo de evento, más un filtro por app para las notificaciones;
  - velocidad y estilo de las animaciones, tiempo para contraerse, vibración;
  - ocultarla en pantalla completa o en juegos.

## No-objetivos (por ahora)

- El launcher (pantalla de inicio y cajón de apps): es la **Fase 2**, con un diseño propio.
- Responder mensajes desde la isla.
- Root, ROM o cambios en la barra de estado del sistema.
- Cualquier conexión a internet: la app no pide el permiso INTERNET.

## Anti-objetivos

- Que se vea pegada o mal alineada respecto al agujero de la cámara.
- Que tape toques de la app de abajo cuando está en reposo o colapsada.
- Que gaste batería de forma notable o se trabe al animar.
- Que pida permisos sin explicar para qué sirve cada uno.

## Restricciones

- Android 14+ (Pixel 9 viene con 15); minSdk 31 y targetSdk 35.
- Una overlay sobre otras apps requiere `SYSTEM_ALERT_WINDOW` ("Mostrar sobre otras
  apps"), y el usuario lo concede a mano en Ajustes.
- Las notificaciones, la música y las llamadas requieren `NotificationListenerService`
  (acceso a notificaciones). Con él se obtienen las `MediaSession` para los controles
  de música.
- Contestar o colgar llamadas: se usan las acciones de la notificación de llamada
  (sin `ANSWER_PHONE_CALLS` si se puede evitar).
- Android puede matar servicios: la overlay corre en un foreground service con
  notificación persistente silenciosa (tipo `specialUse`).
- Sideload: el APK se instala a mano, no va a Play Store.
- No hay SDK de Android en el entorno de desarrollo, así que se compila en
  **GitHub Actions** y el resultado es un APK descargable desde el repo.

## Enfoques considerados

1. **Isla solo dentro del launcher.** Simple y sin permisos especiales, pero
   desaparece al abrir cualquier app. Descartado: no es lo que el usuario quiere.
2. **Isla como overlay de sistema, independiente del launcher.** Se ve encima de
   todo, como en el iPhone.
3. **Overlay + launcher en un mismo proyecto, con estética compartida.** ← **Elegido
   por el usuario.** La isla se hace primero (Fase 1); el launcher reutiliza el tema
   y los componentes (Fase 2).

## Decisiones de cómo (tomadas por Claude, corregibles)

- Kotlin + Jetpack Compose (también dentro de la overlay, vía `ComposeView` en
  `WindowManager` con `TYPE_APPLICATION_OVERLAY`).
- Un solo módulo `app` por ahora, organizado en paquetes: `island` (servicio,
  overlay y UI), `sources` (proveedores de eventos), `settings` (UI y DataStore),
  `launcher` (Fase 2).
- Arquitectura: cada fuente (música, batería, notificaciones…) emite un
  `IslandActivity` a un `IslandRepository` central (StateFlow); este elige la
  actividad principal y la secundaria por prioridad, y la UI de la isla solo
  observa ese estado.
- Prioridad por defecto: llamada > alarma > temporizador o cronómetro > navegación >
  música > carga > descargas o grabación > notificación breve > estados del sistema.
- Ajustes guardados con Jetpack DataStore y aplicados en vivo a la overlay.
- Ventana de la overlay: `FLAG_NOT_FOCUSABLE`, tamaño ajustado al contenido
  (no a pantalla completa), así no bloquea los toques fuera de la isla; se
  redimensiona al expandirse.
- Posición inicial: centrada en el recorte de cámara (`DisplayCutout`), con un
  ajuste fino guardado en los ajustes.
- CI: GitHub Actions compila `assembleDebug` y sube el APK como artifact en cada push.

## Lo que queda para quien construya

- Detalle visual exacto (tipografía, curvas de animación), dentro de lo descrito.
- Cómo detectar el cronómetro o temporizador de la app Reloj (por la notificación
  de `com.google.android.deskclock`).
- Cómo detectar pantalla completa para ocultar la isla.

## Decisiones visuales validadas con la maqueta (2026-12-09)

Maqueta interactiva: https://claude.ai/artifact/PnXxZVtVNcBCiANWZKthz7

- **Zona segura:** en reposo y en compacta, la isla no puede pasar de 168 dp de
  ancho, centrada en la cámara, para no tapar la hora ni los iconos de la barra
  de estado. El ajuste de ancho se acota a ese máximo.
- **Tamaños por defecto:** reposo 84 × 30 dp (casi un anillo alrededor de la
  cámara). Compacta = min(max(ancho + 64, 132), 168). Expandida = ancho de
  pantalla − 30 dp, con alto según el contenido.
- **Rangos de los ajustes:** ancho 60–140, alto 24–40, esquinas 0–50 %
  (sustituyen a los de la Task 3 del plan).
- **Expandida:** tapa la barra de estado mientras está abierta. Es aceptado.
- **Música:** carátula real en la compacta (alto − 12 dp, esquinas de 5 dp) y en
  la expandida (60 dp, esquinas de 14 dp, sombra), más un ecualizador animado
  que se pausa con la música.
- **Animación de intercambio** (tocar la burbuja secundaria):
  1. Salida, 200 ms: el contenido se desliza −18 dp, escala 0,86, desenfoque
     4 px y opacidad 0; la burbuja se mete en la isla (−42 dp, escala 0,25).
  2. Se cambia la actividad principal; el tamaño anima con el resorte elegido.
  3. Entrada, 500–600 ms: la isla se aplasta y rebota (1,1/0,82 → 0,96/1,06 → 1);
     el contenido entra desde +22 dp y se enfoca; la burbuja sale con rebote
     (escala 1,15 → 0,96 → 1).
  - Los toques se ignoran mientras dura.
  - Al terminar, ninguna animación de entrada se vuelve a lanzar (evita el
    parpadeo).
- **Estilos de animación:**
  - Resorte: cubic-bezier(.34,1.45,.5,1), 560 ms.
  - Suave: cubic-bezier(.4,0,.2,1), 420 ms.
  - Rápida: cubic-bezier(.2,.9,.3,1.1), 240 ms.
- **Iconos:** de línea redondeada, sin emojis. Un color de acento por tipo:
  - llamada #34C759;
  - cronómetro #FFB366;
  - mapas #6EA8FF;
  - música #A99CFF;
  - carga #4ADE80;
  - mensaje #6EE7A8.
- **Colores de la isla:** negro, grafito, índigo, océano, bosque y vino, más un
  borde brillante opcional.
