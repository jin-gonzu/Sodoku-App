package de.example.sudoku.logic

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HintEngineTest {

    @Test
    fun testHintEngineFindsHintOnVeryHardPuzzle() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
        val state = GameState(
            mode = GameMode.NORMAL,
            difficulty = Difficulty.VERY_HARD,
            puzzle = game.puzzle,
            solution = game.solution,
            values = game.puzzle,
            isLoading = false
        )

        val hint = HintEngine.find(state)
        assertNotNull("HintEngine should find a hint on Very Hard puzzle", hint)
    }

    @Test
    fun testHintDoesNotRepeatAfterApplication() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
        var state = GameState(
            mode = GameMode.NORMAL,
            difficulty = Difficulty.VERY_HARD,
            puzzle = game.puzzle,
            solution = game.solution,
            values = game.puzzle,
            isLoading = false
        )

        val firstHint = HintEngine.find(state)
        assertNotNull("Should find initial hint", firstHint)

        if (firstHint is Hint.Actionable) {
            val startingNotes = if (state.notes.all { it.isEmpty() }) {
                val cand = RuleChecker.candidates(state.values, state.cages)
                state.notes.mapIndexed { i, _ ->
                    if (state.values[i] == 0) {
                        val mask = cand[i]
                        (1..9).filterTo(HashSet()) { d -> (mask and (1 shl (d - 1))) != 0 }
                    } else {
                        emptySet()
                    }
                }
            } else {
                state.notes
            }

            val (newValues, newNotes) = firstHint.applyTo(state.values, startingNotes)
            state = state.copy(values = newValues, notes = newNotes)

            val secondHint = HintEngine.find(state)
            if (firstHint is Hint.HiddenPair && secondHint is Hint.HiddenPair) {
                assertNotEquals("Should not repeat the same HiddenPair hint", firstHint.pairCells, secondHint.pairCells)
            }
        }
    }
}
