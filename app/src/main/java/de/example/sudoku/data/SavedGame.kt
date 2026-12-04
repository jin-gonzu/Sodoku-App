package de.example.sudoku.data

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMessage
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.KillerCage
import kotlinx.serialization.Serializable

/** Serialisierbarer Spielstand. Notizen werden als Bitmaske (Bit d-1 = Ziffer d) gespeichert. */
@Serializable
data class SavedGame(
    val mode: GameMode = GameMode.NORMAL,
    val difficulty: Difficulty = Difficulty.EASY,
    val cages: List<KillerCage> = emptyList(),
    val puzzle: List<Int>,
    val solution: List<Int>,
    val values: List<Int>,
    val notes: List<Int>,
    /** Separate Auto-Kandidaten-Ebene (Bitmasken). Fehlt das Feld (alter Spielstand), ist sie leer. */
    val autoNotes: List<Int> = emptyList(),
    /** Felder, deren Auto-Kandidaten manuell bearbeitet wurden. */
    val autoManualCells: List<Int> = emptyList(),
    val selected: Int = 40,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val elapsed: Int = 0
) {
    /** Wirft bei beschädigten Daten eine Exception – der Aufrufer fängt sie ab. */
    fun toState(): GameState {
        require(puzzle.size == 81 && solution.size == 81 && values.size == 81 && notes.size == 81)
        require((puzzle + solution + values).all { it in 0..9 })
        require(solution.none { it == 0 })
        require(selected in 0..80)
        require(cages.all { cage -> cage.cells.size in 1..9 && cage.cells.all { it in 0..80 } })
        if (mode == GameMode.KILLER) require(cages.sumOf { it.cells.size } == 81)
        return GameState(
            mode = mode,
            difficulty = difficulty,
            cages = cages,
            puzzle = puzzle,
            solution = solution,
            values = values,
            notes = notes.map { mask -> (1..9).filter { ((mask shr (it - 1)) and 1) == 1 }.toSet() },
            autoNotes = if (autoNotes.size == 81) {
                autoNotes.map { mask -> (1..9).filter { ((mask shr (it - 1)) and 1) == 1 }.toSet() }
            } else {
                List(81) { emptySet() }
            },
            autoManualCells = autoManualCells.filter { it in 0..80 }.toSet(),
            selected = selected,
            mistakes = mistakes,
            hints = hints,
            undoDepth = 0,
            isLoading = false,
            message = GameMessage.Resumed
        )
    }

    companion object {
        fun from(s: GameState, elapsed: Int) = SavedGame(
            mode = s.mode,
            difficulty = s.difficulty,
            cages = s.cages,
            puzzle = s.puzzle,
            solution = s.solution,
            values = s.values,
            notes = s.notes.map { set -> set.fold(0) { acc, n -> acc or (1 shl (n - 1)) } },
            autoNotes = s.autoNotes.map { set -> set.fold(0) { acc, n -> acc or (1 shl (n - 1)) } },
            autoManualCells = s.autoManualCells.toList(),
            selected = s.selected,
            mistakes = s.mistakes,
            hints = s.hints,
            elapsed = elapsed
        )
    }
}
