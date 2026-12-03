package de.example.sudoku

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.example.sudoku.data.GameRepository
import de.example.sudoku.data.SavedMurdokuGame
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.MurdokuGenerator
import de.example.sudoku.logic.murdoku.MurdokuHint
import de.example.sudoku.logic.murdoku.MurdokuHintEngine
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.MurdokuState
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

/** Nur das Brett samt Auswahl und Markierungen – Zeit und Fehler sind bewusst NICHT Teil des Undo. */
private class MurdokuSnapshot(
    val values: List<Int>,
    val marks: List<Int>,
    val selectedCell: Int,
    val selectedPerson: Int
)

/**
 * ViewModel für den Murdoku-Modus (eigenes Spiel neben dem Sudoku):
 * Platzieren/Verschieben von Personen auf einem n×n-Gitter, ✕-Markierungen,
 * Regelprüfung, Undo, Reset, erklärende Hinweise, Sieg-Erkennung mit Täter.
 */
class MurdokuViewModel(private val repository: GameRepository) : ViewModel() {

    private val _state = MutableStateFlow(MurdokuState())
    val state: StateFlow<MurdokuState> = _state.asStateFlow()

    /** Eigener Flow: die Sekunden-Ticks sollen nicht das ganze Brett neu zeichnen. */
    private val _elapsed = MutableStateFlow(0)
    val elapsed: StateFlow<Int> = _elapsed.asStateFlow()

    private val _stats = MutableStateFlow(Stats())
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val _showErrors = MutableStateFlow(false)
    val showErrors: StateFlow<Boolean> = _showErrors.asStateFlow()

    private val undoStack = ArrayDeque<MurdokuSnapshot>()
    private var loaded = false
    private var generationJob: Job? = null

    /**
     * Conflated: es zählt nur der jeweils neueste Stand, und die Reihenfolge bleibt garantiert.
     * Jeder Stand trägt eine monotone Sequenznummer; veraltete Writes werden verworfen.
     */
    private val saveRequests = Channel<Pair<Long, SavedMurdokuGame>>(Channel.CONFLATED)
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
                        runCatching { repository.saveMurdokuGame(game) }
                        lastWritten.updateAndGet { cur -> maxOf(cur, seq) }
                    }
                }
            }
        }
        viewModelScope.launch {
            val persisted = repository.load()
            _stats.value = persisted.stats
            _showErrors.value = persisted.settings.showErrors
            loaded = true

            val saved = repository.loadMurdokuGame()
            val restored = saved?.let { runCatching { it.toState() }.getOrNull() }
            if (restored != null) {
                _elapsed.value = saved.elapsed
                _state.value = restored
            } else {
                // Kein oder beschädigter Spielstand: neuer Fall statt leerem Brett.
                startNewGame(Difficulty.EASY)
            }
        }
    }

    // ---------------------------------------------------------------- Spielablauf

    fun newGame(difficulty: Difficulty) = startNewGame(difficulty)

    /** Lädt ein fest mitgeliefertes Level (z. B. 1:1 von murdoku.com) als neuen Fall. */
    fun loadLevel(level: BundledMurdokuLevel) {
        generationJob?.cancel()
        val previous = _state.value
        // Ein angefangener, aber abgebrochener Fall beendet die Serie.
        if (!previous.isLoading && !previous.finished && previous.size > 0 && previous.values != previous.givens) {
            updateStats(statKey(GameMode.MURDOKU, previous.difficulty)) { it.copy(streak = 0) }
        }
        undoStack.clear()
        _elapsed.value = 0
        updateStats(statKey(GameMode.MURDOKU, level.difficulty)) { it.copy(played = it.played + 1) }
        _state.value = MurdokuState(
            difficulty = level.difficulty,
            size = level.size,
            regions = level.regions,
            regionNames = level.regionNames,
            victimCell = level.victimCell,
            victimPerson = level.victimPerson,
            givens = level.givens,
            clues = level.clues,
            objects = level.objects,
            walkable = level.walkable,
            carpetFrames = level.carpetFrames,
            solution = level.solution,
            values = level.givens,
            marks = List(level.size * level.size) { 0 },
            names = level.names,
            selectedCell = level.victimCell,
            selectedPerson = (1..level.size).first { it != level.victimPerson },
            isLoading = false,
            message = MurdokuMessage.LevelLoaded(level.title),
            levelTitle = level.title,
            customClueTexts = level.clueTexts,
            solutionHints = level.solutionHints,
            regionFloorTypes = level.regionFloorTypes,
            regionFillColors = level.regionFillColors,
            regionEdgeColors = level.regionEdgeColors,
            objectColors = level.objectColors,
            personNames = level.personNames,
            roomNames = level.roomNames
        )
        save()
    }

    private fun startNewGame(difficulty: Difficulty) {
        generationJob?.cancel()
        val previous = _state.value
        // Ein angefangener, aber abgebrochener Fall beendet die Serie.
        if (!previous.isLoading && !previous.finished && previous.size > 0 && previous.values != previous.givens) {
            updateStats(statKey(GameMode.MURDOKU, previous.difficulty)) { it.copy(streak = 0) }
        }
        _state.update { it.copy(isLoading = true, message = MurdokuMessage.Generating, activeHint = null) }

        generationJob = viewModelScope.launch {
            val g = withContext(Dispatchers.Default) { MurdokuGenerator.generate(difficulty) }
            undoStack.clear()
            _elapsed.value = 0
            updateStats(statKey(GameMode.MURDOKU, difficulty)) { it.copy(played = it.played + 1) }
            _state.value = MurdokuState(
                difficulty = difficulty,
                size = g.size,
                regions = g.regions,
                regionNames = g.regionNames,
                victimCell = g.victimCell,
                victimPerson = g.victimPerson,
                givens = g.givens,
                clues = g.clues,
                objects = g.objects,
                walkable = g.walkable,
                solution = g.solution,
                values = g.givens,
                marks = List(g.size * g.size) { 0 },
                names = g.names,
                selectedCell = g.victimCell,
                selectedPerson = (1..g.size).first { it != g.victimPerson },
                isLoading = false,
                message = MurdokuMessage.NewGame(difficulty)
            )
            save()
        }
    }

    /** Wird von der UI jede Sekunde aufgerufen, solange die App sichtbar und das Spiel aktiv ist. */
    fun tick() {
        val s = _state.value
        if (!loaded || s.isLoading || s.finished) return
        _elapsed.value += 1
    }

    fun setShowErrors(enabled: Boolean) {
        _showErrors.value = enabled
        viewModelScope.launch { runCatching { repository.saveShowErrors(enabled) } }
    }

    // ---------------------------------------------------------------- Eingaben

    /** Merkt sich die ausgewählte Person (Karte/Pad). */
    fun selectPerson(person: Int) {
        val s = _state.value
        if (s.isLoading || s.size == 0 || person !in s.suspects) return
        _state.update { it.copy(selectedPerson = person, activeHint = null) }
    }

    /**
     * Tippen auf ein Feld im Platziermodus: Feld wird ausgewählt; ist es bearbeitbar,
     * wird die ausgewählte Person platziert bzw. verschoben (erneuter Tap auf dieselbe
     * Person entfernt sie).
     */
    fun onCellTap(index: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        if (!s.canEdit(i)) {
            _state.update { it.copy(selectedCell = i, activeHint = null) }
            return
        }
        if (s.values[i] == s.selectedPerson) removeAt(i) else placeAt(i, s.selectedPerson)
    }

    /** Tippen auf ein Feld im Markiermodus: ✕-Markierung der ausgewählten Person umschalten. */
    fun onCellTapMark(index: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        if (!s.canMark(i)) {
            _state.update { it.copy(selectedCell = i, activeHint = null) }
            return
        }
        pushUndo(s)
        val wasMarked = s.isMarked(i, s.selectedPerson)
        val marks = MurdokuRules.toggleMark(s.marks, i, s.selectedPerson, s.cellCount)
        _state.value = s.copy(
            marks = marks,
            selectedCell = i,
            undoDepth = undoStack.size,
            activeHint = null,
            message = if (wasMarked) MurdokuMessage.Unmarked(s.selectedPerson)
            else MurdokuMessage.Marked(s.selectedPerson)
        )
        save()
    }

    fun clearSelectedCell() {
        val s = _state.value
        if (s.selectedCell >= 0) removeAt(s.selectedCell)
    }

    private fun placeAt(i: Int, person: Int) {
        val s = _state.value
        if (!s.canEdit(i) || s.values[i] == person) return
        // Eine als Vorgabe platzierte Person darf nicht verschoben werden.
        val oldCell = s.values.indexOf(person)
        if (oldCell >= 0 && s.givens.getOrElse(oldCell) { 0 } != 0) {
            _state.update { it.copy(selectedCell = i, activeHint = null) }
            return
        }
        pushUndo(s)
        val wasPlacedElsewhere = oldCell >= 0
        // Verschieben: die Person verschwindet von ihrer alten Zelle (keine Dopplung).
        val newValues = MurdokuRules.applyPlacement(s.values, i, person)
        val placed = s.copy(
            values = newValues,
            selectedCell = i,
            undoDepth = undoStack.size,
            activeHint = null
        )
        val conflict = i in placed.conflicts
        val wrong = _showErrors.value && person != s.solution[i]
        val next = placed.copy(
            mistakes = s.mistakes + if (conflict || wrong) 1 else 0,
            message = when {
                placed.finished -> MurdokuMessage.Solved
                conflict -> MurdokuMessage.Conflict
                wrong -> MurdokuMessage.WrongPerson
                wasPlacedElsewhere -> MurdokuMessage.Moved(person)
                else -> MurdokuMessage.Placed(person)
            }
        )
        _state.value = next
        if (next.finished) onSolved(next)
        save()
    }

    private fun removeAt(i: Int) {
        val s = _state.value
        if (!s.canEdit(i) || s.values[i] == 0) return
        pushUndo(s)
        _state.value = s.copy(
            values = s.values.toMutableList().also { it[i] = 0 },
            selectedCell = i,
            undoDepth = undoStack.size,
            activeHint = null,
            message = MurdokuMessage.Removed
        )
        save()
    }

    /** Setzt das Brett auf die Vorgaben zurück (Markierungen inklusive); ist per Undo rückgängig. */
    fun reset() {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        if (s.values == s.givens && s.marks.all { it == 0 }) {
            _state.value = s.copy(message = MurdokuMessage.ResetDone)
            return
        }
        pushUndo(s)
        _state.value = s.copy(
            values = s.givens,
            marks = List(s.cellCount) { 0 },
            undoDepth = undoStack.size,
            activeHint = null,
            message = MurdokuMessage.ResetDone
        )
        save()
    }

    /** Prüft das aktuelle Brett: Konflikte und verletzte Clues. */
    fun check() {
        val s = _state.value
        if (s.isLoading || s.size == 0) return
        val message = when {
            s.conflicts.isNotEmpty() -> MurdokuMessage.CheckConflict
            else -> s.firstViolatedClue()?.let { MurdokuMessage.CheckClue(it.suspect) }
                ?: MurdokuMessage.CheckOk
        }
        _state.value = s.copy(message = message, activeHint = null)
    }

    // ---------------------------------------------------------------- Hinweise

    /** Berechnet den nächsten logischen Schritt mit zentraler Regelauswertung. */
    fun hint() {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val h = MurdokuHintEngine.nextHint(
            values = s.values.toIntArray(),
            size = s.size,
            regions = s.regions.toIntArray(),
            victimCell = s.victimCell,
            givens = s.givens.toIntArray(),
            clues = s.clues,
            objects = s.objects.toIntArray(),
            walkable = s.walkable.toSet(),
            marks = s.marks
        )
        _state.update {
            it.copy(
                activeHint = h,
                hints = it.hints + 1,
                message = if (h == null) MurdokuMessage.NoHint else it.message
            )
        }
        save()
    }

    /** Wendet den aktiven Hinweis an (Platzierung oder ✕-Markierung). */
    fun applyHint() {
        val s = _state.value
        val h = s.activeHint ?: return
        when (h.kind) {
            MurdokuHint.Kind.PLACE -> {
                if (s.canEdit(h.cell)) {
                    _state.update { it.copy(selectedPerson = h.person) }
                    placeAt(h.cell, h.person)
                }
            }
            MurdokuHint.Kind.ELIMINATE -> {
                if (s.canMark(h.cell) && !s.isMarked(h.cell, h.person)) {
                    pushUndo(s)
                    _state.value = s.copy(
                        marks = MurdokuRules.toggleMark(s.marks, h.cell, h.person, s.cellCount),
                        selectedCell = h.cell,
                        selectedPerson = h.person,
                        undoDepth = undoStack.size,
                        activeHint = null,
                        message = MurdokuMessage.Marked(h.person)
                    )
                    save()
                } else {
                    _state.update { it.copy(activeHint = null) }
                }
            }
            MurdokuHint.Kind.CONTRADICTION -> _state.update { it.copy(activeHint = null) }
        }
    }

    fun clearHint() {
        if (_state.value.activeHint != null) _state.update { it.copy(activeHint = null) }
    }

    // ---------------------------------------------------------------- Undo

    fun undo() {
        val s = _state.value
        if (s.isLoading || s.finished) return
        val snapshot = undoStack.removeLastOrNull()
        if (snapshot == null) {
            _state.value = s.copy(message = MurdokuMessage.NothingToUndo)
            return
        }
        // Nur das Brett wird zurückgesetzt; Zeit und Fehler bleiben unangetastet.
        _state.value = s.copy(
            values = snapshot.values,
            marks = snapshot.marks,
            selectedCell = snapshot.selectedCell,
            selectedPerson = snapshot.selectedPerson,
            undoDepth = undoStack.size,
            activeHint = null,
            message = MurdokuMessage.UndoDone
        )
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
        if (!loaded || s.isLoading || s.size == 0) return
        val seq = saveSeq.incrementAndGet()
        runBlocking {
            withTimeoutOrNull(2_000) {
                saveMutex.withLock {
                    runCatching { repository.saveMurdokuGame(SavedMurdokuGame.from(s, _elapsed.value)) }
                    lastWritten.updateAndGet { cur -> maxOf(cur, seq) }
                }
            }
        }
    }

    private fun save() {
        val s = _state.value
        if (!loaded || s.isLoading || s.size == 0) return
        saveRequests.trySend(saveSeq.incrementAndGet() to SavedMurdokuGame.from(s, _elapsed.value))
    }

    // ---------------------------------------------------------------- Hilfsfunktionen

    private fun pushUndo(s: MurdokuState) {
        undoStack.addLast(MurdokuSnapshot(s.values, s.marks, s.selectedCell, s.selectedPerson))
        while (undoStack.size > MAX_UNDO) undoStack.removeFirst()
    }

    private fun onSolved(s: MurdokuState) {
        val time = _elapsed.value
        updateStats(statKey(GameMode.MURDOKU, s.difficulty)) { e ->
            val streak = e.streak + 1
            val best = if (e.bestSeconds == 0 || time < e.bestSeconds) time else e.bestSeconds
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
                initializer { MurdokuViewModel(GameRepository.from(appContext)) }
            }
        }
    }
}
