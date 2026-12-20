# Bitácora — Hoshira Flow

## Fase 2 · Jugabilidad, fluidez y estabilidad (rama `fix/fase-2-jugabilidad`, base `origin/main` a5fec5c)

Fuera de alcance por decisión del equipo: anuncios (AdFrequencyController, IDs AdMob, UMP/GDPR), firma de release, AGP/Compose. No se tocan los commits de Fase 1 (9a0bd66, 1f649b0, c4fa956); este parche no modifica ninguno de sus archivos.

### Switch (GameViewModel) — RETIRADO
- El modo Switch (y Portal) se eliminó por completo; ver «Retiro de Switch y Portal» al final. El fix de `activeColor` descrito aquí en su momento ya no aplica.

### Timed (Resistencia / Sprint 60)
- **Bonus de Sprint perdido:** el bucle del reloj sobrescribía `timedRemainingMs` con su copia local y borraba el bonus de `advanceTimedMode`. Ahora el reloj es `TimedCountdown` (dominio, puro): descuenta tiempo real (delta de `elapsedRealtime`), el bonus respeta el techo y `elapsed` no retrocede (la dificultad de Sprint se calculaba como `cap - remaining`, que con bonus bajaba).
- **Pausa real:** antes el menú de pausa no detenía el reloj y los toques atravesaban el scrim. Ahora `setPaused` vive en el ViewModel (congela reloj y "Tiempo:" del nivel), los overlays consumen toques (`blockTouches`) y hay pausa automática en `ON_PAUSE`.
- **Generación fuera del hilo principal** (cubo/superficie/maestro/etc.) con el reloj congelado mientras se genera y entrada bloqueada; fallback procedural si un generador falla.
- **Hit-test obsoleto:** `pointerInput(boardKey)` no se reiniciaba al cambiar de tablero en timed (misma clave), así que `offsetToCell` usaba la topología/tamaño del primer tablero (procedural → cubo → superficie). Ahora la clave incluye la identidad de `board.nodes`; el gesto se suelta con `try/finally`.
- **Reloj fantasma:** el ViewModel vive en la Activity; al salir de la pantalla el reloj seguía y podía guardar un récord de una partida abandonada. `onScreenDisposed()` lo cancela (no guarda).
- `loadSurfaceLevel` no cancelaba el reloj/`timedType`.
- Tras `timedFinished` ya no se acepta entrada.

### Surface / Cube / GameScreen (Juicy UX)
- Ripple descentrado en CUBE/SURFACE (usaba `board.width * cellWidth`) → ahora centro del área dibujada.
- Partículas del cubo nacían en el origen 0,0 (no recibían `cubeOrigin`).
- Ripple leído en composición (recomposición a 60 Hz) → lambda leída en la fase de dibujo.
- Overlay de "Nivel completado" aparece 650 ms después para que se vea la onda.
- Capa central brillante del neón (núcleo claro sobre el color base).
- `drawSurface`: `nodes.any{}` por cara y frame → set precalculado.
- `InvalidMove`: throttle de 150 ms (antes vibraba por cada evento de drag sobre una celda inválida); `SharedFlow` con buffer + `tryEmit`.
- Háptica: `onLevelComplete` no hacía nada en API 24-25.
- Pantalla de error con botón "Volver" (p. ej. "Siguiente" tras el último nivel de campaña dejaba al jugador atascado).

### Pendiente / decisiones para el equipo (no cambiado)
1. Un color **conectado queda bloqueado** (`onNodeTouched`/`clearColorPath`/GameScreen lo rechazan): si la ruta elegida impide llenar el tablero, solo sirve reiniciar. ¿Permitir rehacer tocando su nodo?
2. `Screen` en `MainActivity` usa `remember` (no `rememberSaveable`) y no hay `configChanges`: rotar vuelve al menú. Sugerido fijar `screenOrientation="portrait"` o guardar el estado.
3. Glow: `Canvas.blur(18.dp)` sobre todo el tablero se re-ejecuta en cada movimiento de dedo (API 31+). Candidato a optimizar (cachear capa / `graphicsLayer`).
4. Trazo con `lineTo`: la guía pide `quadraticTo/cubicTo` para esquinas suaves.
5. BackHandler en `TimedMode` no confirma salida pese al comentario.

### Pruebas
- Nuevas: `TimedCountdownTest` (6) (`SwitchPathContractTest` se eliminó con el modo). Ejecutar: `./gradlew :domain:test`.
- Sin compilar en este entorno (sin Android SDK/Kotlin): revisar con `./gradlew :app:assembleDebug` antes de fusionar.

## Fase 3 · Pulido de jugabilidad (rama `fix/fase-3-pulido`, sobre Fase 2)

Base de validación: `integracion-fase-2` (Fase 1 + Fase 2) compiló y pasó `:domain:test` en local. Este lote sigue sin tocar anuncios ni firma, y NO toca las curvas `quadraticTo/cubicTo` (lote visual posterior).

### Decisiones de diseño aplicadas
1. **Rehacer un color conectado tocando su nodo** (`GameViewModel.onNodeTouched`, `clearColorPath`, `GameScreen`): tocar cualquiera de sus dos nodos reinicia el color a ese nodo y lo quita de `connectedColors`; doble toque lo borra. Tocar una celda intermedia de un color conectado sigue sin hacer nada.
2. **Vertical en partida** (`GameScreen`): `requestedOrientation = PORTRAIT` mientras `GameScreen` está en composición, se restaura al salir. Para que cambiar de orientación no recree la Activity (y devuelva al menú, porque `screen` no se guarda), el manifest declara `configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"`. Efecto lateral bueno: girar en los menús ya no pierde la pantalla.
3. **Blur de 18 dp eliminado** (`GameScreen`): el halo de neón ahora son 4 trazos concéntricos translúcidos; ya no hay `RenderEffect` de pantalla completa recalculándose en cada movimiento de dedo (API 31+).
5. **Confirmación al salir en TimedMode** (`GameScreen`): botón atrás y las salidas del menú de pausa (Niveles / Menú principal) muestran un diálogo; el reloj se pausa mientras está abierto y "Seguir jugando" reanuda (si el jugador ya estaba en pausa, se queda en pausa). Con la partida terminada no se pregunta.

### Warnings
- `GameScreen`: 6 `.toFloat()` redundantes (en `drawGrid`) y 2 `!!` innecesarios sobre `Offset` (`dragPosition`, `clampedEnd`).
- `LevelCompleteOverlay`: `Icons.AutoMirrored.Filled.ArrowForward`.

### Pendiente
- Curvas `quadraticTo/cubicTo` (lote visual).
- Otros `Icons.Filled.ArrowBack` deprecados en las pantallas de selección (no listados en el build; mismo arreglo).
- `BackHandler` de `MainActivity` en TimedMode queda como respaldo (partida terminada); su comentario está desactualizado.

## Retiro de los modos Switch y Portal (rama `tmp/remove-switch-portal`, sobre `2e25213`)

Decisión de producto: se eliminan por completo los modos **Switch** (interruptores de color) y **Portal** (teletransporte). Se conservan campaña, Timed, Challenge, Maestro, cubo y superficie.

- **Dominio:** borrados `GenerateSwitchLevelUseCase`, `GeneratePortalLevelUseCase` y `SwitchPathContractTest`. `CellType` ya no tiene `Portal` ni `Switch`; `ValidateMoveUseCase` pierde la rama de portales/interruptores y el resultado `MutateColor`.
- **Maestro:** deja de colocar portales e interruptores; ahora es un tablero Hamiltoniano más grande (6x6/7x7 o forma elegida) con más colores. Su menú y su flujo no cambian.
- **App:** `Screen.Portal`/`Screen.Switch`, `loadPortalLevel`/`loadSwitchLevel`, parámetros `portalSeed/portalShape/switchSeed/switchShape` de `GameScreen` (y su `key`/`LaunchedEffect`), el bloqueo de portal en el gesto, el dibujo de portales/interruptores y las tarjetas del menú principal. `SettingsScreen` (`material3.Switch`) no se toca.
- **Tests:** `GenerateSpecialModesPairIdTest` queda solo con Challenge; `ValidateMoveUseCaseTest` pierde el caso del color mutado por Switch.
- **Compatibilidad:** no hay claves de progreso propias de Switch/Portal, así que no hace falta migrar DataStore. Nota: `loadPortalLevel`/`loadSwitchLevel` asignaban `currentLevelId = levelId`, por lo que completar esos niveles marcaba como completado el nivel de campaña con el mismo número; al retirar los modos desaparece ese efecto, pero el progreso de campaña ya contaminado no se revierte.
- Sin compilar en este entorno: verificar con `./gradlew :domain:test :app:assembleDebug`.

## Etapa 5 · Racha Timed, proximidad a la pareja y tablero perfecto (rama `etapa5`, base `etapa4-renderers` 886a537)

No toca anuncios, firma, AGP/Compose, `SettingsScreen` ni los renderers de Etapa 4 (`BoardGeometry`, `GridRenderer`, `CubeRenderer`, `PathRenderer`, `NodeRenderer`, `EffectsRenderer`): la proximidad reutiliza `nodeScales` (que `NodeRenderer` ya lee) y el tablero perfecto reutiliza `rippleProgress`.

### Reglas (puras, en `:domain`, con tests)
- `TimedStreak`: multiplicador `1 + niveles_limpios/2`, tope 3x (1,1,2,2,3...). Sin límite de tiempo entre niveles. Reiniciar, borrar o rehacer un color rompe la racha y "ensucia" el nivel (un nivel sucio no cuenta para la nueva racha). Las jugadas inválidas NO la rompen. Los puntos de cada nivel usan el multiplicador vigente al resolverlo.
- `PairProximityRule` + `PairProximityTracker`: distancia en pasos (BFS acotado, por topología: plano, cubo con aristas, superficie; respeta Void/Blocked). 1 paso = ADJACENT, 2 = NEAR. Solo dispara al SUBIR de nivel; retroceder y volver a acercarse dispara otra vez.
- `PerfectBoardTracker`: error = jugada inválida (con el throttle de 150 ms), rehacer/borrar un trazo en curso, o reiniciar. Retroceder sobre el propio trazo no cuenta. No conoce tipos de celda, así que funciona sin Portales/Interruptores.

### App
- `GameViewModel`: contabiliza lo anterior; eventos nuevos `GameEvent.PairNear` y `GameEvent.PerfectBoard`; `GameUiState` suma `timedStreak`, `timedMultiplier`, `isPerfectBoard`.
- `GameScreen`: chip "🔥 ×N" en la barra de Timed (solo si N>1); pulso del nodo pareja (1.12x NEAR / 1.22x ADJACENT) con micro-háptico; en Maestro, segunda onda de ripple y overlay tras 1.15 s.
- `HapticController`: `onPairNear` (4 ms/30), `onPairAdjacent` (8 ms/75), `onPerfectBoard`.
- `LevelCompleteOverlay`: insignia "¡Tablero perfecto!".

### Supuestos a confirmar (las reglas no estaban especificadas)
1. Racha: +1x cada 2 niveles limpios. Si quieres otra curva, es solo `TimedStreak.STEP` / `MAX_MULTIPLIER`.
2. "Limpio" = sin reiniciar/borrar/rehacer. Jugada inválida no rompe.
3. Perfecto = 0 jugadas inválidas + 0 rehacer + 0 reinicios. En tableros grandes de Maestro rozar otro color cuenta como error: si resulta demasiado estricto, se puede tolerar N inválidas en `PerfectBoardTracker`.
4. El tablero perfecto no se persiste (no hay récord ni estrella nueva).

### Pruebas
- Nuevas: `TimedStreakTest`, `PerfectBoardTrackerTest`, `PairProximityRuleTest`. `./gradlew :domain:test :app:assembleDebug`.
- Sin compilar en este entorno.
