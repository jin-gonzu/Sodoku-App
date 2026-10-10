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
import de.example.sudoku.logic.Hint
import de.example.sudoku.logic.HintEngine
import de.example.sudoku.logic.SudokuGenerator
import de.example.sudoku.model.BoardSnapshot
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMessage
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.Settings
import de.example.sudoku.model.StatEntry
import de.example.sudoku.model.Stats
import de.example.sudoku.model.statKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    private val undoStack = ArrayDeque<BoardSnapshot>()
    private var loaded = false
    private var generationJob: Job? = null

    /** Conflated: es zählt nur der jeweils neueste Stand, und die Reihenfolge bleibt garantiert. */
    private val saveRequests = Channel<SavedGame>(Channel.CONFLATED)

    init {
        viewModelScope.launch {
            for (game in saveRequests) runCatching { repository.saveGame(game) }
        }
        viewModelScope.launch {
            val persisted = repository.load()
            _stats.value = persisted.stats
            _settings.value = persisted.settings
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
        _state.update { it.copy(isLoading = true, message = GameMessage.Generating) }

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
        if (t % 10 == 0) save()
    }

    fun selectCell(index: Int) {
        _state.update { it.copy(selected = index.coerceIn(0, 80)) }
    }

    fun setShowErrors(enabled: Boolean) {
        val updated = Settings(showErrors = enabled)
        _settings.value = updated
        viewModelScope.launch { runCatching { repository.saveSettings(updated) } }
    }

    // ---------------------------------------------------------------- Eingaben

    fun enterNumber(number: Int) {
        val s = _state.value
        val i = s.selected
        if (!s.canEdit(i) || s.values[i] == number) return

        pushUndo(s)
        val placed = withValue(s, i, number)

        val conflict = number != 0 && i in placed.conflicts
        val wrongVsSolution = number != 0 && _settings.value.showErrors && number != s.solution[i]
        val finishedNow = placed.finished

        val next = placed.copy(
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
        val current = s.notes[i]
        val updated = if (number in current) current - number else current + number
        val notes = s.notes.toMutableList().also { it[i] = updated }
        _state.value = s.copy(
            notes = notes,
            undoDepth = undoStack.size,
            message = if (number in updated) GameMessage.NoteAdded else GameMessage.NoteRemoved
        )
        save()
    }

    fun clearNotes() {
        val s = _state.value
        val i = s.selected
        if (!s.canEdit(i) || s.values[i] != 0 || s.notes[i].isEmpty()) return
        pushUndo(s)
        val notes = s.notes.toMutableList().also { it[i] = emptySet() }
        _state.value = s.copy(notes = notes, undoDepth = undoStack.size, message = GameMessage.NotesCleared)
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
        _state.value = s.copy(
            values = snapshot.values,
            notes = snapshot.notes,
            selected = snapshot.selected,
            undoDepth = undoStack.size,
            message = GameMessage.UndoDone
        )
        save()
    }

    fun hint() {
        val s = _state.value
        if (s.isLoading) return
        if (s.finished) {
            _state.value = s.copy(message = GameMessage.AlreadySolved)
            return
        }
        when (val hint = HintEngine.find(s)) {
            null -> _state.value = s.copy(message = GameMessage.NoEmptyCell)
            is Hint.Mistake -> _state.value = s.copy(
                selected = hint.cell,
                message = GameMessage.HintMistake(hint.cell / 9 + 1, hint.cell % 9 + 1)
            )
            is Hint.Placement -> {
                pushUndo(s)
                val placed = withValue(s, hint.cell, hint.number)
                val finishedNow = placed.finished
                val explanation = when (hint) {
                    is Hint.Naked -> GameMessage.HintNaked(hint.cell / 9 + 1, hint.cell % 9 + 1, hint.number)
                    is Hint.Hidden -> GameMessage.HintHidden(hint.number)
                    is Hint.Reveal -> GameMessage.HintReveal
                }
                val next = placed.copy(
                    hints = s.hints + 1,
                    message = if (finishedNow) GameMessage.Solved else explanation
                )
                _state.value = next
                if (finishedNow) onSolved(next)
                save()
            }
        }
    }

    // ---------------------------------------------------------------- Persistenz

    /** Wird zusätzlich aus Activity.onStop() aufgerufen. */
    fun saveNow() = save()

    private fun save() {
        val s = _state.value
        if (!loaded || s.isLoading) return
        saveRequests.trySend(SavedGame.from(s, _elapsed.value))
    }

    // ---------------------------------------------------------------- Hilfsfunktionen

    private fun pushUndo(s: GameState) {
        undoStack.addLast(BoardSnapshot(s.values, s.notes, s.selected))
        while (undoStack.size > MAX_UNDO) undoStack.removeFirst()
    }

    /** Setzt eine Zahl und entfernt sie aus den Notizen der Nachbarfelder. */
    private fun withValue(s: GameState, cell: Int, number: Int): GameState {
        val values = s.values.toMutableList().also { it[cell] = number }
        val notes = s.notes.toMutableList().also { it[cell] = emptySet() }
        if (number != 0) {
            for (p in Grid.PEERS[cell]) if (number in notes[p]) notes[p] = notes[p] - number
        }
        return s.copy(values = values, notes = notes, selected = cell, undoDepth = undoStack.size)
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

    private fun updateStats(key: String, transform: (StatEntry) -> StatEntry) {
        val updated = _stats.value.update(key, transform)
        _stats.value = updated
        viewModelScope.launch { runCatching { repository.saveStats(updated) } }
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
