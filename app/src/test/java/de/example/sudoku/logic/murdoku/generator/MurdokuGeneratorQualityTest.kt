package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.logic.murdoku.validation.AttemptDiagnostics
import de.example.sudoku.logic.murdoku.validation.LevelValidator
import de.example.sudoku.logic.murdoku.validation.ValidationResult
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
            victimCell = level.victimCell,
            victimPerson = level.victimPerson,
            givens = IntArray(level.size * level.size),
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet()
        ).result

    @Test
    fun `akzeptiertes Level ist eindeutig und vollständig logisch lösbar`() {
        for (difficulty in Difficulty.entries) {
            val level = MurdokuGenerator.generate(size = 5, difficulty = difficulty, seed = 4242L, budgetMs = 8_000)
            val validation = LevelValidator.validate(
                level.size, level.regions.toIntArray(), level.victimCell,
                level.objects.toIntArray(), level.clues, victimPerson = level.victimPerson
            )
            assertEquals("Level muss eindeutig sein ($difficulty)", ValidationResult.UNIQUE, validation)
            assertEquals(
                "Level muss vollständig logisch lösbar sein ($difficulty) – Human Solver nur mit Deduction Rules",
                HumanSolveResult.FULLY_SOLVABLE, humanSolvable(level)
            )
        }
    }

    @Test
    fun `Level speichert Generator- und Regelversion`() {
        val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 7L, budgetMs = 8_000)
        assertEquals(GeneratedMurdokuLevel.GENERATOR_VERSION, level.generatorVersion)
        assertEquals(GeneratedMurdokuLevel.RULE_VERSION, level.ruleVersion)
    }

    @Test
    fun `onAttempt liefert Diagnosen mit mindestens einem akzeptierten Versuch`() {
        val events = mutableListOf<AttemptDiagnostics>()
        MurdokuGenerator.generate(
            size = 5, difficulty = Difficulty.MEDIUM, seed = 99L, budgetMs = 8_000,
            onAttempt = { events.add(it) }
        )
        assertTrue("mindestens ein Versuch gemeldet", events.isNotEmpty())
        assertTrue("mindestens ein akzeptierter Versuch", events.any { it.accepted })
        val accepted = events.first { it.accepted }
        assertEquals(ValidationResult.UNIQUE, accepted.validation)
        assertEquals(HumanSolveResult.FULLY_SOLVABLE, accepted.humanResult)
        assertTrue(events.all { it.elapsedMs >= 0 })
    }

    @Test
    fun `gleicher Seed erzeugt weiterhin das gleiche Level`() {
        val a = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.HARD, seed = 1234L, budgetMs = 8_000)
        val b = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.HARD, seed = 1234L, budgetMs = 8_000)
        assertEquals(a, b)
    }
}
