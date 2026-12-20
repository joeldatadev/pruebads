package com.hoshiraflow.app.game

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Consume todos los toques que llegan al scrim de un overlay. Sin esto, el tablero de
 * debajo seguía recibiendo gestos con el menú de pausa / resultados abiertos (se podía
 * dibujar en pausa, o seguir jugando tras "Se acabó el tiempo").
 */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
}
