package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CubeFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CubeHitTesterTest {

    private fun allCells(n: Int, blocks: Int) =
        (0 until blocks).flatMap { b ->
            CubeFace.entries.flatMap { f ->
                (0 until n).flatMap { u -> (0 until n).map { v -> Cell(u, v, b * 3 + f.ordinal) } }
            }
        }

    private fun checkEveryCellHitsItself(n: Int, blocks: Int) {
        val cellSize = 40f
        val (ox, oy) = 300f to 500f
        val tester = CubeHitTester(n, n, blocks, cellSize, ox, oy)
        for (cell in allCells(n, blocks)) {
            val poly = CubeProjection.polygonOf(cell, n, cellSize, ox, oy)
            val cx = poly.map { it.first }.average().toFloat()
            val cy = poly.map { it.second }.average().toFloat()
            assertEquals("n=$n blocks=$blocks $cell", cell, tester.hit(cx, cy))
        }
    }

    @Test
    fun `cada celda del cubo de un bloque se encuentra a si misma`() {
        checkEveryCellHitsItself(n = 3, blocks = 1)
        checkEveryCellHitsItself(n = 4, blocks = 1)
    }

    @Test
    fun `cada celda del cubo de dos bloques se encuentra a si misma`() {
        checkEveryCellHitsItself(n = 3, blocks = 2)
        checkEveryCellHitsItself(n = 4, blocks = 2)
    }

    @Test
    fun `fuera del cubo no hay celda`() {
        val tester = CubeHitTester(3, 3, 1, 40f, 300f, 500f)
        assertNull(tester.hit(-1000f, -1000f))
        assertNull(tester.hit(5000f, 5000f))
    }
}
