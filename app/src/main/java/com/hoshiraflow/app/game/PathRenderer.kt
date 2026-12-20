package com.hoshiraflow.app.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.PuzzleColor

private val GLOW_WIDTHS = floatArrayOf(0.95f, 0.78f, 0.62f, 0.46f)
private val GLOW_ALPHAS = floatArrayOf(0.05f, 0.08f, 0.12f, 0.18f)

/**
 * Los trazos del tablero como [Path] reutilizables. Se construyen UNA vez por frame con
 * [update] y se pintan dos veces (halo de neón y trazo nítido) con [drawPathLayer], en vez
 * de reconstruir la misma geometría para cada capa. No escribe ningún estado de layout:
 * toda la geometría viene de [BoardGeometry].
 */
internal class PathLayer {
    private val paths = ArrayList<Path>()
    private val colors = ArrayList<PuzzleColor>()

    var size: Int = 0
        private set

    fun pathAt(index: Int): Path = paths[index]
    fun colorAt(index: Int): PuzzleColor = colors[index]

    fun update(
        board: Board,
        geometry: BoardGeometry,
        activeColor: PuzzleColor?,
        dragPosition: Offset?
    ) {
        size = 0
        val cellSize = geometry.cellSize

        board.paths.forEach { (color, cells) ->
            val isActiveDrag = color == activeColor && dragPosition != null && cells.isNotEmpty()
            if (cells.size < 2 && !isActiveDrag) return@forEach

            val path = if (size < paths.size) paths[size].also { it.rewind() } else Path().also { paths.add(it) }
            if (size < colors.size) colors[size] = color else colors.add(color)
            size++

            val first = geometry.center(cells[0])
            path.moveTo(first.x, first.y)

            for (i in 1 until cells.size) {
                val center = geometry.center(cells[i])

                // Cubo/superficie: al cruzar de una cara a otra el trazo pasa por la arista.
                geometry.edgeMidPoint(cells[i - 1], cells[i])?.let { path.lineTo(it.x, it.y) }

                path.lineTo(center.x, center.y)
            }

            if (isActiveDrag) {
                val lastCenter = geometry.center(cells.last())
                val dx = dragPosition.x - lastCenter.x
                val dy = dragPosition.y - lastCenter.y

                val maxReach = cellSize * 0.8f
                val dist = kotlin.math.hypot(dx, dy)

                val clampedEnd = if (dist > maxReach) {
                    Offset(
                        lastCenter.x + dx / dist * maxReach,
                        lastCenter.y + dy / dist * maxReach
                    )
                } else {
                    dragPosition
                }
                path.lineTo(clampedEnd.x, clampedEnd.y)
            }
        }
    }
}

/**
 * Pinta los trazos de [layer]. [glow] = true dibuja el halo de neón (capas concéntricas,
 * sin blur para no recalcular un desenfoque de pantalla completa por movimiento de dedo);
 * false dibuja el trazo nítido con su núcleo claro.
 *
 * Modo cronometrado: una vez que un color conecta, su línea se desvanece y deja de
 * dibujarse ([colorClearAlpha]) en vez de quedarse hasta completar el tablero.
 */
internal fun DrawScope.drawPathLayer(
    layer: PathLayer,
    cellSize: Float,
    glow: Boolean,
    colorClearAlpha: Map<PuzzleColor, Animatable<Float, AnimationVector1D>> = emptyMap()
) {
    for (index in 0 until layer.size) {
        val path = layer.pathAt(index)
        val pathColor = layer.colorAt(index)

        val clear = colorClearAlpha[pathColor]?.value ?: 1f
        if (clear <= 0.001f) continue
        val baseColor = pathColor.toComposeColor()

        if (glow) {
            for (i in GLOW_WIDTHS.indices) {
                drawPath(
                    path = path,
                    color = baseColor.copy(alpha = GLOW_ALPHAS[i] * clear),
                    style = Stroke(width = cellSize * GLOW_WIDTHS[i], cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            continue
        }

        drawPath(
            path = path,
            color = baseColor.copy(alpha = clear),
            style = Stroke(width = cellSize * 0.28f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Capa central brillante: núcleo claro fino sobre el color base (look neón).
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.28f * clear),
            style = Stroke(width = cellSize * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
