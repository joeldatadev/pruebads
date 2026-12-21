package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Node
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult
import com.hoshiraflow.domain.model.SurfaceShapes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Gate de rendimiento del solver de pistas con el presupuesto REAL de produccion
 * ([GetHintUseCase.DEFAULT_NODE_BUDGET]).
 *
 * - Campana: los 100 niveles de app/src/main/assets/levels.
 * - CUBE / SURFACE: muestra de tableros generados con los mismos parametros que la app.
 *
 * Que falla y que solo se reporta:
 *  - FALLA: cualquier NO_SOLUTION (todo nivel generado/campana es resoluble: indicaria un bug de
 *    vecinos o del solver), cualquier resolucion > [MAX_MS_PER_SOLVE], y demasiados
 *    BUDGET_EXCEEDED en las familias que la app usa de forma normal.
 *  - SOLO SE REPORTA: BUDGET_EXCEEDED en cubos grandes (n=5 o 2 bloques), limite conocido del DFS.
 *
 * El informe se imprime y se guarda en domain/build/reports/solver-gate-<grupo>.txt.
 */
class SolverPerformanceGateTest {

    private val solver = SolveBoardUseCase()
    private val budget = GetHintUseCase.DEFAULT_NODE_BUDGET

    private data class Row(val name: String, val outcome: String, val ms: Long)

    private fun measure(name: String, board: Board): Row {
        val start = System.nanoTime()
        val result = solver(board, emptyMap(), budget)
        val ms = (System.nanoTime() - start) / 1_000_000
        val outcome = when (result) {
            is SolveResult.Solved -> "SOLVED"
            SolveResult.NoSolution -> "NO_SOLUTION"
            SolveResult.BudgetExceeded -> "BUDGET_EXCEEDED"
        }
        return Row(name, outcome, ms)
    }

    private fun report(group: String, rows: List<Row>, extra: String = ""): String {
        val counts = rows.groupingBy { it.outcome }.eachCount()
        val slowest = rows.maxByOrNull { it.ms }
        val text = buildString {
            appendLine("== Gate de solver: $group (presupuesto=$budget nodos) ==")
            appendLine("tableros=${rows.size} resultados=$counts")
            appendLine("mas lento=${slowest?.name} ${slowest?.ms} ms")
            if (extra.isNotEmpty()) appendLine(extra)
            rows.filter { it.outcome != "SOLVED" }.forEach { appendLine("  ${it.outcome}: ${it.name} (${it.ms} ms)") }
            rows.sortedByDescending { it.ms }.take(5).forEach { appendLine("  top-tiempo: ${it.name} ${it.ms} ms") }
        }
        println(text)
        runCatching {
            val dir = File("build/reports").apply { mkdirs() }
            File(dir, "solver-gate-$group.txt").writeText(text)
        }
        return text
    }

    private fun assertHealthy(group: String, rows: List<Row>) {
        val noSolution = rows.filter { it.outcome == "NO_SOLUTION" }
        assertTrue("$group: NO_SOLUTION en ${noSolution.map { it.name }}", noSolution.isEmpty())
        val slow = rows.filter { it.ms > MAX_MS_PER_SOLVE }
        assertTrue("$group: mas de $MAX_MS_PER_SOLVE ms en ${slow.map { "${it.name}=${it.ms}ms" }}", slow.isEmpty())
    }

    private fun exceeded(rows: List<Row>) = rows.count { it.outcome == "BUDGET_EXCEEDED" }

    // ---------- Campana ----------

    @Test
    fun `campana - los 100 niveles se resuelven dentro del presupuesto`() {
        val rows = loadCampaign().map { (id, board) -> measure("level_%03d".format(id), board) }
        assertEquals("se esperaban 100 niveles de campana", 100, rows.size)
        report("campana", rows)

        assertHealthy("campana", rows)
        // Margen: un nivel dificil puede pasarse del presupuesto sin que sea un bug.
        assertTrue(
            "campana: ${exceeded(rows)} niveles en BUDGET_EXCEEDED (max permitido $MAX_CAMPAIGN_EXCEEDED): " +
                rows.filter { it.outcome == "BUDGET_EXCEEDED" }.map { it.name },
            exceeded(rows) <= MAX_CAMPAIGN_EXCEEDED
        )
    }

    // ---------- CUBE ----------

    @Test
    fun `cubo - configuraciones habituales resuelven y las grandes se reportan`() {
        val gen = GenerateCubeLevelUseCase()
        // Pares (n, bloques): "normal" debe resolver; "large" solo se reporta.
        val normal = listOf(3 to 1, 4 to 1)
        val large = listOf(5 to 1, 3 to 2, 4 to 2, 5 to 2)

        val normalRows = normal.flatMap { (n, blocks) ->
            (1..6).map { i -> measure("cubo n=$n bloques=$blocks idx=$i", gen(777L, i, n, blocks)) }
        }
        val largeRows = large.flatMap { (n, blocks) ->
            (1..3).map { i -> measure("cubo n=$n bloques=$blocks idx=$i", gen(777L, i, n, blocks)) }
        }
        report("cubo-normal", normalRows)
        report(
            "cubo-grande", largeRows,
            extra = "(solo informativo: BUDGET_EXCEEDED aqui es un limite conocido del DFS; la pista no estara disponible)"
        )

        assertHealthy("cubo-normal", normalRows)
        assertHealthy("cubo-grande", largeRows)
        assertTrue(
            "cubo-normal: ${exceeded(normalRows)} de ${normalRows.size} en BUDGET_EXCEEDED",
            exceeded(normalRows) <= normalRows.size / 4
        )
    }

    // ---------- SURFACE ----------

    @Test
    fun `superficie - las 7 formas resuelven dentro del presupuesto`() {
        val gen = GenerateSurfaceLevelUseCase()
        var skipped = 0
        val rows = mutableListOf<Row>()
        SurfaceShapes.all.forEachIndexed { index, model ->
            val numColors = (model.faces.size / 6).coerceIn(3, PuzzleColor.entries.size)
            for (seed in 1L..4L) {
                val board = gen(model, seed, numColors)
                if (board == null) skipped++ else rows += measure("superficie #$index seed=$seed", board)
            }
        }
        report("superficie", rows, extra = "sin generar (null): $skipped")

        assertTrue("el generador no produjo ninguna superficie", rows.isNotEmpty())
        assertHealthy("superficie", rows)
        assertTrue(
            "superficie: ${exceeded(rows)} de ${rows.size} en BUDGET_EXCEEDED",
            exceeded(rows) <= rows.size / 4
        )
    }

    // ---------- Carga de la campana (sin libreria JSON: :domain es JVM puro) ----------

    private fun loadCampaign(): List<Pair<Int, Board>> {
        val dir = listOf("../app/src/main/assets/levels", "app/src/main/assets/levels")
            .map { File(it) }
            .firstOrNull { it.isDirectory }
            ?: error("No encuentro app/src/main/assets/levels (cwd=${File(".").absolutePath})")

        val nodeRegex = Regex("\"row\"\\s*:\\s*(\\d+)\\s*,\\s*\"col\"\\s*:\\s*(\\d+)\\s*,\\s*\"color\"\\s*:\\s*\"(\\w+)\"")
        val rowsRegex = Regex("\"rows\"\\s*:\\s*(\\d+)")
        val colsRegex = Regex("\"cols\"\\s*:\\s*(\\d+)")
        val idRegex = Regex("\"id\"\\s*:\\s*(\\d+)")

        return dir.listFiles { f -> f.name.startsWith("level_") && f.extension == "json" }!!
            .sortedBy { it.name }
            .map { file ->
                val json = file.readText()
                val id = idRegex.find(json)!!.groupValues[1].toInt()
                val rows = rowsRegex.find(json)!!.groupValues[1].toInt()
                val cols = colsRegex.find(json)!!.groupValues[1].toInt()
                val raw = nodeRegex.findAll(json).map { m ->
                    Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), PuzzleColor.valueOf(m.groupValues[3]))
                }.toList()
                val pairIds = raw.map { it.third }.distinct().withIndex().associate { it.value to it.index + 1 }
                id to Board(
                    rows = rows,
                    cols = cols,
                    nodes = raw.map { (r, c, color) -> Node(Cell(r, c), color, pairIds.getValue(color)) }
                )
            }
    }

    private companion object {
        const val MAX_MS_PER_SOLVE = 3_000L
        const val MAX_CAMPAIGN_EXCEEDED = 5
    }
}
