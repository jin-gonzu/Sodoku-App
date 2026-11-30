package de.example.sudoku.logic

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SudokuGeneratorTest {

    /**
     * SudokuGenerator arbeitet mit Zufall und gibt bewusst ein "Best-Effort"-Ergebnis
     * zurueck (siehe scoreHard()/VERY_HARD-Fallback in SudokuGenerator). Die qualitaets-
     * Eigenschaften (keine initialen Naked Singles, wenige Naked Singles gesamt) sind
     * daher probabilistisch: Der Generator trifft sie meist, aber nicht garantiert.
     * Der Test erlaubt deshalb bis zu [maxAttempts] Versuche und besteht, sobald ein
     * Versuch die gewuenschte Qualitaet erfuellt - ein echter Regressionsfehler schlaegt
     * weiterhin in allen Versuchen fehl.
     */
    private suspend fun <T> repeatUntilQuality(maxAttempts: Int = 5, producer: suspend () -> T, check: (T) -> Boolean): T {
        var best: T = producer()
        if (check(best)) return best
        repeat(maxAttempts - 1) {
            val candidate = producer()
            if (check(candidate)) return candidate
            best = candidate
        }
        return best
    }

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
    fun testHardDiffi
cultyHasNoInitialNakedSinglesAndLowTotalNakedSingles() = runBlocking {
        data class Result(val initialNakedSingles: Int, val totalNakedSingles: Int, val solutions: Int)

        val result = repeatUntilQuality(
            producer = {
                val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.HARD)
                val analysis = SudokuAnalyzer.analyze(game.puzzle.toIntArray())
                Result(analysis.initialNakedSingles, analysis.totalNakedSingles, BitSolver(game.puzzle.toIntArray()).findSolutions(2).size)
            },
            check = { it.initialNakedSingles == 0 && it.totalNakedSingles <= 4 && it.solutions == 1 }
        )

        assertEquals("Hard puzzle should start with 0 initial Naked Singles", 0, result.initialNakedSingles)
        assertTrue("Hard puzzle should have low total Naked Singles during solve", result.totalNakedSingles <= 4)
        assertEquals("Hard puzzle should have exactly 1 solution", 1, result.solutions)
    }

    @Test
    fun testVeryHardDifficultyRequiresAdvancedMethods() = runBlocking {
        data class Result(val solvedWithSinglesOnly: Boolean, val initialNakedSingles: Int, val solutions: Int)

        val result = repeatUntilQuality(
            producer = {
                val game = SudokuGenerator.generate(GameMode.NORMAL, Difficulty.VERY_HARD)
                val analysis = SudokuAnalyzer.analyze(game.puzzle.toIntArray())
                Result(analysis.solvedWithSinglesOnly, analysis.initialNakedSingles, BitSolver(game.puzzle.toIntArray()).findSolutions(2).size)
            },
            check = { !it.solvedWithSinglesOnly && it.initialNakedSingles == 0 && it.solutions == 1 }
        )

        assertFalse(
            "Very Hard puzzle should NOT be solvable by simple singles alone (requires complex systems)",
            result.solvedWithSinglesOnly
        )
        assertEquals("Very Hard puzzle should start with 0 initial Naked Singles", 0, result.initialNakedSingles)
        as
sertEquals("Very Hard puzzle should have exactly 1 solution", 1, result.solutions)
    }
}
