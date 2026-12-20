package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.BoardTopology

/** Proporción (ancho/alto) que debe tener el área del tablero, o null si no fuerza ninguna. */
object BoardAspect {
    fun of(topology: BoardTopology, rows: Int, cols: Int, cubeBlocks: Int): Float? = when (topology) {
        // Las superficies varían mucho de forma: SurfaceProjection.fit() encaja el modelo.
        BoardTopology.SURFACE -> null
        BoardTopology.CUBE -> if (cubeBlocks > 1) 0.74f else 1f
        else -> cols.toFloat() / rows
    }
}
