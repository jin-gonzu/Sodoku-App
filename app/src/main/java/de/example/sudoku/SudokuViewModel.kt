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
import de.example.sudoku.logic.RuleChecker
import de.example.sudoku.logic.SudokuGenerator
import de.example.sudoku.model.ActiveHint
import de.example.sudoku.model.AppTheme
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
        if (t % 10 == 0) save()
    }

    fun selectCell(index: Int) {
        val s = _state.value
        val clamped = index.coerceIn(0, 80)
        val clearHint = s.activeHint != null && s.activeHint.hint.targetCell != clamped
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
        val current = s.notes[i]
        val updated = if (number in current) current - number else current + number
        val notes = s.notes.toMutableList().also { it[i] = updated }
        _state.value = s.copy(
            notes = notes,
            undoDepth = undoStack.size,
            activeHint = null,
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
        _state.value = s.copy(
            notes = notes,
            undoDepth = undoStack.size,
            activeHint = null,
            message = GameMessage.NotesCleared
        )
        save()
    }

    fun autoFillNotes() {
        val s = _state.value
        if (s.isLoading || s.finished) return
        pushUndo(s)
        val candidates = RuleChecker.candidates(s.values, s.cages)
        val newNotes = s.notes.mapIndexed { i, _ ->
            if (s.values[i] == 0) {
                val mask = candidates[i]
                (1..9).filterTo(HashSet()) { d -> (mask and (1 shl (d - 1))) != 0 }
            } else {
                emptySet()
            }
        }
        _state.value = s.copy(
            notes = newNotes,
            undoDepth = undoStack.size,
            activeHint = null,
            message = GameMessage.AutoNotesFilled
        )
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
            activeHint = null,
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

        val active = s.activeHint
        if (active == null) {
            val foundHint = HintEngine.find(s)
            if (foundHint == null) {
                _state.value = s.copy(message = GameMessage.NoEmptyCell)
                return
            }
            val newActive = ActiveHint(foundHint, stage = 1)
            _state.value = s.copy(
                activeHint = newActive,
                selected = foundHint.targetCell,
                message = messageForStage(foundHint, stage = 1)
            )
        } else {
            val currentHint = active.hint
            when (active.stage) {
                1 -> {
                    val newActive = active.copy(stage = 2)
                    _state.value = s.copy(
                        activeHint = newActive,
                        message = messageForStage(currentHint, stage = 2)
                    )
                }
                2 -> {
                    // Stufe 3: Anwenden
                    if (currentHint is Hint.Actionable) {
                        pushUndo(s)
                        val startingNotes = if (s.notes.all { it.isEmpty() }) {
                            val candidates = RuleChecker.candidates(s.values, s.cages)
                            s.notes.mapIndexed { i, _ ->
                                if (s.values[i] == 0) {
                                    val mask = candidates[i]
                                    (1..9).filterTo(HashSet()) { d -> (mask and (1 shl (d - 1))) != 0 }
                                } else {
                                    emptySet()
                                }
                            }
                        } else {
                            s.notes
                        }
                        val (newValues, newNotes) = currentHint.applyTo(s.values, startingNotes)
                        val r = currentHint.targetCell / 9 + 1
                        val c = currentHint.targetCell % 9 + 1
                        val executedMessage = if (currentHint.number != 0) {
                            GameMessage.HintExecuted(currentHint.number, r, c)
                        } else {
                            GameMessage.HintNotesCleaned
                        }
                        val placedState = s.copy(
                            values = newValues,
                            notes = newNotes,
                            selected = currentHint.targetCell,
                            undoDepth = undoStack.size,
                            activeHint = null,
                            hints = s.hints + 1
                        )
                        val finishedNow = placedState.finished
                        val next = placedState.copy(
                            message = if (finishedNow) GameMessage.Solved else executedMessage
                        )
                        _state.value = next
                        if (finishedNow) onSolved(next)
                        save()
                    } else if (currentHint is Hint.Mistake) {
                        _state.value = s.copy(
                            activeHint = null,
                            selected = currentHint.targetCell
                        )
                    }
                }
            }
        }
    }

    private fun messageForStage(hint: Hint, stage: Int): GameMessage {
        val row = hint.targetCell / 9 + 1
        val col = hint.targetCell % 9 + 1
        return when (hint) {
            is Hint.Mistake -> if (stage == 1) {
                GameMessage.HintMistakeStage1(row, col)
            } else {
                GameMessage.HintMistakeStage2(row, col, hint.wrongValue, hint.correctValue)
            }
            is Hint.NakedSingle -> if (stage == 1) {
                GameMessage.HintNakedSingleStage1(row, col)
            } else {
                GameMessage.HintNakedSingleStage2(row, col, hint.number)
            }
            is Hint.HiddenSingle -> if (stage == 1) {
                GameMessage.HintHiddenSingleStage1(hint.unitType, hint.unitIndex)
            } else {
                GameMessage.HintHiddenSingleStage2(hint.unitType, hint.unitIndex, row, col, hint.number)
            }
            is Hint.NakedPair -> if (stage == 1) {
                GameMessage.HintNakedPairStage1(hint.unitType, hint.unitIndex)
            } else {
                val numsStr = hint.pairNumbers.sorted().joinToString(", ")
                GameMessage.HintNakedPairStage2(hint.unitType, hint.unitIndex, numsStr)
            }
            is Hint.PointingPair -> if (stage == 1) {
                GameMessage.HintPointingPairStage1(hint.boxIndex, hint.lineType, hint.lineIndex)
            } else {
                GameMessage.HintPointingPairStage2(hint.number, hint.boxIndex, hint.lineType, hint.lineIndex)
            }
            is Hint.HiddenPair -> if (stage == 1) {
                GameMessage.HintHiddenPairStage1(hint.unitType, hint.unitIndex)
            } else {
                val numsStr = hint.pairNumbers.sorted().joinToString(", ")
                GameMessage.HintHiddenPairStage2(hint.unitType, hint.unitIndex, numsStr)
            }
            is Hint.NakedTriple -> if (stage == 1) {
                GameMessage.HintNakedTripleStage1(hint.unitType, hint.unitIndex)
            } else {
                val numsStr = hint.tripleNumbers.sorted().joinToString(", ")
                GameMessage.HintNakedTripleStage2(hint.unitType, hint.unitIndex, numsStr)
            }
            is Hint.XWing -> if (stage == 1) {
                GameMessage.HintXWingStage1(hint.number)
            } else {
                GameMessage.HintXWingStage2(hint.number, hint.lineType, hint.lines.first, hint.lines.second)
            }
            is Hint.Reveal -> if (stage == 1) {
                GameMessage.HintRevealStage1(row, col)
            } else {
                GameMessage.HintRevealStage2(row, col, hint.number)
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
