package de.example.sudoku

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.example.sudoku.data.GameRepository
import de.example.sudoku.data.SavedGame
import de.example.sudoku.logic.Grid
import de.example.sudoku.logic.hint.HintEngine
import de.example.sudoku.logic.hint.HintResult
import de.example.sudoku.logic.hint.SudokuHint
import de.example.sudoku.logic.hint.Technique
import de.example.sudoku.logic.RuleChecker
import de.example.sudoku.logic.SudokuGenerator
import de.example.sudoku.model.ActiveHint
import de.example.sudoku.model.AppTheme
import de.example.sudoku.model.BoardSnapshot
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMessage
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.KillerCage
import de.example.sudoku.model.Settings
import de.example.sudoku.model.StatEntry
import de.example.sudoku.model.Stats
import de.example.sudoku.model.statKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

class SudokuViewModel(private val repository: GameRepository) : ViewModel() {

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    /** Eigener Flow: die Sekunden-Ticks sollen nicht das ganze Brett neu zeichnen. */
    private val _elapsed = MutableStateFlow(0)
    val elapsed: StateFlow<Int> = _elapsed.asStateFlow()

    private val _stats = MutableStateFlow(Stats())
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    /** Zuletzt aktives Spiel ("SUDOKU" oder "MURDOKU") – null, bis der Persistenz-Stand geladen ist. */
    private val _lastKind = MutableStateFlow<String?>(null)
    val lastKind: StateFlow<String?> = _lastKind.asStateFlow()

    private val undoStack = ArrayDeque<BoardSnapshot>()
    private var loaded = false
    private var generationJob: Job? = null

    /**
     * Conflated: es zählt nur der jeweils neueste Stand, und die Reihenfolge bleibt garantiert.
     * Jeder Stand trägt eine monotone Sequenznummer; veraltete Writes werden verworfen,
     * damit ein asynchroner Write nie einen neueren, blockierend geschriebenen Stand überschreibt.
     */
    private val saveRequests = Channel<Pair<Long, SavedGame>>(Channel.CONFLATED)
    private val saveSeq = AtomicLong(0)
    private val lastWritten = AtomicLong(0)
    private val saveMutex = Mutex()

    /** Eigener Scope: blockierende Saves in onStop() dürfen den Writer nicht blockieren. */
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        saveScope.launch {
            for ((seq, game) in saveRequests) {
                saveMutex.withLock {
                    if (seq > lastWritten.get()) {
                        runCatching { repository.saveGame(game) }
                        lastWritten.updateAndGet { cur -> maxOf(cur, seq) }
                    }
                }
            }
        }
        viewModelScope.launch {
            val persisted = repository.load()
            _stats.value = persisted.stats
            _settings.value = persisted.settings
            _lastKind.value = persisted.lastKind
            loaded = true

            val savedGame = persisted.game
            val restored = savedGame?.let { runCatching { it.toState() }.getOrNull() }
            if (restored != null) {
                _elapsed.value = savedGame.elapsed
                _state.value = restored
            } else {
                // Kein oder beschädigter Spielstand: neues Spiel statt leerem "gelösten" Brett.
                startNewGame(GameMode.NORMAL, Difficulty.EASY)
            }
        }
    }

    // ---------------------------------------------------------------- Spielablauf

    fun newGame(mode: GameMode, difficulty: Difficulty) = startNewGame(mode, difficulty)

    private fun startNewGame(mode: GameMode, difficulty: Difficulty) {
        generationJob?.cancel()
        val previous = _state.value
        // Ein angefangenes, aber abgebrochenes Spiel beendet die Serie.
        if (!previous.isLoading && !previous.finished && previous.values != previous.puzzle) {
            updateStats(statKey(previous.mode, previous.difficulty)) { it.copy(streak = 0) }
        }
        _state.update { it.copy(isLoading = true, activeHint = null, message = GameMessage.Generating) }

        generationJob = viewModelScope.launch {
            val generated = withContext(Dispatchers.Default) { SudokuGenerator.generate(mode, difficulty) }
            undoStack.clear()
            _elapsed.value = 0
            updateStats(statKey(mode, difficulty)) { it.copy(played = it.played + 1) }
            _state.value = GameState(
                mode = mode,
                difficulty = difficulty,
                cages = generated.cages,
                puzzle = generated.puzzle,
                solution = generated.solution,
                values = generated.puzzle,
                selected = generated.puzzle.indexOfFirst { it == 0 }.coerceAtLeast(0),
                isLoading = false,
                activeHint = null,
                message = if (mode == GameMode.KILLER) GameMessage.NewKiller else GameMessage.NewGame(difficulty)
            )
            save()
        }
    }

    /** Wird von der UI jede Sekunde aufgerufen, solange die App sichtbar und das Spiel aktiv ist. */
    fun tick() {
        val s = _state.value
        if (!loaded || s.isLoading || s.finished) return
        val t = _elapsed.value + 1
        _elapsed.value = t
    }

    fun selectCell(index: Int) {
        val s = _state.value
        val clamped = index.coerceIn(0, 80)
        // Der aktive Hinweis bleibt nur stehen, wenn der Spieler dieselbe
        // Muster-Zelle wählt – bei anderer Auswahl wird er verworfen.
        val clearHint = s.activeHint != null &&
            s.activeHint.presentation.hint.patternCells.firstOrNull()?.index != clamped
        _state.update {
            it.copy(
                selected = clamped,
                activeHint = if (clearHint) null else it.activeHint
            )
        }
    }

    fun setShowErrors(enabled: Boolean) {
        val updated = _settings.value.copy(showErrors = enabled)
        _settings.value = updated
        viewModelScope.launch { runCatching { repository.saveSettings(updated) } }
    }

    fun setTheme(theme: AppTheme) {
        val updated = _settings.value.copy(theme = theme)
        _settings.value = updated
        viewModelScope.launch { runCatching { repository.saveSettings(updated) } }
    }

    fun setLastKind(kind: String) {
        _lastKind.value = kind
        viewModelScope.launch { runCatching { repository.saveLastKind(kind) } }
    }

    /**
     * Auto Candidate Mode: Einschalten füllt sofort alle Kandidaten in die separate
     * Auto-Notizebene ein (manuelle Notizen bleiben unberührt). Danach hält
     * enterNumber()/hint()/undo() die Auto-Kandidaten automatisch aktuell.
     */
    fun setAutoCandidates(enabled: Boolean) {
        val updated = _settings.value.copy(autoCandidates = enabled)
        _settings.value = updated
        viewModelScope.launch { runCatching { repository.saveSettings(updated) } }

        val s = _state.value
        if (!enabled || s.isLoading || s.finished) return
        pushUndo(s)
        _state.value = withAutoNotes(
            s.copy(
                undoDepth = undoStack.size,
                activeHint = null,
                message = GameMessage.AutoNotesFilled
            )
        )
        save()
    }

    /**
     * Aktualisiert die Auto-Kandidaten. Felder, die der Nutzer manuell bearbeitet hat
     * (autoManualCells), behalten ihre Notizen; mit gesetzter Zahl werden sie geleert.
     */
    private fun withAutoNotes(s: GameState): GameState {
        if (!_settings.value.autoCandidates) return s
        val candidates = RuleChecker.candidates(s.values, s.cages)
        val autoNotes = List(81) { i ->
            when {
                s.values[i] != 0 -> emptySet()
                i in s.autoManualCells -> s.autoNotes[i]
                else -> {
                    val mask = candidates[i] and s.eliminations[i].inv()
                    (1..9).filterTo(HashSet()) { d -> (mask and (1 shl (d - 1))) != 0 }
                }
            }
        }
        return s.copy(autoNotes = autoNotes)
    }

    // ---------------------------------------------------------------- Eingaben

    fun enterNumber(number: Int) {
        val s = _state.value
        val i = s.selected
        if (!s.canEdit(i) || s.values[i] == number) return

        pushUndo(s)
        // Beim Loeschen einer Ziffer (number == 0) koennen fruehere Ausschluesse
        // ihre logische Grundlage verlieren: konservativ verwerfen. Setzen einer
        // Ziffer ist dagegen monoton sicher (Kandidaten koennen nur schrumpfen).
        val base = if (number == 0) s.copy(eliminations = List(81) { 0 }) else s
        val placed = withAutoNotes(withValue(base, i, number))

        val conflict = number != 0 && i in placed.conflicts
        val wrongVsSolution = number != 0 && _settings.value.showErrors && number != s.solution[i]
        val finishedNow = placed.finished

        val next = placed.copy(
            activeHint = null,
            mistakes = s.mistakes + if (conflict || wrongVsSolution) 1 else 0,
            message = when {
                finishedNow -> GameMessage.Solved
                conflict -> GameMessage.Conflict
                wrongVsSolution -> GameMessage.WrongNumber
                number == 0 -> GameMessage.Select
                else -> GameMessage.Good
            }
        )
        _state.value = next
        if (finishedNow) onSolved(next)
        save()
    }

    fun clearCell() = enterNumber(0)

    fun toggleNote(number: Int) {
        val s = _state.value
        val i = s.selected
        if (!s.canEdit(i) || s.values[i] != 0) return
        pushUndo(s)

        if (_settings.value.autoCandidates) {
            // Im Auto-Modus werden die Auto-Kandidaten direkt bearbeitet; das Feld
            // wird markiert, damit das Auto-Update die Anpassung nicht überschreibt.
            val current = s.autoNotes[i]
            val updated = if (number in current) current - number else current + number
            _state.value = withAutoNotes(
                s.copy(
                    autoNotes = s.autoNotes.toMutableList().also { it[i] = updated },
                    autoManualCells = s.autoManualCells + i,
                    undoDepth = undoStack.size,
                    activeHint = null,
                    message = if (number in updated) GameMessage.NoteAdded else GameMessage.NoteRemoved
                )
            )
        } else {
            val current = s.notes[i]
            val updated = if (number in current) current - number else current + number
            _state.value = s.copy(
                notes = s.notes.toMutableList().also { it[i] = updated },
                undoDepth = undoStack.size,
                activeHint = null,
                message = if (number in updated) GameMessage.NoteAdded else GameMessage.NoteRemoved
            )
        }
        save()
    }

    fun clearNotes() {
        val s = _state.value
        val i = s.selected
        if (!s.canEdit(i) || s.values[i] != 0) return

        if (_settings.value.autoCandidates) {
            if (s.autoNotes[i].isEmpty()) return
            pushUndo(s)
            _state.value = withAutoNotes(
                s.copy(
                    autoNotes = s.autoNotes.toMutableList().also { it[i] = emptySet() },
                    autoManualCells = s.autoManualCells + i,
                    undoDepth = undoStack.size,
                    activeHint = null,
                    message = GameMessage.NotesCleared
                )
            )
        } else {
            if (s.notes[i].isEmpty()) return
            pushUndo(s)
            _state.value = s.copy(
                notes = s.notes.toMutableList().also { it[i] = emptySet() },
                undoDepth = undoStack.size,
                activeHint = null,
                message = GameMessage.NotesCleared
            )
        }
        save()
    }

    fun undo() {
        val s = _state.value
        if (s.isLoading || s.finished) return
        val snapshot = undoStack.removeLastOrNull()
        if (snapshot == null) {
            _state.value = s.copy(message = GameMessage.NothingToUndo)
            return
        }
        // Nur das Brett wird zurückgesetzt; Zeit, Fehler, Hinweise und Statistik bleiben unangetastet.
        _state.value = withAutoNotes(
            s.copy(
                values = snapshot.values,
                notes = snapshot.notes,
                autoNotes = snapshot.autoNotes,
                autoManualCells = snapshot.autoManualCells,
                eliminations = snapshot.eliminations,
                selected = snapshot.selected,
                undoDepth = undoStack.size,
                activeHint = null,
                message = GameMessage.UndoDone
            )
        )
        save()
    }

    /**
     * Vierstufiger didaktischer Hinweis-Flow:
     * Stufe 1 Orientierung -> 2 Strategie -> 3 logischer Schluss -> 4 Lösung.
     * Nach Stufe 4 wird der Schritt angewendet. Alle Stufen beziehen sich auf
     * exakt denselben logischen Schritt aus der Hint Engine; die Engine greift
     * dabei nie auf die gespeicherte Gesamtlösung zurück.
     */
    fun hint() {
        val s = _state.value
        if (s.isLoading) return
        if (s.finished) {
            _state.value = s.copy(message = GameMessage.AlreadySolved)
            return
        }

        val active = s.activeHint
        if (active == null) {
            // Hinweise basieren auf den sichtbaren Notizen: im Auto-Modus die
            // Auto-Notizebene, sonst die manuellen Notizen.
            val visibleNotes = if (_settings.value.autoCandidates) s.autoNotes else s.notes
            when (val result = HintEngine.nextStep(s.values, s.cages, s.eliminations, visibleNotes)) {
                is HintResult.Solved ->
                    _state.value = s.copy(message = GameMessage.AlreadySolved)
                is HintResult.Contradictory ->
                    _state.value = s.copy(message = GameMessage.HintContradictory)
                HintResult.NoStepFound ->
                    _state.value = s.copy(message = GameMessage.HintNoStepFound)
                HintResult.NoNotes ->
                    _state.value = s.copy(message = GameMessage.HintNoNotes)
                is HintResult.Mistake -> {
                    val presentation = result.presentation
                    _state.value = s.copy(
                        activeHint = ActiveHint(presentation, level = 1),
                        selected = presentation.hint.affectedCells.firstOrNull()?.index ?: s.selected,
                        message = GameMessage.HintLevel(presentation.level(1).text, isError = true)
                    )
                }
                is HintResult.Step -> {
                    val presentation = result.presentation
                    _state.value = s.copy(
                        activeHint = ActiveHint(presentation, level = 1),
                        selected = presentation.hint.placements.firstOrNull()?.cell?.index
                            ?: presentation.hint.patternCells.firstOrNull()?.index
                            ?: s.selected,
                        message = GameMessage.HintLevel(presentation.level(1).text)
                    )
                }
            }
            return
        }

        if (active.level < 4) {
            val newActive = active.copy(level = active.level + 1)
            _state.value = s.copy(
                activeHint = newActive,
                message = GameMessage.HintLevel(
                    newActive.presentation.level(newActive.level).text,
                    isError = newActive.presentation.hint.technique == Technique.MISTAKE
                )
            )
            return
        }

        // Stufe 4 erreicht: Schritt anwenden
        val hint = active.presentation.hint
        if (hint.technique == Technique.MISTAKE) {
            _state.value = s.copy(
                activeHint = null,
                selected = hint.affectedCells.firstOrNull()?.index ?: s.selected
            )
            return
        }
        applyHint(s, hint)
    }

    /**
     * Wendet einen logischen Schritt an: Platzierungen setzen (inkl. Peers in
     * beiden Notizebenen), Eliminierungen ins Overlay und in vorhandene Notizen
     * übernehmen. Erzeugt keine neuen Notizen in leeren Feldern (Issue #5).
     */
    private fun applyHint(s: GameState, hint: SudokuHint) {
        pushUndo(s)
        val values = s.values.toMutableList()
        val notes = s.notes.toMutableList()
        val autoNotes = s.autoNotes.toMutableList()

        var placedCell = -1
        var placedValue = 0
        for (p in hint.placements) {
            val i = p.cell.index
            values[i] = p.value
            notes[i] = emptySet()
            autoNotes[i] = emptySet()
            for (peer in Grid.PEERS[i]) {
                if (p.value in notes[peer]) notes[peer] = notes[peer] - p.value
                if (p.value in autoNotes[peer]) autoNotes[peer] = autoNotes[peer] - p.value
            }
            placedCell = i
            placedValue = p.value
        }

        val overlay = HintEngine.eliminationOverlay(hint)
        val eliminations = List(81) { s.eliminations[it] or overlay[it] }
        for (e in hint.eliminations) {
            val i = e.cell.index
            if (e.candidate in notes[i]) notes[i] = notes[i] - e.candidate
            if (e.candidate in autoNotes[i]) autoNotes[i] = autoNotes[i] - e.candidate
        }

        val selected = if (placedCell >= 0) placedCell
            else hint.patternCells.firstOrNull()?.index ?: s.selected
        val executedMessage = if (placedCell >= 0) {
            GameMessage.HintExecuted(placedValue, placedCell / 9 + 1, placedCell % 9 + 1)
        } else {
            GameMessage.HintNotesCleaned
        }

        val placedState = withAutoNotes(
            s.copy(
                values = values,
                notes = notes,
                autoNotes = autoNotes,
                eliminations = eliminations,
                selected = selected,
                undoDepth = undoStack.size,
                activeHint = null,
                hints = s.hints + 1
            )
        )
        val finishedNow = placedState.finished
        val next = placedState.copy(
            message = if (finishedNow) GameMessage.Solved else executedMessage
        )
        _state.value = next
        if (finishedNow) onSolved(next)
        save()
    }

    // ---------------------------------------------------------------- Persistenz

    override fun onCleared() {
        // ViewModel wird weggeräumt (Activity beendet): letzten Stand sicher schreiben.
        saveNowBlocking()
        saveScope.cancel()
        super.onCleared()
    }

    /** Schreibt den Spielstand blockierend auf die Platte – aus Activity.onStop(), bevor der Prozess sterben kann. */
    fun saveNowBlocking() {
        val s = _state.value
        if (!loaded || s.isLoading) return
        val seq = saveSeq.incrementAndGet()
        runBlocking {
            withTimeoutOrNull(2_000) {
                saveMutex.withLock {
                    runCatching { repository.saveGame(SavedGame.from(s, _elapsed.value)) }
                    lastWritten.updateAndGet { cur -> maxOf(cur, seq) }
                }
            }
        }
    }

    private fun save() {
        val s = _state.value
        if (!loaded || s.isLoading) return
        saveRequests.trySend(saveSeq.incrementAndGet() to SavedGame.from(s, _elapsed.value))
    }

    // ---------------------------------------------------------------- Hilfsfunktionen

    private fun pushUndo(s: GameState) {
        undoStack.addLast(BoardSnapshot(s.values, s.notes, s.autoNotes, s.autoManualCells, s.eliminations, s.selected))
        while (undoStack.size > MAX_UNDO) undoStack.removeFirst()
    }

    /** Setzt eine Zahl und entfernt sie aus den Notizen (manuell + Auto) der Nachbarfelder. */
    private fun withValue(s: GameState, cell: Int, number: Int): GameState {
        val values = s.values.toMutableList().also { it[cell] = number }
        val notes = s.notes.toMutableList().also { it[cell] = emptySet() }
        val autoNotes = s.autoNotes.toMutableList().also { it[cell] = emptySet() }
        if (number != 0) {
            for (p in Grid.PEERS[cell]) {
                if (number in notes[p]) notes[p] = notes[p] - number
                if (number in autoNotes[p]) autoNotes[p] = autoNotes[p] - number
            }
        }
        // Das Feld ist belegt (oder geleert): die manuelle Auto-Verwaltung endet hier.
        return s.copy(
            values = values,
            notes = notes,
            autoNotes = autoNotes,
            autoManualCells = s.autoManualCells - cell,
            selected = cell,
            undoDepth = undoStack.size
        )
    }

    private fun onSolved(s: GameState) {
        val time = _elapsed.value
        updateStats(statKey(s.mode, s.difficulty)) { e ->
            val streak = e.streak + 1
            // Bestzeiten zählen nur ohne Hinweise.
            val best = if (s.hints == 0 && (e.bestSeconds == 0 || time < e.bestSeconds)) time else e.bestSeconds
            e.copy(solved = e.solved + 1, bestSeconds = best, streak = streak, bestStreak = maxOf(e.bestStreak, streak))
        }
    }

    /**
     * Read-Modify-Write direkt am Repository: beide ViewModels teilen sich die
     * Statistik, deshalb wird der frische Stand gelesen, bevor geschrieben wird.
     */
    private fun updateStats(key: String, transform: (StatEntry) -> StatEntry) {
        viewModelScope.launch {
            val current = runCatching { repository.loadStats() }.getOrDefault(_stats.value)
            val updated = current.update(key, transform)
            _stats.value = updated
            runCatching { repository.saveStats(updated) }
        }
    }

    companion object {
        private const val MAX_UNDO = 200

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer { SudokuViewModel(GameRepository.from(appContext)) }
            }
        }
    }
}
