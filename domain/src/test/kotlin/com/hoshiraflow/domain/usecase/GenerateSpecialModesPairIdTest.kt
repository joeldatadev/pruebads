package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión: el generador Challenge debe asignar un pairId único
 * por par (ambos extremos iguales, pares distintos diferentes y nunca 0).
 */
class GenerateSpecialModesPairIdTest {

    private val indices = listOf(1, 10, 20, 35)
    private val seeds = listOf(1L, 42L, 2024L)

    private fun assertPairIdsValidos(board: Board, etiqueta: String) {
        assertTrue("$etiqueta: sin nodos", board.nodes.isNotEmpty())
        board.nodes.forEach { assertTrue("$etiqueta: pairId 0 en $it", it.pairId != 0) }

        val porPair = board.nodes.groupBy { it.pairId }
        porPair.forEach { (id, nodos) ->
            assertEquals("$etiqueta: pairId $id debe tener 2 nodos", 2, nodos.size)
            assertEquals("$etiqueta: pairId $id mezcla colores", 1, nodos.map { it.color }.distinct().size)
        }
        assertEquals("$etiqueta: pairIds repetidos entre pares", board.nodes.size / 2, porPair.size)
    }

    @Test
    fun `Challenge asigna pairId unico por par`() {
        for (seed in seeds) for (i in indices) {
            assertPairIdsValidos(GenerateChallengeLevelUseCase().invoke(seed, i), "Challenge seed=$seed idx=$i")
        }
    }
}
