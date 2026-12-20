package com.hoshiraflow.domain.util

/**
 * Geometría 2D pura para polígonos de celdas (cubo y superficies 3D proyectadas).
 * Sin dependencias de Compose: se prueba en JVM.
 */
object Polygons {

    /** Punto en polígono por cruce de rayos (mismo algoritmo que usaba GameScreen). */
    fun contains(poly: List<Pair<Float, Float>>, x: Float, y: Float): Boolean {
        var inside = false
        for (current in poly.indices) {
            val next = if (current + 1 == poly.size) 0 else current + 1
            val (cx, cy) = poly[current]
            val (nx, ny) = poly[next]
            if ((cy > y) != (ny > y) && x < (nx - cx) * (y - cy) / (ny - cy) + cx) {
                inside = !inside
            }
        }
        return inside
    }

    /**
     * Punto medio de la arista que comparten dos polígonos (vértices a menos de
     * [tolerance] px), o null si comparten menos de 2 vértices. Se usa para que el trazo
     * pase por la arista al cruzar entre caras no coplanares.
     */
    fun sharedEdgeMidpoint(
        a: List<Pair<Float, Float>>,
        b: List<Pair<Float, Float>>,
        tolerance: Float = 1.0f
    ): Pair<Float, Float>? {
        val shared = mutableListOf<Pair<Float, Float>>()
        for (fp in a) for (tp in b) {
            if (kotlin.math.hypot(fp.first - tp.first, fp.second - tp.second) < tolerance) {
                shared.add(fp)
            }
        }
        if (shared.size < 2) return null
        return (shared[0].first + shared[1].first) / 2f to (shared[0].second + shared[1].second) / 2f
    }
}
