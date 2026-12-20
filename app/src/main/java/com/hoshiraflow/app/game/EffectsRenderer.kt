package com.hoshiraflow.app.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.PuzzleColor

internal data class ParticleBurst(
    val cell: Cell,
    val color: PuzzleColor,
    val progress: Animatable<Float, AnimationVector1D> = Animatable(0f)
)

internal fun DrawScope.drawParticles(
    particles: List<ParticleBurst>,
    geometry: BoardGeometry
) {
    val cellSize = geometry.cellSize
    val particleCount = 8
    particles.forEach { burst ->
        val progress = burst.progress.value
        if (progress <= 0f) return@forEach
        val center = geometry.center(burst.cell)
        val color = burst.color.toComposeColor().copy(alpha = (1f - progress).coerceIn(0f, 1f))
        val travelDistance = cellSize * 0.9f * progress
        val particleRadius = cellSize * 0.06f * (1f - progress * 0.5f)

        for (i in 0 until particleCount) {
            val angle = (2 * Math.PI / particleCount) * i
            val dx = (kotlin.math.cos(angle) * travelDistance).toFloat()
            val dy = (kotlin.math.sin(angle) * travelDistance).toFloat()
            drawCircle(color = color, radius = particleRadius, center = center + Offset(dx, dy))
        }
    }
}

// FIX: antes el centro salía de board.width * cellWidth; en CUBE/SURFACE (proyección
// isométrica) eso no es el centro del área dibujada y la onda nacía descentrada.
internal fun DrawScope.drawRipple(geometry: BoardGeometry, progress: Float) {
    val cellSize = geometry.cellSize
    val boardCenter = Offset(geometry.width / 2f, geometry.height / 2f)
    val maxRadius = kotlin.math.hypot(geometry.width, geometry.height) / 2f

    listOf(0f, 0.15f).forEach { delay ->
        val localProgress = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
        if (localProgress <= 0f) return@forEach
        val radius = maxRadius * localProgress
        val alpha = (1f - localProgress) * 0.5f
        drawCircle(
            color = Color(0xFFFFD54F).copy(alpha = alpha),
            radius = radius,
            center = boardCenter,
            style = Stroke(width = cellSize * 0.15f)
        )
    }
}
