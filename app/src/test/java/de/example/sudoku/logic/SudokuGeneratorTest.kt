package de.example.sudoku.logic

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuGeneratorTest {

    @Test
    fun testEasyAndMediumGeneratesValidUniquelySolvablePuzzles() = runBlocking {
        val easyGame = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.EASY)
        assertEquals("Easy puzzle should have 40 clues", 40, easyGame.givenCount)
        assertEquals("Easy puzzle should have exactly 1 solution", 1, BitSolver(easyGame.puzzle.toIntArray()).findSolutions(2).size)

        val mediumGame = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.MEDIUM)
        assertEquals("Medium puzzle should have 32 clues", 32, mediumGame.givenCount)
        assertEquals("Medium puzzle should have exactly 1 solution", 1, BitSolver(mediumGame.puzzle.toIntArray()).findSolutions(2).size)
    }

    @Test
    fun testHardDifficultyHasNoInitialNakedSinglesAndLowTotalNakedSingles() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.HARD)
        val analysis = SudokuAnalyzer.analyze(game.puzzle.toIntArray())

        assertEquals("Hard puzzle should start with 0 initial Naked Singles", 0, analysis.initialNakedSingles)
        assertTrue("Hard puzzle should have low total Naked Singles during solve", analysis.totalNakedSingles <= 4)
        assertEquals("Hard puzzle should have exactly 1 solution", 1, BitSolver(game.puzzle.toIntArray()).findSolutions(2).size)
    }

    @Test
    fun testVeryHardDifficultyRequiresAdvancedMethods() = runBlocking {
        val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
        val analysis = SudokuAnalyzer.analyze(game.puzzle.toIntArray())

        assertFalse(
            "Very Hard puzzle should NOT be solvable by simple singles alone (requires complex systems)",
            analysis.solvedWithSinglesOnly
        )
        assertEquals("Very Hard puzzle should start with 0 initial Naked Singles", 0, analysis.initialNakedSingles)
        assertEquals("Very Hard puzzle should have exactly 1 solution", 1, BitSolver(game.puzzle.toIntArray()).findSolutions(2).size)
    }
}
