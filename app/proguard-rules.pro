# El código de Martos se deja tal cual (servicios, reflexión de la barra, ajustes guardados por nombre).
# R8 solo optimiza las librerías (Compose, corrutinas…): eso es lo que hace que vaya fino.
-keep class com.martos.** { *; }
-dontobfuscate
