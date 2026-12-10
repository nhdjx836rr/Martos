# Martos: barra de arriba propia + avisos estilo isla (diseño)

Fecha: 2026-12-10 · Rama: `feat/isla` · Sigue a `2026-12-09-isla-dinamica-design.md`

## Por qué

El usuario quiere poder personalizarlo todo en Martos, poco a poco, con animaciones fluidas.
Antes del launcher (Fase 2) van dos cosas que funcionan encima de cualquier app:

1. La isla tapaba los iconos de la barra de estado de Android. Martos dibuja su propia barra,
   y esa barra se aparta (se encoge o se desvanece) cuando la isla va a ponerse encima.
2. Las notificaciones no deben salir con la ventanita de Android: salen en la isla, que se
   expande con animación, enseña los botones de esa app (responder, marcar como leído…) y
   un "Borrar", y se recoge con animación.

## Objetivos

- **Barra Martos:** hora, iconos de notificaciones, wifi, cobertura, modo de sonido y batería,
  dibujados por Martos sobre la barra de Android, en todas las apps.
- La barra se aparta de la isla: cada grupo de iconos que la isla vaya a tapar se desvanece
  (fundido + encogido, ~220 ms) y vuelve igual al dejar sitio. Nunca se solapan.
- Todo personalizable desde la app, con vista previa en vivo.
- **Avisos en la isla:** botones de la app del aviso, más "Borrar"; "Responder" abre un cuadro
  de texto en la isla con el teclado normal.
- Interruptor "Ocultar la ventanita de Android" (activado por defecto) y un botón que abre los
  ajustes de notificaciones de Android para quitarlas a mano.

## No objetivos (por ahora)

- El launcher en sí (pantalla de inicio, cajón de apps, widgets): siguiente fase.
- Un panel de notificaciones propio: al deslizar hacia abajo sale el de Android.
- Historial de avisos.

## Anti-objetivos (aunque funcione, sería un fracaso)

- Que la barra impida bajar el panel de Android o tocar lo que hay debajo.
- Perder notificaciones: lo que se oculta de la ventanita debe seguir en el panel.
- Gastar batería: la hora se refresca cada minuto (cada segundo solo con segundos activados);
  nada de sondeos continuos.
- Que la barra se quede flotando en vídeos o juegos en horizontal.

## Enfoques (elegidos por el usuario)

**Barra.** Android no deja quitar su barra, pero una ventana de accesibilidad puede taparla.
- **A) Barra propia con fondo (negro por defecto, color elegible) ← elegido.** Iconos siempre
  legibles y la isla queda integrada. Coste: en apps claras se ve una franja oscura arriba.
- B) Barra transparente: descartada, los iconos de Android asomarían por debajo.

**Ventanita de Android.** Ninguna app puede quitársela a otra directamente.
- **Truco de posponer ← elegido, con interruptor.** Al llegar un mensaje, Martos lo pospone
  (`snoozeNotification`) un instante: la ventanita no llega a salir y luego vuelve al panel en silencio.
- Además, botón a los ajustes de Android por si en algún móvil el truco no basta.

## Cómo funciona

### Barra Martos
- Nueva ventana `TYPE_ACCESSIBILITY_OVERLAY` a todo el ancho y del alto de la barra de Android,
  con `FLAG_NOT_TOUCHABLE`: los toques y el deslizar hacia abajo pasan a Android.
  Se añade **antes** que la ventana de la isla, para quedar por debajo de ella.
- Izquierda: hora (opcional fecha y segundos) e iconos de notificaciones (icono pequeño de cada
  app, máximo configurable). Derecha: modo de sonido, wifi, cobertura, batería (icono + % opcional).
- Datos: hora con un tic; batería de `BatterySource`; wifi y móvil con `ConnectivityManager`
  (`ACCESS_NETWORK_STATE`, permiso normal) y la intensidad con `TelephonyCallback`; iconos de
  notificaciones desde el listener que ya existe; modo de sonido de `SystemStateSource`.
  Si un dato no se puede leer, su icono no sale (nunca uno inventado).
- **Apartarse de la isla:** la isla publica dónde está en cada momento (bordes izquierdo y
  derecho, ya animados). Una función pura decide, para cada lado, qué se ve:
  primero se van los iconos de notificaciones (o el % de batería en el otro lado); si aún no
  cabe, se va el grupo entero. Margen mínimo de 6 dp entre isla e iconos.
- Se esconde en horizontal y cuando la isla está desactivada para ese caso.
  Límite conocido: en un vídeo a pantalla completa en vertical la barra sigue ahí
  (la ventana de accesibilidad no puede saber si Android ha ocultado su barra).

### Avisos en la isla
- `IslandActivity.Notification` recibe acciones: las de la app (con su texto tal cual) y "Borrar"
  (`cancelNotification`). Las acciones con `RemoteInput` se marcan como "responder".
- Vista expandida: icono y nombre de la app, título, texto (hasta 3 líneas), fila de botones-píldora.
- Responder: la isla se agranda con un campo de texto; la ventana de toques pasa a enfocable
  para que salga el teclado; Enviar rellena el `RemoteInput` y envía el `PendingIntent`;
  al enviar o cancelar, la ventana vuelve a no enfocable y la isla se recoge.
  Mientras se escribe, la isla no se cierra sola.
- Posponer: el listener recuerda qué claves pospuso él; cuando Android las quita por estar
  pospuestas no se borra nada de la isla, y cuando vuelven no se vuelven a anunciar.
  Si el usuario pulsó "Borrar" mientras estaba pospuesto, se cancela al volver.

### Ajustes nuevos (pantalla "Barra de arriba" y sección en avisos)
Activar barra · color de fondo · color de iconos y texto · tamaño de letra · hora con segundos ·
fecha · % de batería · iconos de notificaciones (sí/no, máximo) · wifi · cobertura · modo de sonido ·
margen lateral · ocultar ventanita de Android · botón "Ajustes de notificaciones de Android".

## Qué queda al criterio de quien lo construya
- Hora en 12 o 24 h: sigue el ajuste del sistema (decisión de Claude).
- Dibujo exacto de los iconos (estilo coherente con `IslandIcons`).
- Duración exacta del posponer (lo mínimo que evite la ventanita, del orden de 1–2 s).
- Orden interno de tareas, siempre con tests de la lógica pura (apartarse de la isla,
  qué iconos caben, posponer/volver, mapeo de acciones).

## Riesgos que solo se ven en un móvil real
- Si el posponer evita la ventanita en todos los móviles y si al volver suena otra vez.
- Que la barra cuadre al píxel con el alto de la de Android en cada móvil.
- Teclado desde una ventana de accesibilidad en algunas capas (One UI, MIUI).
Se añaden líneas al diagnóstico de la app para poder comprobarlo.
