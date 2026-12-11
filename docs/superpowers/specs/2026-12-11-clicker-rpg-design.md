# Clicker RPG (nombre provisional) — diseño

Fecha: 2026-12-11 · Plataforma: navegador (HTML/JS), pensado primero para móvil en vertical

> Este juego es **independiente de Martos** (la isla dinámica del Pixel 9). Vive en
> este repo solo porque es el único accesible desde esta sesión, en su propia
> carpeta (`clicker-rpg/`). Se puede mover a su propio repo cuando se quiera.

## Intención

Un **clicker RPG con idle** para **publicar y monetizar con anuncios**. El héroe
mata enemigos cada vez más fuertes, que sueltan botín con RNG. Lo que importa es
la **sensación de dopamina y recompensa** (la "retención"): el jugador debe notar
que siempre hay algo a punto de caer, de subir o de abrirse, y tener motivos para
volver mañana.

## Objetivos

- Bucle central que enganche en los primeros 60 segundos (primer nivel, primer
  botín, primera mejora).
- **Game feel** muy cuidado: números flotantes, críticos, partículas, vibración
  y sonido en cada golpe y en cada premio.
- Botín con suspense: rarezas por color, destellos distintos según la rareza y
  "casi" visibles cuando estuvo cerca de salir algo mejor.
- Retención: ganancias offline, recompensa diaria, misiones, cofre con
  temporizador, colección y prestigio.
- Anuncios **opcionales y con premio**, que se sientan como una recompensa más.
- Se juega bien en el móvil (el Pixel 9 es el dispositivo de prueba) y en el PC.
- Funciona sin conexión una vez cargado, e instalable como app desde Chrome.

## No-objetivos (primera versión)

- Servidor, cuentas, ranking online o multijugador.
- Compras con dinero real.
- Empaquetado para Android y Google Play: es la **Fase 2** (Capacitor + AdMob).
- Vídeos de marketing (tráiler, anuncios, redes): **Fase 3**, posiblemente con Remotion.
- Idiomas aparte del español, aunque los textos van separados para poder traducirlos.

## Anti-objetivos

- Anuncios que interrumpan el juego o que se muestren sin que el jugador los pida.
- Sensación de "pared" o de tener que pagar para avanzar.
- Que se trabe o gaste mucha batería en el móvil.
- Perder la partida (el guardado debe ser fiable).
- Un aspecto genérico o de plantilla: el estilo propio es parte del producto.

## Restricciones

- HTML, CSS y JavaScript, sin servidor y sin paso de compilación obligatorio, para
  poder abrirlo y probarlo directamente en el navegador.
- No pedir internet para jugar. La única excepción futura son los anuncios.
- Aquí no podemos generar ilustraciones: el arte es **vectorial (SVG/CSS) y
  procedural**, y los sonidos se sintetizan con Web Audio, sin archivos de audio.
- Debe poder envolverse más adelante en una app de Android sin reescribirlo:
  por eso los anuncios, el guardado y la vibración van detrás de pequeñas capas
  (ver "Arquitectura").

## Enfoques considerados

1. **Juego web puro, publicado en una web o itch.io.** Rápido y barato, pero los
   anuncios web pagan poco, hay que llevar el tráfico y no hay notificaciones.
2. **Núcleo web + empaquetado Android con Capacitor y AdMob.** Un solo código,
   anuncios con premio de verdad y notificaciones para la retención. Pide una
   cuenta de desarrollador de Google Play. **Elegido por el usuario.**
3. **Nativo (Unity, Godot o Kotlin).** Potente pero pesado, sin SDK de Android en
   este entorno y sin ventaja clara para un clicker 2D. Descartado.

**Decisión del usuario:** enfoque 2, empezando por el juego en el navegador (Fase 1).

## Diseño del juego

### Pantalla (vertical, móvil primero)

```
┌────────────────────────────┐
│ 💰 12.4K  ⚡ Poder 3.2K  💎 85 │  barra de recursos (siempre visible)
├────────────────────────────┤
│ Piso 47   ▓▓▓▓▓▓░░ Jefe en 3│
│                            │
│        (  enemigo  )       │  escena de combate: se toca para
│         ▓▓▓▓▓▓░ vida       │  pegar; el héroe pelea solo
│     🧙 héroe  🐾 aliados    │
├────────────────────────────┤
│ [Mejoras][Invocar][Objetos]│  pestañas
│ ┌────────────────────────┐ │
│ │ ⚔ Espada     Nv 12  ▶ │ │  panel inferior: cambia según la pestaña
│ │ 🛡 Armadura  Nv 8   ▶ │ │
│ │ 🍀 Suerte    Nv 3   ▶ │ │
│ └────────────────────────┘ │
└────────────────────────────┘
```

Esta disposición la definió el usuario (barra de recursos arriba, escena de
progreso en medio, panel de mejoras/invocación abajo). En escritorio se muestra
la misma columna, centrada.

### Estilo visual

Cartoon minimalista, con mucho color: formas simples en vector con contornos
gruesos, personajes muy expresivos que rebotan, se aplastan al recibir golpes y
sueltan partículas. Cada rareza tiene su color y su brillo (gris, verde, azul,
morado, dorado, arcoíris). Es dirección artística propuesta, sujeta a ajuste al
ver las primeras pantallas.

### Bucle de juego (decisiones tomadas por el diseñador, no por el usuario)

- **Ritmo mixto:** el héroe ataca solo a intervalos fijos (idle). Tocar al enemigo
  da golpes extra, con probabilidad de crítico y combos, para que jugar activo
  compense frente a dejarlo solo.
- **Pisos y jefes:** cada piso tiene varias oleadas de enemigos. Cada 10 pisos hay
  un jefe con temporizador. Si se agota, se retrocede un piso y se farmea.
- **Monedas:** 💰 oro (mejoras), 💎 gemas (invocar) y ⚡ poder (cifra total de
  fuerza; sirve de medida de progreso).
- **Mejoras:** lista de atributos que se compran con oro, con coste creciente
  (ataque, vida, crítico, velocidad, suerte, oro por kill...).
- **Botín:** los enemigos sueltan objetos con 6 rarezas, con bonos aleatorios.
  Hay una "barra de suerte" que garantiza un premio bueno tras cierto tiempo sin
  recibirlo. Un objeto mejor se equipa de un toque.
- **Invocar:** tiradas con gemas que dan aliados y mascotas, con rareza aleatoria
  y "pity" (premio asegurado cada X tiradas). Es donde más luce el RNG.
- **Prestigio:** el jugador reinicia el progreso a cambio de un bono permanente.
  Se desbloquea al llegar a cierto piso.
- **Retención:** ganancias offline con tope de horas, recompensa diaria con racha,
  misiones cortas y largas, y un cofre que se llena con el tiempo.
- **Anuncios opcionales (con premio):** doblar las ganancias offline, repetir una
  tirada, abrir un cofre extra o recuperar tras un jefe. Nunca interrumpen.

Los números concretos (curvas de coste, probabilidades, topes) los ajusta quien
construya, apoyándose en las reglas de arriba; ver "Qué se deja al constructor".

## Arquitectura (propuesta, para que Fase 2 sea posible)

- **Una sola página** con módulos de JavaScript (ES modules), sin dependencias
  obligatorias. Se permite usar una librería de animación (por ejemplo GSAP) si
  aporta claramente; si no, se hace a mano.
- **Estado del juego** separado de la interfaz: un objeto de estado único que se
  guarda y se carga, y la UI solo lo dibuja. Eso facilita ajustar el equilibrio.
- **Números grandes:** formateo con sufijos (K, M, B, T, aa, ab...) y control de
  desbordes.
- **Guardado:** `localStorage`, con copia de seguridad, versión del formato para
  migrar partidas viejas y botón de exportar/importar.
- **Capas intercambiables** para lo que cambiará en la app de Android:
  `AdService` (en el navegador, una versión simulada; en Fase 2, AdMob),
  `Storage`, `Haptics` y `Notifications`.
- **Audio:** efectos sintetizados con Web Audio. Con interruptor de sonido.
- **PWA:** manifiesto y service worker para instalar y jugar sin conexión.

## Fases

1. **Fase 1 (esta):** juego completo en el navegador, con anuncios simulados.
2. **Fase 2:** empaquetado con Capacitor, AdMob real, notificaciones y ficha de
   Google Play.
3. **Fase 3:** vídeos de marketing y mejoras guiadas por datos.

## Cómo sabremos que está bien (criterios de aceptación de la Fase 1)

- Se abre con un clic en el navegador del móvil y del PC, y se instala como app.
- Un jugador nuevo consigue su primer botín y su primera mejora en menos de un
  minuto, sin tutorial largo.
- Cerrar y volver a abrir mantiene la partida y calcula bien las ganancias offline.
- Matar, golpear, recibir botín e invocar tienen animación, sonido y vibración
  distintos por rareza.
- Los anuncios simulados solo salen cuando el jugador los pide.
- Va fluido (objetivo de 60 fps) en el Pixel 9.

## Qué se deja al constructor

- Curvas de equilibrio: costes, daño, probabilidades de rareza, "pity", topes de
  ganancias offline.
- Contenido: lista de enemigos, jefes, objetos, aliados y misiones, siguiendo el
  estilo y las rarezas descritos.
- Detalles de animación y sonido, y la elección de librería de animación.
- El nombre definitivo del juego (provisional: "Clicker RPG").

## Decisiones tomadas por el diseñador (sin confirmar con el usuario)

Para que las compruebes al leer. Cualquiera se puede cambiar:

- Ritmo mixto (idle + toques extra).
- Sin compras con dinero real en la primera versión.
- Anuncios siempre opcionales y con premio.
- Interfaz en español, textos separados para traducir.
- Las tres monedas (oro, gemas, poder) y el sistema de prestigio.
- Carpeta `clicker-rpg/` dentro de este repo, por ser el único accesible.
- Remotion queda como idea para la Fase 3 (marketing), no para el juego.
