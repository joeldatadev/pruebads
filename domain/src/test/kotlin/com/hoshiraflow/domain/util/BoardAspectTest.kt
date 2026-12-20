package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.BoardTopology
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoardAspectTest {
    @Test
    fun `grilla usa columnas sobre filas`() {
        assertEquals(1.5f, BoardAspect.of(BoardTopology.CARTESIAN, rows = 4, cols = 6, cubeBlocks = 1)!!, 0.0001f)
    }

    @Test
    fun `cubo es cuadrado y el doble cubo es mas estrecho`() {
        assertEquals(1f, BoardAspect.of(BoardTopology.CUBE, 3, 3, cubeBlocks = 1)!!, 0.0001f)
        assertEquals(0.74f, BoardAspect.of(BoardTopology.CUBE, 4, 4, cubeBlocks = 2)!!, 0.0001f)
    }

    @Test
    fun `superficie no fuerza proporcion`() {
        assertNull(BoardAspect.of(BoardTopology.SURFACE, 5, 5, 1))
    }
}
