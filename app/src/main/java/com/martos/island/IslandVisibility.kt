package com.martos.island

import com.martos.settings.IslandSettings

/**
 * Cuándo se esconde la isla. Ojo: la ventana de accesibilidad está por encima de la barra de estado,
 * así que sus insets siempre dicen "barra oculta" y no sirven para detectar pantalla completa.
 * Por eso aquí solo cuenta el interruptor de la app.
 */
object IslandVisibility {
    fun hiddenReason(settings: IslandSettings): String? =
        if (!settings.enabled) "desactivada en la app" else null
}
