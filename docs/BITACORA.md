# Bitácora — Hoshira Flow

## Fase 2 · Jugabilidad, fluidez y estabilidad (rama `fix/fase-2-jugabilidad`, base `origin/main` a5fec5c)

Fuera de alcance por decisión del equipo: anuncios (AdFrequencyController, IDs AdMob, UMP/GDPR), firma de release, AGP/Compose. No se tocan los commits de Fase 1 (9a0bd66, 1f649b0, c4fa956); este parche no modifica ninguno de sus archivos.

### Switch (GameViewModel)
- **Bug:** al pisar un interruptor, `onDragBatch` cambiaba `activeColor` al color del switch y se re-llamaba a sí mismo. El path sigue guardado bajo el color dueño, así que `validateMove(board, colorNuevo, …)` veía un path vacío → todo `Invalid` (trazo congelado + vibración de rechazo), y `drawPaths` dejaba de pintar la cola del dedo (`color != activeColor`).
- **Fix:** `MutateColor` se trata como `Extend`; el color del interruptor es solo visual (ya lo deriva `drawPaths` recorriendo las celdas). Deshacer (`Retreat`/recorte al tocar), borrar (`clearColorPath`, que ahora también limpia `activeColor`) y reiniciar (`restartLevel`, que ahora limpia `activeColor` y la pausa) quedan consistentes.
- Test: `SwitchPathContractTest`.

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
- Nuevas: `TimedCountdownTest` (6), `SwitchPathContractTest` (3). Ejecutar: `./gradlew :domain:test`.
- Sin compilar en este entorno (sin Android SDK/Kotlin): revisar con `./gradlew :app:assembleDebug` antes de fusionar.

## Fase 3 · Pulido de jugabilidad (rama `fix/fase-3-pulido`, sobre Fase 2)

Base de validación: `integracion-fase-2` (Fase 1 + Fase 2) compiló y pasó `:domain:test` en local. Este lote sigue sin tocar anuncios ni firma, y NO toca las curvas `quadraticTo/cubicTo` (lote visual posterior).

### Decisiones de diseño aplicadas
1. **Rehacer un color conectado tocando su nodo** (`GameViewModel.onNodeTouched`, `clearColorPath`, `GameScreen`): tocar cualquiera de sus dos nodos reinicia el color a ese nodo y lo quita de `connectedColors`; doble toque lo borra. Tocar una celda intermedia de un color conectado sigue sin hacer nada.
2. **Vertical en partida** (`GameScreen`): `requestedOrientation = PORTRAIT` mientras `GameScreen` está en composición, se restaura al salir. Para que cambiar de orientación no recree la Activity (y devuelva al menú, porque `screen` no se guarda), el manifest declara `configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"`. Efecto lateral bueno: girar en los menús ya no pierde la pantalla.
3. **Blur de 18 dp eliminado** (`GameScreen`): el halo de neón ahora son 4 trazos concéntricos translúcidos; ya no hay `RenderEffect` de pantalla completa recalculándose en cada movimiento de dedo (API 31+).
5. **Confirmación al salir en TimedMode** (`GameScreen`): botón atrás y las salidas del menú de pausa (Niveles / Menú principal) muestran un diálogo; el reloj se pausa mientras está abierto y "Seguir jugando" reanuda (si el jugador ya estaba en pausa, se queda en pausa). Con la partida terminada no se pregunta.

### Warnings
- `GameScreen`: 6 `.toFloat()` redundantes (portales/switch en `drawGrid`) y 2 `!!` innecesarios sobre `Offset` (`dragPosition`, `clampedEnd`).
- `LevelCompleteOverlay`: `Icons.AutoMirrored.Filled.ArrowForward`.

### Pendiente
- Curvas `quadraticTo/cubicTo` (lote visual).
- Otros `Icons.Filled.ArrowBack` deprecados en las pantallas de selección (no listados en el build; mismo arreglo).
- `BackHandler` de `MainActivity` en TimedMode queda como respaldo (partida terminada); su comentario está desactualizado.
