package de.example.sudoku

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.example.sudoku.data.GameRepository
import de.example.sudoku.data.SavedMurdokuGame
import de.example.sudoku.logic.murdoku.MurdokuGenerator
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

/** Nur das Brett samt Auswahl – Zeit und Fehler sind bewusst NICHT Teil des Undo. */
private class MurdokuSnapshot(
    val values: List<Int>,
    val selectedCell: Int,
    val selectedPerson: Int
)

/**
 * ViewModel für den Murdoku-Modus (eigenes Spiel neben dem Sudoku):
 * Platzieren von Personen auf einem n×n-Gitter, Regelprüfung, Undo, Sieg-Erkennung.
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

    private fun startNewGame(difficulty: Difficulty) {
        generationJob?.cancel()
        val previous = _state.value
        // Ein angefangener, aber abgebrochener Fall beendet die Serie.
        if (!previous.isLoading && !previous.finished && previous.size > 0 && previous.values != previous.givens) {
            updateStats(statKey(GameMode.MURDOKU, previous.difficulty)) { it.copy(streak = 0) }
        }
        _state.update { it.copy(isLoading = true, message = MurdokuMessage.Generating) }

        generationJob = viewModelScope.launch {
            val g = withContext(Dispatchers.Default) { MurdokuGenerator.generate(difficulty) }
            undoStack.clear()
            _elapsed.value = 0
            updateStats(statKey(GameMode.MURDOKU, difficulty)) { it.copy(played = it.played + 1) }
            _state.value = MurdokuState(
                difficulty = difficulty,
                size = g.size,
                regions = g.regions,
                victimCell = g.victimCell,
                victimPerson = g.victimPerson,
                givens = g.givens,
                clues = g.clues,
                objects = g.objects,
                solution = g.solution,
                values = g.givens,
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

    /** Merkt sich die ausgewählte Person (Pad). */
    fun selectPerson(person: Int) {
        val s = _state.value
        if (s.isLoading || s.size == 0 || person !in s.suspects) return
        _state.update { it.copy(selectedPerson = person) }
    }

    /**
     * Tippen auf ein Feld: Feld wird ausgewählt; ist es bearbeitbar, wird die
     * ausgewählte Person platziert (erneuter Tap auf dieselbe Person entfernt sie).
     */
    fun onCellTap(index: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        if (!s.canEdit(i)) {
            _state.update { it.copy(selectedCell = i) }
            return
        }
        if (s.values[i] == s.selectedPerson) removeAt(i) else placeAt(i, s.selectedPerson)
    }

    fun clearSelectedCell() {
        val s = _state.value
        if (s.selectedCell >= 0) removeAt(s.selectedCell)
    }

    private fun placeAt(i: Int, person: Int) {
        val s = _state.value
        if (!s.canEdit(i) || s.values[i] == person) return
        pushUndo(s)
        val placed = s.copy(
            values = s.values.toMutableList().also { it[i] = person },
            selectedCell = i,
            undoDepth = undoStack.size
        )
        val conflict = i in placed.conflicts
        val wrong = _showErrors.value && person != s.solution[i]
        val next = placed.copy(
            mistakes = s.mistakes + if (conflict || wrong) 1 else 0,
            message = when {
                placed.finished -> MurdokuMessage.Solved
                conflict -> MurdokuMessage.Conflict
                wrong -> MurdokuMessage.WrongPerson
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
            message = MurdokuMessage.Removed
        )
        save()
    }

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
            selectedCell = snapshot.selectedCell,
            selectedPerson = snapshot.selectedPerson,
            undoDepth = undoStack.size,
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
        undoStack.addLast(MurdokuSnapshot(s.values, s.selectedCell, s.selectedPerson))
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
