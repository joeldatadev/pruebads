package com.hoshiraflow.app.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Node
import com.hoshiraflow.domain.model.PlaySource
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.repository.DailyChallengeRepository
import com.hoshiraflow.domain.repository.LevelRepository
import com.hoshiraflow.domain.repository.ProgressRepository
import com.hoshiraflow.domain.usecase.CheckLevelCompleteUseCase
import com.hoshiraflow.domain.usecase.GenerateChallengeLevelUseCase
import com.hoshiraflow.domain.usecase.GenerateEmptyCubeUseCase
import com.hoshiraflow.domain.usecase.GenerateMasterLevelUseCase
import com.hoshiraflow.domain.usecase.GenerateProceduralLevelUseCase
import com.hoshiraflow.domain.usecase.GetDailyChallengeSeedUseCase
import com.hoshiraflow.domain.usecase.RecordLevelCompletionUseCase
import com.hoshiraflow.domain.usecase.ValidateMoveUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import com.hoshiraflow.domain.model.HintResult
import com.hoshiraflow.domain.model.PerfectBoardTracker
import com.hoshiraflow.domain.usecase.GetHintUseCase
import com.hoshiraflow.domain.model.TimedStreak
import com.hoshiraflow.domain.util.PairProximityRule
import com.hoshiraflow.domain.util.PairProximityTracker
import com.hoshiraflow.domain.model.TimedCountdown

class GameViewModel(
    private val levelRepository: LevelRepository,
    private val progressRepository: ProgressRepository,
    private val dailyChallengeRepository: DailyChallengeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private val generateProceduralLevel = GenerateProceduralLevelUseCase()
    private val generateChallengeLevel = GenerateChallengeLevelUseCase()
    private val generateMasterLevel = GenerateMasterLevelUseCase()
    private val generateEmptyCube = GenerateEmptyCubeUseCase()
    private val getDailyChallengeSeed = GetDailyChallengeSeedUseCase()
    private val validateMove = ValidateMoveUseCase()
    private val checkComplete = CheckLevelCompleteUseCase()

    private val generateTimedLevel = com.hoshiraflow.domain.usecase.GenerateTimedLevelUseCase()
    private val recordLevelCompletion = RecordLevelCompletionUseCase(progressRepository, dailyChallengeRepository)

    /** Fuente de la partida en curso: decide qué se persiste al completar (ver RecordLevelCompletionUseCase). */
    private var playSource: PlaySource? = null
    private var startTime: Long = 0

    private var timedType: com.hoshiraflow.domain.model.TimedModeType? = null
    private var timedRandom: kotlin.random.Random = kotlin.random.Random.Default
    private var timedCountdown: TimedCountdown? = null
    private var timedJob: Job? = null
    private var timedRun: Int = 0
    private var timedGenerating: Boolean = false
    private var userPaused: Boolean = false
    private var pausedAtMs: Long = 0L
    private var lastInvalidAtMs: Long = 0L

    // Etapa 5: racha (Timed), tablero perfecto (Maestro) y proximidad a la pareja (todos los modos).
    private var streak = TimedStreak()
    private var levelDirty = false
    private var isMasterMode = false
    private fun resetStageTrackers(master: Boolean = false) {
        isMasterMode = master
        perfectTracker.reset()
        proximityTracker.resetAll()
    }
    private val perfectTracker = PerfectBoardTracker()
    private val getHintUseCase: GetHintUseCase = GetHintUseCase()
    private var hintJob: Job? = null

    private fun clearHint(keepWarning: Boolean = false) {
        hintJob?.cancel()
        hintJob = null
        _uiState.update { state ->
            state.copy(
                hint = null,
                hintStatus = HintStatus.IDLE,
                isHintPinned = false,
                showMasterHintWarning = if (keepWarning) state.showMasterHintWarning else false
            )
        }
    }

    fun dismissMasterHintWarning() {
        _uiState.update { it.copy(showMasterHintWarning = false) }
    }

    fun toggleHintPin() {
        _uiState.update { state ->
            if (state.hint == null) state else state.copy(isHintPinned = !state.isHintPinned)
        }
    }

    /**
     * Protege o libera un color ya conectado. Solo los colores protegidos explícitamente
     * se excluyen de las rutas que la pista puede rehacer.
     */
    fun toggleHintColorLock(color: PuzzleColor) {
        _uiState.update { state ->
            if (color !in state.connectedColors) return@update state
            val locked = if (color in state.hintLockedColors) {
                state.hintLockedColors - color
            } else {
                state.hintLockedColors + color
            }
            state.copy(hintLockedColors = locked)
        }
    }

    fun requestHint(confirmedMasterWarning: Boolean = false) {
        val currentState = _uiState.value
        val board = currentState.board ?: return
        if (timedType != null || currentState.isLoading || currentState.isLevelComplete || currentState.timedFinished) {
            return
        }
        if (currentState.hintStatus == HintStatus.SOLVING) return
        if (isMasterMode && perfectTracker.hintsUsed == 0 && !confirmedMasterWarning) {
            _uiState.update { it.copy(showMasterHintWarning = true) }
            return
        }

        hintJob?.cancel()
        _uiState.update {
            it.copy(
                hintStatus = HintStatus.SOLVING,
                isHintPinned = false,
                showMasterHintWarning = false
            )
        }

        val preferredColor = currentState.activeColor
        val protectedColors = currentState.hintLockedColors
        hintJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                getHintUseCase.resolve(
                    board = board,
                    preferred = preferredColor,
                    protectedColors = protectedColors
                )
            }
            if (!isActive) return@launch

            // El tablero puede cambiar mientras el solver trabaja en Dispatchers.Default.
            // Nunca aplicar una ruta calculada para una versión anterior.
            if (_uiState.value.board != board) {
                hintJob = null
                return@launch
            }

            when (result) {
                is HintResult.Found -> {
                    val hint = result.hint
                    if (hint.cells.isEmpty()) {
                        _uiState.update { it.copy(hintStatus = HintStatus.UNAVAILABLE) }
                        hintJob = null
                        return@launch
                    }

                    val solvedBoard = board.withPath(hint.color, hint.cells)
                    perfectTracker.onHint()
                    _uiState.update {
                        it.copy(
                            board = solvedBoard,
                            activeColor = null,
                            hint = null,
                            hintStatus = HintStatus.IDLE,
                            isHintPinned = false,
                            isPerfectBoard = false
                        )
                    }
                    proximityTracker.reset(hint.color)
                    checkProgress(solvedBoard, hint.color, hint.cells.lastOrNull())
                }

                HintResult.NothingToHint,
                HintResult.NoSolution,
                HintResult.BudgetExceeded -> {
                    _uiState.update {
                        it.copy(
                            hint = null,
                            hintStatus = HintStatus.UNAVAILABLE,
                            isHintPinned = false
                        )
                    }
                }
            }
            hintJob = null
        }
    }
    private val proximityTracker = PairProximityTracker()

    private fun publishStreak() {
        _uiState.update { it.copy(timedStreak = streak.streak, timedMultiplier = streak.multiplier) }
    }

    /** Reiniciar / borrar / rehacer: rompe la racha (si hay) y ensucia el nivel actual. */
    private fun breakStreak() {
        if (timedType == null) return
        levelDirty = true
        if (streak.streak != 0) {
            streak = streak.broken()
            publishStreak()
        }
    }

    private fun registerRewrite() {
        perfectTracker.onRewrite()
        breakStreak()
    }

    private fun emitProximity(board: Board, color: PuzzleColor) {
        if (color in _uiState.value.connectedColors) {
            proximityTracker.reset(color)
            return
        }
        val eval = PairProximityRule.evaluate(board, color)
        val target = eval.target ?: return
        proximityTracker.onLevel(color, eval.level)?.let {
            _events.tryEmit(GameEvent.PairNear(color, target, it))
        }
    }

    /** Los generadores (cubo, superficie, maestro...) pueden tardar: nunca en el hilo principal. */
    private suspend fun <T> generateOffMain(block: () -> T): Result<T> =
        withContext(Dispatchers.Default) { runCatching(block) }

    private fun inputBlocked(): Boolean {
        val s = _uiState.value
        return s.isPaused || s.timedGenerating || s.timedFinished || s.isLoading
    }

    /** Evita una ráfaga de vibraciones cuando el dedo se queda sobre una celda inválida. */
    private fun emitInvalidMove() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastInvalidAtMs >= 150L) {
            lastInvalidAtMs = now
            perfectTracker.onInvalidMove()
            _events.tryEmit(GameEvent.InvalidMove)
        }
    }

    fun loadLevel(levelId: Int) {
        clearHint()
        resetStageTrackers(master = false)
        playSource = PlaySource.Campaign(levelId)
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            runCatching { levelRepository.getLevel(levelId) }
                .onSuccess { board ->
                    _uiState.value = GameUiState(
                        isLoading = false,
                        board = board
                    )
                    startTime = System.currentTimeMillis()
                }
                .onFailure { e ->
                    _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
                }
        }
    }


    fun loadCubeLevel(levelId: Int) {
        resetStageTrackers(master = false)
        playSource = PlaySource.Cube(levelId)
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            runCatching { levelRepository.getCubeLevel(levelId) }
                .onSuccess { board ->
                    _uiState.value = GameUiState(
                        isLoading = false,
                        board = board
                    )
                    startTime = System.currentTimeMillis()
                }
                .onFailure { e ->
                    _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
                }
        }
    }

    fun loadDailyChallenge(epochDay: Long) {
        resetStageTrackers(master = false)
        playSource = PlaySource.Daily(epochDay)
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain {
                val challenge = getDailyChallengeSeed(java.time.LocalDate.ofEpochDay(epochDay))
                generateProceduralLevel(seed = challenge.seed, index = challenge.index)
            }.onSuccess { board ->
                _uiState.value = GameUiState(
                    isLoading = false,
                    board = board
                )
                startTime = System.currentTimeMillis()
            }.onFailure { e ->
                _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun loadSurfaceLevel(shapeIndex: Int, levelId: Int) {
        resetStageTrackers(master = false)
        playSource = PlaySource.Surface(shapeIndex, levelId)
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            runCatching { levelRepository.getSurfaceLevel(shapeIndex, levelId) }
                .onSuccess { board ->
                    _uiState.value = GameUiState(isLoading = false, board = board)
                    startTime = System.currentTimeMillis()
                }
                .onFailure { e ->
                    _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
                }
        }
    }

    /**
     * Modo Infinito de superficies: no usa el catálogo fijo de SurfaceShapes.all.
     * N crece cada 3 niveles (tope 12) y alterna entre las dos familias paramétricas
     * (hipPyramid / diagonalRamp), ambas garantizadas sin solapamientos para cualquier N.
     * No marca progreso persistente (igual que loadDuoCube/loadEmptyCube): es infinito,
     * no hay "nivel completado" que guardar en disco.
     */
    fun loadInfiniteSurfaceLevel(index: Int, seed: Long) {
        resetStageTrackers(master = false)
        playSource = PlaySource.Generated
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain {
                val n = (3 + index / 3).coerceAtMost(12)
                val model = if (index % 2 == 0) {
                    com.hoshiraflow.domain.model.SurfaceShapes.hipPyramid(n)
                } else {
                    com.hoshiraflow.domain.model.SurfaceShapes.diagonalRamp(n)
                }
                val numColors = (model.faces.size / 6).coerceIn(3, PuzzleColor.entries.size)
                var board: Board? = null
                for (attempt in 0 until 40) {
                    board = com.hoshiraflow.domain.usecase.GenerateSurfaceLevelUseCase()
                        .invoke(model, seed = seed + attempt, numColors = numColors)
                    if (board != null) break
                }
                board ?: error("No se pudo generar nivel infinito de superficie (n=$n)")
            }.onSuccess { board ->
                _uiState.value = GameUiState(isLoading = false, board = board)
                startTime = System.currentTimeMillis()
            }.onFailure { e ->
                _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun loadInfiniteLevel(levelId: Int, seed: Long, shape: com.hoshiraflow.domain.model.BoardShape? = null) {
        resetStageTrackers(master = false)
        // Modo generado: su índice NO es un id de campaña, no persiste progreso.
        playSource = PlaySource.Generated
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain {
                // For infinite mode, difficulty index scales with levelId
                generateProceduralLevel(seed = seed, index = levelId, shape = shape)
            }.onSuccess { board ->
                _uiState.value = GameUiState(
                    isLoading = false,
                    board = board
                )
                startTime = System.currentTimeMillis()
            }.onFailure { e ->
                _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun loadChallengeLevel(levelId: Int, seed: Long) {
        resetStageTrackers(master = false)
        // Modo generado: su índice NO es un id de campaña, no persiste progreso.
        playSource = PlaySource.Generated
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain {
                generateChallengeLevel(seed = seed, index = levelId)
            }.onSuccess { board ->
                _uiState.value = GameUiState(
                    isLoading = false,
                    board = board
                )
                startTime = System.currentTimeMillis()
            }.onFailure { e ->
                _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun loadMasterLevel(levelId: Int, seed: Long = System.currentTimeMillis(), shape: com.hoshiraflow.domain.model.BoardShape? = null) {
        resetStageTrackers(master = true)
        // Modo generado: su índice NO es un id de campaña, no persiste progreso.
        playSource = PlaySource.Generated
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain {
                generateMasterLevel(seed = seed, index = levelId, shape = shape)
            }.onSuccess { board ->
                _uiState.value = GameUiState(
                    isLoading = false,
                    board = board
                )
                startTime = System.currentTimeMillis()
            }.onFailure { e ->
                _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
            }
        }
    }


    // ==========================================
    // HERRAMIENTAS DE DIAGNOSTICO
    // ==========================================

    fun loadDuoCube(levelId: Int, n: Int = 4) {
        resetStageTrackers(master = false)
        playSource = PlaySource.Generated
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain { com.hoshiraflow.domain.usecase.GenerateCubeLevelUseCase().invoke(seed = 777L, index = levelId, n = n, blocks = 2) }
                .onSuccess { _uiState.value = GameUiState(isLoading = false, board = it); startTime = System.currentTimeMillis() }
                .onFailure { _uiState.value = GameUiState(isLoading = false, errorMessage = it.message) }
        }
    }

    fun loadEmptyCube() {
        resetStageTrackers(master = false)
        playSource = PlaySource.Generated
        timedJob?.cancel()
        timedType = null
        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            generateOffMain {
                generateEmptyCube.invoke(4) // 4x4 faces
            }.onSuccess { board ->
                _uiState.value = GameUiState(
                    isLoading = false,
                    board = board
                )
                startTime = System.currentTimeMillis()
            }.onFailure { e ->
                _uiState.value = GameUiState(isLoading = false, errorMessage = e.message)
            }
        }
    }

    /**
     * Arranca Resistencia o Sprint 60. El reloj ([TimedCountdown]) corre desde que el
     * primer tablero está listo y se congela mientras hay pausa o se genera el
     * siguiente tablero. La generación va fuera del hilo principal.
     */
    fun loadTimedMode(type: com.hoshiraflow.domain.model.TimedModeType, seed: Long) {
        resetStageTrackers(master = false)
        playSource = PlaySource.Timed
        timedJob?.cancel()
        timedType = type
        timedRandom = kotlin.random.Random(seed)
        timedGenerating = false
        userPaused = false
        streak = TimedStreak()
        levelDirty = false
        proximityTracker.resetAll()
        val run = ++timedRun

        val initialMs = when (type) {
            is com.hoshiraflow.domain.model.TimedModeType.Resistencia -> when (type.difficulty) {
                com.hoshiraflow.domain.model.TimedDifficulty.FACIL,
                com.hoshiraflow.domain.model.TimedDifficulty.MEDIO -> 5 * 60_000L
                com.hoshiraflow.domain.model.TimedDifficulty.DIFICIL -> 4 * 60_000L
                com.hoshiraflow.domain.model.TimedDifficulty.EXTREMO -> 3 * 60_000L
            }
            com.hoshiraflow.domain.model.TimedModeType.Sprint60 -> 45_000L
        }
        // Resistencia no suma tiempo, así que su "techo" es el mismo arranque fijo.
        val capMs = if (type is com.hoshiraflow.domain.model.TimedModeType.Sprint60) 60_000L else initialMs
        val countdown = TimedCountdown(initialMs, capMs).also { it.pause() }
        timedCountdown = countdown

        viewModelScope.launch {
            _uiState.value = GameUiState(isLoading = true)
            val bestScore = progressRepository.observeTimedBestScore(type.storageKey()).firstOrNull() ?: 0
            val level = nextTimedLevel(type, elapsedSeconds = 0, levelsSolved = 0)
            if (run != timedRun) return@launch // otra partida tomó el relevo
            _uiState.value = GameUiState(
                isLoading = false,
                board = level.board,
                timedRemainingMs = initialMs,
                timedScore = 0,
                timedLevelsSolved = 0,
                timedBestScore = bestScore
            )
            startTime = System.currentTimeMillis()
            syncClock()
            startTimedCountdown(run)
        }
    }

    private suspend fun nextTimedLevel(
        type: com.hoshiraflow.domain.model.TimedModeType,
        elapsedSeconds: Int,
        levelsSolved: Int
    ): com.hoshiraflow.domain.usecase.GenerateTimedLevelUseCase.TimedLevel =
        withContext(Dispatchers.Default) {
            runCatching {
                generateTimedLevel.next(type, elapsedSeconds, levelsSolved, timedRandom)
            }.getOrElse {
                // Red de seguridad: jamás dejar al jugador sin tablero a mitad de una partida.
                com.hoshiraflow.domain.usecase.GenerateTimedLevelUseCase.TimedLevel(
                    generateProceduralLevel(seed = timedRandom.nextLong(), index = 10),
                    timeBonusMs = 0L
                )
            }
        }

    /** El reloj corre solo si no hay pausa del jugador ni generación en curso. */
    private fun syncClock() {
        val cd = timedCountdown ?: return
        if (userPaused || timedGenerating) cd.pause() else cd.resume()
    }

    private fun startTimedCountdown(run: Int) {
        timedJob?.cancel()
        timedJob = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive && run == timedRun) {
                delay(100L)
                val now = SystemClock.elapsedRealtime()
                val dt = now - last
                last = now
                val cd = timedCountdown ?: break
                val expired = cd.tick(dt)
                _uiState.update { it.copy(timedRemainingMs = cd.remainingMs) }
                if (expired) {
                    finishTimedMode()
                    break
                }
            }
        }
    }

    private fun finishTimedMode() {
        val type = timedType ?: return
        if (_uiState.value.timedFinished) return
        timedJob?.cancel()
        val finalScore = _uiState.value.timedScore
        _uiState.update { it.copy(timedFinished = true, timedRemainingMs = 0, activeColor = null, isPaused = false) }
        viewModelScope.launch {
            progressRepository.saveTimedBestScoreIfHigher(type.storageKey(), finalScore)
        }
    }

    /** Llamado desde checkProgress en vez del flujo normal cuando estamos en modo cronometrado. */
    private fun advanceTimedMode() {
        clearHint()
        val type = timedType ?: return
        val state = _uiState.value
        val colors = state.board?.nodes?.map { it.color }?.distinct()?.size ?: 0
        // Los puntos usan el multiplicador vigente (si hubo error en este nivel, la racha ya se rompió).
        val newScore = state.timedScore + streak.points(colors * 10)
        streak = streak.onLevelSolved(clean = !levelDirty)
        levelDirty = false
        proximityTracker.resetAll()
        val newLevelsSolved = state.timedLevelsSolved + 1
        val run = timedRun
        val elapsedSeconds = timedCountdown?.elapsedSeconds ?: 0

        timedGenerating = true
        syncClock()
        _uiState.update {
            it.copy(
                timedScore = newScore,
                timedLevelsSolved = newLevelsSolved,
                timedGenerating = true,
                activeColor = null,
                timedStreak = streak.streak,
                timedMultiplier = streak.multiplier
            )
        }

        viewModelScope.launch {
            val level = nextTimedLevel(type, elapsedSeconds, newLevelsSolved)
            if (run != timedRun || _uiState.value.timedFinished) return@launch
            if (type is com.hoshiraflow.domain.model.TimedModeType.Sprint60) {
                timedCountdown?.addBonus(level.timeBonusMs)
            }
            timedGenerating = false
            _uiState.update {
                it.copy(
                    board = level.board,
                    connectedColors = emptySet(),
                    activeColor = null,
                    isLevelComplete = false,
                    timedGenerating = false,
                    timedRemainingMs = timedCountdown?.remainingMs ?: it.timedRemainingMs
                )
            }
            startTime = System.currentTimeMillis()
            syncClock()
        }
    }

    /** Pausa/reanuda: congela el reloj cronometrado y el cronómetro de "Tiempo:" del nivel. */
    fun setPaused(paused: Boolean) {
        val s = _uiState.value
        if (s.isPaused == paused) return
        if (paused && (s.board == null || s.isLoading || s.isLevelComplete || s.timedFinished)) return
        userPaused = paused
        val now = System.currentTimeMillis()
        if (paused) pausedAtMs = now else startTime += now - pausedAtMs
        _uiState.update { it.copy(isPaused = paused, activeColor = if (paused) null else it.activeColor) }
        syncClock()
    }

    /**
     * La pantalla salió de la composición. El ViewModel vive en el ViewModelStore de la
     * Activity (no se limpia solo al salir), así que sin esto el reloj seguía corriendo
     * en segundo plano y podía guardar un récord de una partida abandonada.
     */
    fun onScreenDisposed() {
        timedRun++
        timedJob?.cancel()
        timedJob = null
        timedType = null
        timedCountdown = null
        timedGenerating = false
    }

    fun onNodeTouched(color: PuzzleColor, cell: Cell) {
        if (inputBlocked()) return
        if (color in _uiState.value.hintLockedColors) return
        val board = _uiState.value.board ?: return
        if (_uiState.value.isLevelComplete) return

        val path = board.paths[color] ?: emptyList()
        val node = board.nodes.firstOrNull { it.cell == cell && it.color == color }
        val isConnected = color in _uiState.value.connectedColors
        // Un color ya conectado solo se rehace tocando uno de sus dos nodos.
        if (isConnected && node == null) return

        val newBoard = when {
            // Rehacer: reinicia el color a solo ese nodo; checkProgress lo quita de conectados.
            isConnected -> {
                registerRewrite()
                board.withPath(color, listOf(cell))
            }
            // Resume: Si tocamos la punta del camino, no cambiamos nada, solo activamos el color
            path.isNotEmpty() && path.last() == cell -> {
                board
            }
            // Reinicio: Si tocamos el nodo inicial y ya había camino, reiniciamos a solo ese nodo
            node != null && path.firstOrNull() == cell -> {
                if (path.size > 1) registerRewrite()
                board.withPath(color, listOf(cell))
            }
            // Trim/Resume: Si tocamos una casilla que ya está en el camino, recortamos hasta ahí
            path.contains(cell) -> {
                val index = path.indexOf(cell)
                board.withPath(color, path.subList(0, index + 1))
            }
            // Inicio: Si tocamos un nodo y no hay camino, empezamos
            node != null -> {
                board.withPath(color, listOf(cell))
            }
            else -> board
        }

        if (newBoard != board) clearHint()
        _uiState.value = _uiState.value.copy(
            board = newBoard,
            activeColor = color
        )
        
        // Nivel de proximidad de partida: no dispara feedback, solo evita un "salto" al reanudar.
        proximityTracker.sync(color, PairProximityRule.evaluate(newBoard, color).level)

        if (newBoard !== board) {
            checkProgress(newBoard, color, cell)
        }
    }

    fun onDragBatch(cells: List<Cell>) {
        if (inputBlocked()) return
        var board = _uiState.value.board ?: return
        val originalBoard = board
        val color = _uiState.value.activeColor ?: return
        if (color in _uiState.value.hintLockedColors) return
        if (_uiState.value.isLevelComplete) return
        if (color in _uiState.value.connectedColors) return

        for (cell in cells) {
            when (val result = validateMove(board, color, cell)) {
                is ValidateMoveUseCase.Result.Extend -> board = board.withPath(color, result.newPath)
                is ValidateMoveUseCase.Result.Retreat -> board = board.withPath(color, result.newPath)
                ValidateMoveUseCase.Result.Invalid -> {
                    emitInvalidMove()
                    break
                }
            }
            // checkProgress puede disparar advanceTimedMode(): el tablero ya es otro, no pisarlo.
            if (checkProgress(board, color, cell)) return
            // Color recién conectado: se descartan las celdas restantes del lote.
            if (color in _uiState.value.connectedColors) break
        }

        if (board != originalBoard) clearHint()
        _uiState.update { it.copy(board = board) }
        emitProximity(board, color)
    }

    fun onDragEnd() {
        _uiState.value = _uiState.value.copy(activeColor = null)
    }

    fun clearColorPath(color: PuzzleColor) {
        if (inputBlocked()) return
        if (color in _uiState.value.hintLockedColors) return
        val board = _uiState.value.board ?: return

        if ((board.paths[color]?.size ?: 0) > 1) registerRewrite()
        proximityTracker.reset(color)

        val newBoard = board.clearPath(color)
        if (newBoard != board) clearHint()
        _uiState.update {
            it.copy(board = newBoard, activeColor = if (it.activeColor == color) null else it.activeColor)
        }
        checkProgress(newBoard, color, null)
    }

    fun restartLevel() {
        if (timedGenerating) return
        val board = _uiState.value.board ?: return
        clearHint()
        val clearedBoard = board.copy(paths = emptyMap())
        perfectTracker.onRestart()
        breakStreak()
        proximityTracker.resetAll()
        userPaused = false
        _uiState.update {
            it.copy(
                board = clearedBoard,
                connectedColors = emptySet(),
                hintLockedColors = emptySet(),
                activeColor = null,
                isLevelComplete = false,
                isPerfectBoard = false,
                isPaused = false,
                elapsedMs = null
            )
        }
        syncClock()
        startTime = System.currentTimeMillis()
    }

    /** @return true si se acaba de cambiar a un tablero nuevo de modo cronometrado. */
    private fun checkProgress(board: Board, color: PuzzleColor, atCell: Cell?): Boolean {
        val isConnected = checkComplete.isColorConnected(board, color)
        val wasConnected = color in _uiState.value.connectedColors

        val newConnectedColors = if (isConnected) {
            _uiState.value.connectedColors + color
        } else {
            _uiState.value.connectedColors - color
        }

        if (isConnected && !wasConnected && atCell != null) {
            viewModelScope.launch {
                _events.tryEmit(GameEvent.NodeSnapped(color, atCell))
                _events.tryEmit(GameEvent.ColorCompleted(color, atCell))
            }
        }

        val isLevelComplete = checkComplete.isLevelComplete(board)

        if (isLevelComplete && timedType != null) {
            // Modo cronometrado: sin overlay de "¡Completado!" ni ripple (se comen
            // segundos) — pasa directo al siguiente tablero. El burst de partículas
            // por color (ColorCompleted) ya se emitió arriba, así que sigue habiendo
            // feedback visual en cada línea.
            advanceTimedMode()
            return true
        }

        if (isLevelComplete && !_uiState.value.isLevelComplete) {
            val elapsed = System.currentTimeMillis() - startTime
            val perfect = isMasterMode && perfectTracker.isPerfect
            _uiState.value = _uiState.value.copy(
                connectedColors = newConnectedColors,
                isLevelComplete = true,
                elapsedMs = elapsed,
                isPerfectBoard = perfect
            )
            // Se captura ya: si el jugador cambia de nivel antes de que termine el guardado,
            // no debe persistirse la fuente nueva.
            val source = playSource
            viewModelScope.launch {
                _events.tryEmit(GameEvent.LevelCompleted)
                if (perfect) _events.tryEmit(GameEvent.PerfectBoard)
                recordLevelCompletion(source)
            }
        } else {
            _uiState.value = _uiState.value.copy(connectedColors = newConnectedColors)
        }
        return false
    }

    override fun onCleared() {
        super.onCleared()
        timedJob?.cancel()
    }
}




