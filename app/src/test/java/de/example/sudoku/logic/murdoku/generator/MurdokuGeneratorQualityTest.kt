package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.logic.murdoku.validation.AttemptDiagnostics
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Qualitätsanforderungen aus dem überarbeiteten Konzept (§16):
 * akzeptierte Level sind eindeutig UND vollständig logisch lösbar, reproduzierbar
 * und tragen Generator-/Regelversion.
 */
class MurdokuGeneratorQualityTest {

    private fun humanSolvable(level: GeneratedMurdokuLevel): HumanSolveResult =
        HumanSolver.solve(
            size = level.size,
            regions = level.regions.toIntArray(),
            victimCell = -1,
            victimPerson = level.victimPerson,
            givens = IntArray(level.size * level.size),
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet(),
            // Brett-Features des Levels mitgeben (Fenster/Außen) – sonst wären
            // NEAR_WINDOW/INSIDE-Clues in der Neu-Lösung ueberall verletzt.
            features = de.example.sudoku.model.MurdokuBoardFeatures(
                windows = level.windows.toBooleanArray(),
                outsideRegions = level.outsideRegions.toBooleanArray()
            )
        ).result

    @Test
    fun `akzeptiertes Level ist eindeutig und vollständig logisch lösbar`() {
        for (difficulty in listOf(Difficulty.EASY, Difficulty.HARD)) {
            val level = MurdokuGenerator.generate(size = 5, difficulty = difficulty, seed = 4242L, budgetMs = 10_000)
            assertEquals(
                "Level für $difficulty muss vollständig logisch lösbar sein",
                HumanSolveResult.FULLY_SOLVABLE,
                humanSolvable(level)
            )
        }
    }

    @Test
    fun `onAttempt liefert Diagnosen mit mindestens einem akzeptierten Versuch`() {
        val attempts = mutableListOf<AttemptDiagnostics>()
        MurdokuGenerator.generate(
            size = 5, difficulty = Difficulty.MEDIUM, seed = 99L, budgetMs = 10_000,
            onAttempt = { attempts.add(it) }
        )
        assertTrue("keine Versuche protokolliert", attempts.isNotEmpty())
        assertTrue("kein akzeptierter Versuch", attempts.any { it.accepted })
        // akzeptierte Versuche sind eindeutig UND vollständig logisch lösbar
        for (a in attempts.filter { it.accepted }) {
            assertEquals(
                "akzeptierter Versuch ${a.attempt} muss FULLY_SOLVABLE melden",
                HumanSolveResult.FULLY_SOLVABLE,
                a.humanResult
            )
        }
    }
}
