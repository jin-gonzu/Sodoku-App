package de.example.sudoku.logic

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import kotlinx.coroutines.runBlocking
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
}
