package com.martos.island

import com.martos.settings.IslandSettings

/**
 * Cuándo se esconde la isla. Ojo: la ventana de accesibilidad está por encima de la barra de estado,
 * así que sus insets siempre dicen "barra oculta" y no sirven para detectar pantalla completa.
 * Por eso cuentan el interruptor de la app y la orientación.
 * En horizontal la cámara queda en un lado: la isla se esconde para no flotar en mitad de vídeos y juegos,
 * y vuelve sola al poner el móvil en vertical.
 */
object IslandVisibility {
    fun hiddenReason(settings: IslandSettings, landscape: Boolean = false): String? = when {
        !settings.enabled -> "desactivada en la app"
        landscape -> "móvil en horizontal"
        else -> null
    }
}
