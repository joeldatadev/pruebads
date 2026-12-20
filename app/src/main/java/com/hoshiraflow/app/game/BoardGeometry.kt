package com.hoshiraflow.app.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.util.CubeHitTester
import com.hoshiraflow.domain.util.CubeProjection
import com.hoshiraflow.domain.util.GridProjection
import com.hoshiraflow.domain.util.Polygons

/**
 * Geometría de un tablero ya encajado en un área de [width] x [height] px: dónde está
 * cada celda, qué celda hay bajo un punto y por dónde pasa el trazo al cruzar de una
 * celda a otra. Es lo único que GameScreen necesita saber de la topología.
 *
 * Añadir una estructura nueva = una clase que implemente esta interfaz + una rama en
 * [createBoardGeometry]. GameScreen (gesto, trazos, nodos, partículas) no cambia.
 */
interface BoardGeometry {
    val width: Float
    val height: Float
    val cellSize: Float

    fun center(cell: Cell): Offset

    /** Celda bajo [point], o null si no hay ninguna. */
    fun hit(point: Offset): Cell?

    /** Variante para arrastres (el punto ya está acotado al tablero). Por defecto igual a [hit]. */
    fun hitClamped(point: Offset): Cell? = hit(point)

    /** Punto por el que pasa el trazo al cruzar de [from] a [to]; null si va recto centro a centro. */
    fun edgeMidPoint(from: Cell, to: Cell): Offset? = null

    fun clamp(point: Offset): Offset =
        Offset(point.x.coerceIn(0f, width), point.y.coerceIn(0f, height))

    /** Dibuja el fondo del tablero (celdas, caras y líneas) con la forma propia de la topología. */
    fun DrawScope.drawGrid(board: Board)
}

/** Grilla cartesiana (campaña, infinito, maestro, timed procedural...). */
class GridGeometry(
    private val rows: Int,
    private val cols: Int,
    override val width: Float,
    override val height: Float
) : BoardGeometry {

    val cellWidth: Float = width / cols
    val cellHeight: Float = height / rows
    override val cellSize: Float = GridProjection.cellSize(width, height, rows, cols)

    override fun center(cell: Cell): Offset {
        val (x, y) = GridProjection.centerOf(cell, width, height, rows, cols)
        return Offset(x, y)
    }

    override fun hit(point: Offset): Cell? =
        GridProjection.cellAt(point.x, point.y, width, height, rows, cols)

    override fun hitClamped(point: Offset): Cell? =
        GridProjection.cellAtClamped(point.x, point.y, width, height, rows, cols)

    override fun DrawScope.drawGrid(board: Board) = drawGridCells(board, this@GridGeometry)
}

/** Cubo de 1..N bloques (3 caras por bloque) en proyección isométrica. */
class CubeGeometry(
    private val rows: Int,
    cols: Int,
    blocks: Int,
    override val width: Float,
    override val height: Float
) : BoardGeometry {

    private val layout = CubeProjection.fitCubeToArea(rows, width, height, blocks = blocks)
    val originX: Float get() = layout.originX
    val originY: Float get() = layout.originY
    override val cellSize: Float get() = layout.cellSize

    private val hitTester = CubeHitTester(rows, cols, blocks, layout.cellSize, layout.originX, layout.originY)

    override fun center(cell: Cell): Offset {
        val (x, y) = CubeProjection.centerOf(cell, rows, layout.cellSize, layout.originX, layout.originY)
        return Offset(x, y)
    }

    override fun hit(point: Offset): Cell? = hitTester.hit(point.x, point.y)

    override fun DrawScope.drawGrid(board: Board) = drawCubeFaces(board, this@CubeGeometry)

    override fun edgeMidPoint(from: Cell, to: Cell): Offset? {
        val a = CubeProjection.polygonOf(from, rows, layout.cellSize, layout.originX, layout.originY)
        val b = CubeProjection.polygonOf(to, rows, layout.cellSize, layout.originX, layout.originY)
        return Polygons.sharedEdgeMidpoint(a, b)?.let { Offset(it.first, it.second) }
    }
}

/**
 * Geometría para [board] en un área de [width] x [height], o null si todavía no hay
 * tamaño (primer frame) o si la topología necesita un dato que falta (SURFACE sin modelo).
 */
fun createBoardGeometry(board: Board, width: Float, height: Float): BoardGeometry? {
    if (width <= 0f || height <= 0f) return null
    return when (board.topology) {
        BoardTopology.SURFACE -> board.surface?.let { SurfaceGeometry(it, width, height) }
        BoardTopology.CUBE -> CubeGeometry(board.rows, board.cols, board.cubeBlocks, width, height)
        else -> GridGeometry(board.rows, board.cols, width, height)
    }
}
