package com.hoshiraflow.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PolygonsTest {

    private val square = listOf(0f to 0f, 10f to 0f, 10f to 10f, 0f to 10f)
    private val rightSquare = listOf(10f to 0f, 20f to 0f, 20f to 10f, 10f to 10f)
    private val farSquare = listOf(50f to 50f, 60f to 50f, 60f to 60f, 50f to 60f)
    private val diamond = listOf(5f to 0f, 10f to 5f, 5f to 10f, 0f to 5f)

    @Test
    fun `contains distingue dentro y fuera`() {
        assertTrue(Polygons.contains(square, 5f, 5f))
        assertFalse(Polygons.contains(square, 15f, 5f))
        assertFalse(Polygons.contains(square, -1f, 5f))
    }

    @Test
    fun `contains funciona con un rombo`() {
        assertTrue(Polygons.contains(diamond, 5f, 5f))
        assertFalse(Polygons.contains(diamond, 0.5f, 0.5f)) // esquina del cuadro, fuera del rombo
    }

    @Test
    fun `arista compartida devuelve su punto medio`() {
        assertEquals(10f to 5f, Polygons.sharedEdgeMidpoint(square, rightSquare))
    }

    @Test
    fun `poligonos separados no comparten arista`() {
        assertNull(Polygons.sharedEdgeMidpoint(square, farSquare))
    }

    @Test
    fun `un solo vertice compartido no es arista`() {
        val corner = listOf(10f to 10f, 20f to 10f, 20f to 20f, 10f to 20f)
        assertNull(Polygons.sharedEdgeMidpoint(square, corner))
    }
}
