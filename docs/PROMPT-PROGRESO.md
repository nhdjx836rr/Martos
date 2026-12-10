# Prompt para mejorar (pégalo en otra IA)

> **Instrucciones para la IA que lea esto:** abajo está el estado completo de mi app Android "Martos".
> Quiero que **reescribas y mejores este prompt** para dárselo después a Claude (que es quien programa la app).
> Hazlo más claro, ordenado y concreto. Señala lo que falte o sea ambiguo. Propón prioridades para las próximas versiones
> y criterios de "bien hecho" para cada cosa. Mantén todos los datos técnicos. No inventes funciones que no estén aquí:
> si propones algo nuevo, márcalo como **propuesta**. Devuélveme solo el prompt mejorado, en español.

---

## Qué es Martos

Martos es una app para Android (Android 12 o superior) que personaliza el móvil con una estética propia y animaciones muy fluidas.
La quiero promocionar en TikTok, que tenga muy buenas reseñas y, más adelante, monetizarla.
Todo tiene que verse **perfecto**: sin tirones, sin parpadeos, con animaciones suaves y con todo personalizable desde la app.

- Código: Kotlin + Jetpack Compose. Repositorio público en GitHub, rama de trabajo `feat/isla`.
- Cada cambio se compila solo en GitHub y se publica como APK en: https://github.com/nhdjx836rr/Martos/releases/download/ultima/Martos.apk
- Tiene una web de descarga con un vídeo-anuncio y una lista de novedades que se actualiza con cada versión.
- Versión actual: 0.1.6x.

## Lo que ya funciona

### 1. Isla dinámica (encima de la cámara, en todas las apps)
- Una píldora negra sobre la cámara que se expande con animación y enseña lo que está pasando:
  música (carátula, ecualizador, barra de progreso, botones; tocarla abre la app que suena),
  carga (con una línea verde que rodea la isla al enchufar), cronómetro y temporizador, llamadas,
  alarmas, grabadora, descargas, navegación, linterna (con brillo regulable), modo silencio y vibración,
  auriculares y mensajes.
- **Ruleta:** hasta 4 actividades a la vez (una de cada tipo). Tocar la burbuja de al lado cambia a la siguiente.
- Animaciones de tipo resorte, gelatina, suave… con velocidad ajustable. Se recoge sola tras unos segundos.
- Se esconde con el móvil en horizontal.
- Personalizable: tamaño, posición, esquinas, color, transparencia, brillo de borde, Material You,
  tipo de animación, qué actividades salen y qué apps se ignoran.

### 2. Barra de volumen propia
- Sustituye a la de Android. Varios estilos: píldora, tarjeta, línea neón, segmentos, anillo, isla, abajo.
- Mantener pulsado abre un panel con los volúmenes de llamada, tono, notificaciones y alarma, y los modos Sonido, Vibración y Silencio.
- Sale y se esconde con la misma animación, desde el lado.

### 3. Barra de arriba propia (nueva)
- Martos dibuja su propia barra de estado: hora, iconos de notificaciones, wifi, cobertura, vibración o silencio y batería.
- Estilo **píldoras**: una píldora a cada lado de la isla, del mismo alto que ella, con iconos gorditos del mismo tamaño.
  Cuando la isla se abre, las píldoras se encogen con un muelle y lo que no cabe se desvanece. También hay estilo "barra entera".
- Personalizable: colores, tamaño de letra, segundos, fecha, % de batería, cuántos iconos de avisos, qué iconos salen y márgenes.

### 4. Avisos estilo isla (nuevo)
- Los mensajes salen en la isla con los botones de esa app (Responder, Marcar como leído…) y "Borrar".
- **Responder** abre un cuadro de texto en la isla con el teclado normal.
- La ventanita de Android se evita posponiendo el aviso un instante (se puede desactivar). El aviso sigue en el panel.

## Cómo está hecho (para que no se rompa)
- La isla, la barra y el volumen son ventanas de un servicio de accesibilidad (es lo único que permite dibujar encima de la barra de estado). No lee el contenido de otras apps.
- Las notificaciones y la música llegan por el acceso a notificaciones. Nada sale del teléfono.
- La lógica se prueba con más de 220 tests automáticos. Se trabaja así: primero el test, luego el código.
- No hay emulador en el entorno de Claude: los cambios visuales los pruebo yo en mi móvil y le digo qué falla.

## Límites conocidos de Android
- Ninguna app puede quitar la barra de Android ni la ventanita de los avisos de otras apps directamente: se tapan o se esquivan.
- Con un vídeo a pantalla completa en vertical, la barra de Martos puede seguir visible (Android no avisa de cuándo oculta la suya).
- En algunos móviles (Samsung, Xiaomi) el teclado desde la isla o el truco de la ventanita pueden comportarse distinto.

## Lo siguiente que quiero
1. **Pulir la barra de arriba** hasta que quede preciosa y minimalista, con animaciones.
2. **Launcher propio (pantalla de inicio)** con la misma estética, para poder personalizarlo todo.
   Al abrirlo, que salga el aviso de Android para elegir Martos como app de inicio.
   Poco a poco: primero algo pequeño y muy pulido.
3. Ideas pendientes de decidir: luz en los bordes al llegar un aviso, pantalla de carga animada,
   anillo de batería alrededor de la cámara, temas listos de un toque y colores según la carátula de la música.
4. Monetización: decidir entre anuncios o donaciones en la web y una versión Pro (por ejemplo, temas y efectos extra).

## Reglas
- Textos de la app en español, tono cercano.
- Nada que imite marcas o diseños de otras empresas (por ejemplo, nada de logos o nombres de Apple).
- Privacidad: nada de datos del usuario fuera del móvil.
- Cada versión: tests en verde, novedad en la web, APK publicado.
