package com.martos.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.martos.permissions.PermissionSteps.Step

/** Pop-up que pide un permiso: explica para qué es y abre la pantalla de Ajustes justa. */
@Composable
fun PermissionDialog(step: Step, onGrant: () -> Unit, onLater: () -> Unit, onDone: () -> Unit, onRestricted: () -> Unit) {
    val (title, body) = when (step) {
        Step.ACCESSIBILITY -> "Activa Martos en Accesibilidad" to
            "Es lo que dibuja la isla y la barra de volumen encima de todo. En la lista, entra en Martos y actívalo. No lee lo que hay en otras apps."
        Step.NOTIFICATIONS -> "Deja que Martos vea las notificaciones" to
            "Así salen en la isla la música, las llamadas, Maps, el cronómetro, el temporizador y la grabadora. Nada sale del móvil."
        Step.NOTIFICATION_TYPES -> "Un último ajuste" to
            "En la pantalla que se abre, deja activados los cuatro tipos: En tiempo real, Conversaciones, Notificaciones y Silenciosas.\n\n«En tiempo real» es el del cronómetro, el temporizador y la grabadora: sin él no salen en la isla."
        Step.DND -> "Modo Silencio desde el volumen" to
            "Opcional. Para poder poner el móvil en Silencio desde el menú de la barra de volumen, activa Martos en la lista."
    }
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(body)
                if (step == Step.ACCESSIBILITY || step == Step.NOTIFICATIONS) {
                    Text("Si sale «Ajuste restringido»: en Info de la app, pulsa ⋮ arriba a la derecha → «Permitir ajustes restringidos» y vuelve aquí.")
                    TextButton(onClick = onRestricted) { Text("Abrir Info de la app") }
                }
            }
        },
        confirmButton = { Button(onClick = onGrant) { Text("Abrir ajustes") } },
        dismissButton = {
            if (step == Step.NOTIFICATION_TYPES) TextButton(onClick = onDone) { Text("Ya está") }
            else TextButton(onClick = onLater) { Text("Ahora no") }
        },
    )
}
