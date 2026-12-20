package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CubeFace

/**
 * Hit-test del cubo (1..N bloques encadenados, 3 caras cada uno). Los polígonos se
 * calculan UNA vez al construirlo (antes se recalculaban en cada evento de drag).
 * Orden de búsqueda idéntico al original: bloque, cara, fila, columna.
 */
class CubeHitTester(
    rows: Int,
    cols: Int,
    blocks: Int,
    cellSize: Float,
    originX: Float,
    originY: Float
) {
    private val cells = ArrayList<Cell>()
    private val polygons = ArrayList<List<Pair<Float, Float>>>()

    init {
        for (block in 0 until blocks) {
            for (face in CubeFace.entries) {
                for (u in 0 until rows) {
                    for (v in 0 until cols) {
                        val cell = Cell(u, v, block * 3 + face.ordinal)
                        cells.add(cell)
                        polygons.add(CubeProjection.polygonOf(cell, rows, cellSize, originX, originY))
                    }
                }
            }
        }
    }

    fun hit(x: Float, y: Float): Cell? {
        for (i in polygons.indices) {
            if (Polygons.contains(polygons[i], x, y)) return cells[i]
        }
        return null
    }
}
