package com.hoshiraflow.app.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.Button
import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.CellType
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.util.BoardAspect
import com.hoshiraflow.domain.util.BoardPathing
import com.hoshiraflow.domain.repository.DailyChallengeRepository
import com.hoshiraflow.domain.repository.GameSettings
import com.hoshiraflow.domain.repository.LevelRepository
import com.hoshiraflow.domain.repository.ProgressRepository
import com.hoshiraflow.domain.repository.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun GameScreen(
    levelId: Int,
    levelRepository: LevelRepository,
    progressRepository: ProgressRepository,
    dailyChallengeRepository: DailyChallengeRepository,
    settingsRepository: SettingsRepository,
    infiniteSeed: Long? = null,
    infiniteShape: com.hoshiraflow.domain.model.BoardShape? = null,
    dailyEpochDay: Long? = null,
    masterSeed: Long? = null,
    masterShape: com.hoshiraflow.domain.model.BoardShape? = null,
    isCubeCampaign: Boolean = false,
    isEmptyCube: Boolean = false,
    surfaceShapeIndex: Int? = null,
    infiniteSurfaceSeed: Long? = null,
    timedModeType: com.hoshiraflow.domain.model.TimedModeType? = null,
    timedSeed: Long? = null,
    onNextLevel: () -> Unit = {},
    onBackToLevelSelect: () -> Unit = {},
    onLevelRestarted: () -> Unit = {},
    onGoToMainMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val viewModel: GameViewModel = viewModel(
        key = "level=$levelId-infinite=$infiniteSeed-daily=$dailyEpochDay-master=$masterSeed-surface=$surfaceShapeIndex-isurface=$infiniteSurfaceSeed-timed=$timedModeType-tseed=$timedSeed-ishape=$infiniteShape-mshape=$masterShape",
        factory = GameViewModelFactory(levelRepository, progressRepository, dailyChallengeRepository)
    )
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val hapticController = remember { HapticController(context) }

    // La pausa vive en el ViewModel: congela el reloj cronometrado y el "Tiempo:" del nivel.
    val isPaused = uiState.isPaused

    // App en segundo plano => pausa automática (antes el reloj seguía corriendo).
    val lifecycleOwner = remember(context) { context.findLifecycleOwner() }
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) viewModel.setPaused(true)
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            viewModel.onScreenDisposed()
        }
    }

    // Partida siempre en vertical (el tablero y los overlays están pensados para portrait).
    // Con configChanges en el manifest esto no recrea la Activity ni pierde la navegación.
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { activity?.requestedOrientation = previous }
    }

    // Salir a mitad de una partida cronometrada pide confirmación (y pausa el reloj mientras tanto).
    var pendingExit by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pausedByDialog by remember { mutableStateOf(false) }
    fun requestExit(action: () -> Unit) {
        if (timedModeType != null && !uiState.timedFinished) {
            pausedByDialog = !uiState.isPaused
            viewModel.setPaused(true)
            pendingExit = action
        } else {
            action()
        }
    }
    BackHandler(enabled = timedModeType != null && !uiState.timedFinished) {
        requestExit(onBackToLevelSelect)
    }
    pendingExit?.let { action ->
        val dismiss = {
            pendingExit = null
            if (pausedByDialog) viewModel.setPaused(false)
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("¿Salir de la partida?") },
            text = { Text("Perderás el progreso de esta partida cronometrada.") },
            confirmButton = { TextButton(onClick = { pendingExit = null; action() }) { Text("Salir") } },
            dismissButton = { TextButton(onClick = dismiss) { Text("Seguir jugando") } }
        )
    }

    // El ripple de "nivel completo" se veía tapado al instante por el overlay: se retrasa
    // 650 ms la aparición del overlay para que la onda se luzca.
    var showCompleteOverlay by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.isLevelComplete, uiState.isPerfectBoard) {
        if (uiState.isLevelComplete) {
            delay(if (uiState.isPerfectBoard) 1_150 else 650)
            showCompleteOverlay = true
        } else {
            showCompleteOverlay = false
        }
    }

    val settings by settingsRepository.observeSettings().collectAsState(initial = GameSettings())
    LaunchedEffect(settings.hapticsEnabled) {
        hapticController.enabled = settings.hapticsEnabled
    }

    LaunchedEffect(levelId, infiniteSeed, dailyEpochDay, masterSeed, isCubeCampaign, isEmptyCube, surfaceShapeIndex, infiniteSurfaceSeed, timedModeType, timedSeed) {
        val selectedShape: com.hoshiraflow.domain.model.BoardShape? = when {
            infiniteSeed != null -> infiniteShape
            masterSeed != null -> masterShape
            else -> null
        }
        when {
            dailyEpochDay != null -> viewModel.loadDailyChallenge(dailyEpochDay)
            timedModeType != null && timedSeed != null -> viewModel.loadTimedMode(timedModeType, timedSeed)
            surfaceShapeIndex != null -> viewModel.loadSurfaceLevel(surfaceShapeIndex, levelId)
            infiniteSurfaceSeed != null -> viewModel.loadInfiniteSurfaceLevel(levelId, infiniteSurfaceSeed)
            isEmptyCube -> viewModel.loadDuoCube(levelId)
            isCubeCampaign -> viewModel.loadCubeLevel(levelId)
            infiniteSeed != null -> viewModel.loadInfiniteLevel(levelId, infiniteSeed, selectedShape)
            masterSeed != null -> viewModel.loadMasterLevel(levelId, masterSeed, selectedShape)
            else -> viewModel.loadLevel(levelId)
        }
    }

    val particles = remember { mutableStateMapOf<String, ParticleBurst>() }
    val nodeScales = remember { mutableStateMapOf<Cell, Animatable<Float, AnimationVector1D>>() }
    val rippleProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Modo cronometrado: cada color, al desvanecerse (ver PathRenderer/NodeRenderer), "explota"
    // y deja de pintarse — se reinicia por completo en cada nivel nuevo (timedLevelsSolved
    // cambia) para que un color ya limpiado en el tablero anterior no nazca invisible.
    val timedClearAlpha = remember(uiState.timedLevelsSolved) {
        mutableStateMapOf<PuzzleColor, Animatable<Float, AnimationVector1D>>()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GameEvent.NodeSnapped -> {
                    hapticController.onColorConnected()
                    scope.launch { animateSnap(nodeScales, event.cell) }
                }
                is GameEvent.ColorCompleted -> {
                    val burstId = "${event.color}-${System.nanoTime()}"
                    particles[burstId] = ParticleBurst(cell = event.atCell, color = event.color)
                    scope.launch {
                        particles[burstId]?.progress?.animateTo(1f, tween(500, easing = LinearEasing))
                        particles.remove(burstId)
                    }
                    // Se probó que la línea desapareciera sola al completar un color,
                    // pero se ve raro con el fondo de la casilla quedándose quieto —
                    // se desactiva por ahora (queda la infraestructura por si se retoma
                    // más adelante con el fondo también desapareciendo).
                }
                GameEvent.LevelCompleted -> {
                    hapticController.onLevelComplete()
                    scope.launch {
                        rippleProgress.snapTo(0f)
                        rippleProgress.animateTo(1f, tween(900, easing = LinearEasing))
                    }
                }
                GameEvent.InvalidMove -> hapticController.onInvalidMove()
                is GameEvent.PairNear -> {
                    if (event.level == com.hoshiraflow.domain.util.PairProximity.ADJACENT) {
                        hapticController.onPairAdjacent()
                        scope.launch { animatePulse(nodeScales, event.target, peak = 1.22f) }
                    } else {
                        hapticController.onPairNear()
                        scope.launch { animatePulse(nodeScales, event.target, peak = 1.12f) }
                    }
                }
                GameEvent.PerfectBoard -> {
                    hapticController.onPerfectBoard()
                    // Segunda onda: un "eco" del ripple de nivel completado.
                    scope.launch {
                        delay(380)
                        rippleProgress.snapTo(0f)
                        rippleProgress.animateTo(1f, tween(900, easing = LinearEasing))
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            uiState.isLoading -> CircularProgressIndicator()
            uiState.errorMessage != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Error: ${uiState.errorMessage}", color = Color.White)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onBackToLevelSelect) { Text("Volver") }
            }
            uiState.board != null -> {
                val board = uiState.board!!
                val totalColors by remember(board) {
                    derivedStateOf { board.nodes.map { it.color }.distinct().size }
                }
                val progressText by remember(uiState.connectedColors, totalColors) {
                    derivedStateOf { "${uiState.connectedColors.size} / $totalColors" }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F172A)) // Base background
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.setPaused(true) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B))
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pausa", tint = Color.White)
                        }

                        if (timedModeType != null) {
                            val remainingMs = uiState.timedRemainingMs ?: 0L
                            val totalSec = (remainingMs / 1000).toInt()
                            val timeLabel = "%d:%02d".format(totalSec / 60, totalSec % 60)
                            val urgent = remainingMs in 1..10_000L
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "⏱ $timeLabel",
                                    color = if (urgent) Color(0xFFEF4444) else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                                Spacer(modifier = Modifier.width(12.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF59E0B).copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        "★ ${uiState.timedScore}",
                                        color = Color(0xFFF59E0B),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                                }
                                if (uiState.timedMultiplier > 1) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                            .background(Color(0xFFEF4444).copy(alpha = 0.18f))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            "🔥 ×${uiState.timedMultiplier}",
                                            color = Color(0xFFFCA5A5),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                                    }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (dailyEpochDay != null) {
                                    Text("🔥 Daily ", color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                                } else {
                                    Text("Nivel $levelId ", color = Color.White.copy(alpha = 0.7f), fontWeight = FontWeight.Medium)
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                                        .background(Color(0xFF10B981).copy(alpha = 0.15f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        progressText,
                                        color = Color(0xFF10B981),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp, style = TextStyle(fontFeatureSettings = "tnum"))
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                // Reset intencional: evitar feedback de error
                                viewModel.restartLevel()
                                onLevelRestarted()
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF1E293B))
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reiniciar nivel", tint = Color.White)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            BoardLayers(
                                board = board,
                                boardKey = "$levelId-$infiniteSeed-$dailyEpochDay",
                                connectedColors = uiState.connectedColors,
                                activeColor = uiState.activeColor,
                                nodeScales = nodeScales,
                                particles = particles.values.toList(),
                                rippleProvider = { rippleProgress.value },
                                colorClearAlpha = timedClearAlpha,
                                hint = if (timedModeType == null && !uiState.isLevelComplete && !uiState.timedFinished) uiState.hint else null,
                                hintPinned = uiState.isHintPinned,
                                onNodeTouched = { color, cell ->
                                    hapticController.onNodeTouch()
                                    scope.launch { animatePulse(nodeScales, cell) }
                                    viewModel.onNodeTouched(color, cell)
                                },
                                onDrag = { cells ->
                                    val color = viewModel.uiState.value.activeColor
                                    val beforeBoard = viewModel.uiState.value.board
                                    val beforeLen = color?.let { beforeBoard?.paths?.get(it)?.size } ?: 0
    
                                    viewModel.onDragBatch(cells)
    
                                    val afterBoard = viewModel.uiState.value.board
                                    val afterLen = color?.let { afterBoard?.paths?.get(it)?.size } ?: 0
    
                                    if (afterLen > beforeLen && color != null) {
                                        hapticController.onCellAdded(afterLen)
                                    }
                                },
                                onDragEnd = viewModel::onDragEnd,
                                onClearColor = { color -> viewModel.clearColorPath(color) }
                            )
                            if (timedModeType != null) {
                                TimedResultsOverlay(
                                    visible = uiState.timedFinished,
                                    score = uiState.timedScore,
                                    bestScore = maxOf(uiState.timedScore, uiState.timedBestScore),
                                    levelsSolved = uiState.timedLevelsSolved,
                                    isNewBest = uiState.timedScore > uiState.timedBestScore,
                                    onBackToLevelSelect = onBackToLevelSelect
                            )
                        }
                    }

                    if (timedModeType == null && !uiState.isLevelComplete && !uiState.timedFinished) {
                        val connectedColorsInBoardOrder = board.nodes
                            .map { it.color }
                            .distinct()
                            .filter { it in uiState.connectedColors }

                        if (connectedColorsInBoardOrder.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                connectedColorsInBoardOrder.forEach { color ->
                                    val locked = color in uiState.hintLockedColors
                                    val colorLabel = color.name.lowercase()
                                        .replaceFirstChar { it.uppercase() }
                                    FilterChip(
                                        selected = locked,
                                        onClick = { viewModel.toggleHintColorLock(color) },
                                        label = {
                                            Text(if (locked) "🔒 $colorLabel" else "Proteger $colorLabel")
                                        }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                            }
                        }

                        HintButton(
                            status = uiState.hintStatus,
                            onClick = { viewModel.requestHint() },
                            enabled = !uiState.isLoading && !isPaused,
                            hasHint = uiState.hint != null,
                            isPinned = uiState.isHintPinned,
                            onTogglePin = { viewModel.toggleHintPin() },
                            modifier = Modifier.padding(bottom = 12.dp)
                        )
                    }
                    }
                }

                // Overlays a nivel del Box raiz (hermanos del Column): ya no compiten por
                // altura con el tablero (weight) y cubren toda la pantalla de juego.
                LevelCompleteOverlay(
                    visible = showCompleteOverlay && uiState.isLevelComplete && timedModeType == null,
                    elapsedMs = uiState.elapsedMs,
                    isPerfect = uiState.isPerfectBoard,
                    onNextLevel = onNextLevel,
                    onBackToLevelSelect = onBackToLevelSelect,
                    onRetry = if (!uiState.isPerfectBoard) { { viewModel.restartLevel(); onLevelRestarted() } } else null
                )

                if (uiState.showMasterHintWarning) {
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissMasterHintWarning() },
                        title = { Text("Usar pista en modo Maestro") },
                        text = { Text("Pedir una pista invalidará el sello de Tablero perfecto en este nivel, incluso si reinicias después.") },
                        confirmButton = {
                            TextButton(onClick = { viewModel.requestHint(confirmedMasterWarning = true) }) {
                                Text("Usar pista")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { viewModel.dismissMasterHintWarning() }) {
                                Text("Cancelar")
                            }
                        }
                    )
                }

                PauseMenuOverlay(
                    visible = isPaused,
                    onResume = { viewModel.setPaused(false) },
                    onRestart = {
                        viewModel.setPaused(false)
                        viewModel.restartLevel()
                        onLevelRestarted()
                    },
                    onGoToLevelSelect = { requestExit(onBackToLevelSelect) },
                    onGoToMainMenu = { requestExit(onGoToMainMenu) }
                )
            }
        }
    }
}

private suspend fun animatePulse(
    scales: MutableMap<Cell, Animatable<Float, AnimationVector1D>>,
    cell: Cell,
    peak: Float = 1.3f
) {
    val anim = scales.getOrPut(cell) { Animatable(1f) }
    anim.animateTo(peak, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    anim.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
}

private suspend fun animateSnap(scales: MutableMap<Cell, Animatable<Float, AnimationVector1D>>, cell: Cell) {
    val anim = scales.getOrPut(cell) { Animatable(1f) }
    anim.animateTo(1.35f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    anim.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
}

@Composable
private fun BoardLayers(
    board: Board,
    boardKey: Any,
    connectedColors: Set<PuzzleColor>,
    nodeScales: Map<Cell, Animatable<Float, AnimationVector1D>>,
    particles: List<ParticleBurst>,
    rippleProvider: () -> Float,
    activeColor: PuzzleColor?,
    onNodeTouched: (PuzzleColor, Cell) -> Unit,
    onDrag: (List<Cell>) -> Unit,
    onDragEnd: () -> Unit,
    onClearColor: (PuzzleColor) -> Unit,
    colorClearAlpha: Map<PuzzleColor, Animatable<Float, AnimationVector1D>> = emptyMap(),
    hint: Hint? = null,
    hintPinned: Boolean = false
) {
    var dragPosition by remember { mutableStateOf<Offset?>(null) }

    var lastTapTime by remember { mutableStateOf(0L) }
    var lastTapCell by remember { mutableStateOf<Cell?>(null) }

    val currentBoardState by rememberUpdatedState(board)
    val currentConnectedState by rememberUpdatedState(connectedColors)

    // Paths de los trazos, reutilizados entre frames (ver PathRenderer.kt).
    val pathLayer = remember { PathLayer() }

    // Geometría del tablero (grilla, cubo o superficie 3D): layout, hit-test y puntos de
    // arista en un solo objeto, construido una vez por (topología, tamaño del box).
    // Ver BoardGeometry.kt: una topología nueva no toca esta pantalla.
    var boardBoxSize by remember { mutableStateOf(IntSize.Zero) }
    val geometry = remember(board.topology, board.rows, board.cols, board.cubeBlocks, board.surface, boardBoxSize) {
        createBoardGeometry(board, boardBoxSize.width.toFloat(), boardBoxSize.height.toFloat())
    }

    val ratio: Float? = BoardAspect.of(board.topology, board.rows, board.cols, board.cubeBlocks)

    Box(
        modifier = Modifier
            .padding(16.dp)
            .let { m -> if (ratio != null) m.aspectRatio(ratio) else m }
            .fillMaxSize()
            .onSizeChanged { boardBoxSize = it }
    ) {
        // Un único Canvas: orden de capas halo -> rejilla -> trazo -> nodos -> efectos.
        // Los renderers solo leen la geometría; no escriben estado de layout.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(boardKey, System.identityHashCode(board.nodes), geometry) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val geo = geometry
                        val downCell = geo?.hit(down.position)
                        val now = System.currentTimeMillis()
                        // Modo cronometrado: si el nivel cambia a mitad de este gesto
                        // (advanceTimedMode corre dentro del mismo drag), el arrastre
                        // debe soltarse en vez de seguir aplicando pasos calculados
                        // contra el tablero viejo sobre el tablero nuevo — eso dejaba
                        // "pegado" el táctil tras cada nivel resuelto a mitad de drag.
                        val gestureNodes = currentBoardState.nodes

                        var touchedColor: PuzzleColor? = null
                        var lastTrackedCell: Cell? = null

                        if (downCell != null) {
                            val liveBoard = currentBoardState
                            val liveConnected = currentConnectedState
                            val node = liveBoard.nodes.firstOrNull { it.cell == downCell }

                            val pathColor = liveBoard.paths.entries.firstOrNull { downCell in it.value }?.key
                            val candidate = node?.color ?: pathColor

                            if (candidate != null && (candidate !in liveConnected || node != null)) {
                                val isDoubleTap = node != null && downCell == lastTapCell && (now - lastTapTime) < 300
                                if (isDoubleTap) {
                                    onClearColor(candidate)
                                } else {
                                    onNodeTouched(candidate, downCell)
                                    touchedColor = candidate
                                    lastTrackedCell = downCell
                                }
                            }
                            lastTapTime = now
                            lastTapCell = downCell
                        }

                        dragPosition = down.position

                        try {
                        drag(down.id) { change ->
                            change.consume()
                            if (currentBoardState.nodes !== gestureNodes) return@drag
                            if (geo == null) return@drag
                            val clamped = geo.clamp(change.position)
                            dragPosition = clamped

                            val targetCell = geo.hitClamped(clamped)
                            val color = touchedColor

                            if (color != null && targetCell != null) {
                                if (currentBoardState.cellTypes[targetCell] == CellType.Void) {
                                    return@drag
                                }

                                val livePath = currentBoardState.paths[color]
                                val head = livePath?.lastOrNull() ?: lastTrackedCell

                                if (head != null && targetCell != head) {
                                    val steps = BoardPathing.crossedCells(currentBoardState, head, targetCell)
                                    val validSteps = steps.filter { currentBoardState.cellTypes[it] != CellType.Void }
                                    if (validSteps.isNotEmpty()) {
                                        onDrag(validSteps)

                                        lastTrackedCell = targetCell
                                    }
                                }
                            }
                        }

                        } finally {
                            dragPosition = null
                            onDragEnd()
                        }
                    }
                }
        ) {
            val geo = geometry ?: return@Canvas
            pathLayer.update(board, geo, activeColor, dragPosition)
            drawPathLayer(pathLayer, geo.cellSize, glow = true, colorClearAlpha)
            with(geo) { drawGrid(board) }
            drawPathLayer(pathLayer, geo.cellSize, glow = false, colorClearAlpha)
            drawNodes(board, geo, connectedColors, nodeScales, colorClearAlpha)
            drawParticles(particles, geo)
            val ripple = rippleProvider()
            if (ripple > 0f && ripple <= 1f) {
                drawRipple(geo, ripple)
            }
        }
        // Pista: misma caja/geometria que el tablero y sin gestos (el arrastre sigue en el Canvas).
        HintOverlay(hint = hint, isPinned = hintPinned, geometry = geometry)
    }
}

private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is LifecycleOwner) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

