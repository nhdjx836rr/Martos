# Martos: launcher v1 (diseño)

Fecha: 2026-12-10 · Rama `feat/isla` · Fase 2 de `2026-12-09-isla-dinamica-design.md`

## Por qué
El usuario quiere personalizarlo todo. La pantalla de inicio propia es un lienzo en blanco:
solo se ve lo de Martos (isla, barra en píldoras, apps). Poco a poco: v1 pequeña y muy pulida.

## Objetivos (v1, aprobados por el usuario)
- Martos se puede elegir como app de inicio; al abrir la app sale el aviso oficial de Android (RoleManager, ROLE_HOME), una vez.
- Inicio: fondo de pantalla del sistema, barra de Android oculta (solo si la barra de Martos está activa), reloj grande con fecha,
  apps fijadas por el usuario en rejilla, dock en píldora de cristal abajo (hasta 5 apps).
- Deslizar arriba: cajón de apps con buscador, fondo desenfocado, subida con muelle. Deslizar abajo: panel de notificaciones.
- Mantener pulsada una app: añadir/quitar del inicio, añadir/quitar del dock, información, desinstalar.
- Toque: el icono se hunde con un rebote. Se abre la app con la animación de Android desde el icono.
- Personalizable: tamaño y forma de iconos (círculo, cuadrado redondeado, original), nombres sí/no, columnas,
  estilo del reloj, estilo del dock, color de acento.

## No objetivos (v1)
Widgets, carpetas, packs de iconos, varias páginas, gestos extra, accesos directos de apps.

## Anti-objetivos
Que el inicio vaya lento o dé tirones; perder las apps fijadas; tapar la navegación del sistema;
tocar el funcionamiento de la isla, la barra o el volumen.

## Enfoque
Una `HomeActivity` nueva con filtro HOME en la misma app (comparte tema, ajustes y estética).
Apps con `LauncherApps` (lista, iconos, cambios al instalar/desinstalar, abrir). Ajustes y listas en el DataStore existente.
Lógica pura con tests: búsqueda/orden, listas fijadas, dock por defecto, gestos.
Descartado: un proceso o app aparte (duplicaría ajustes y estética).

## Decisiones de Claude
- Dock por defecto: teléfono, mensajes, cámara y navegador del sistema (si existen).
- Notificaciones: acción global del servicio de accesibilidad; si no está activo, la API del sistema.
- Búsqueda sin tildes ni mayúsculas; primero lo que empieza por el texto.
