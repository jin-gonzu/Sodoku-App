package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.model.Difficulty
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuGeneratorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun assertUnique(level: GeneratedMurdokuLevel) {
        val size = level.size
        val regions = level.regions.toIntArray()
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = level.victimCell,
            givens = IntArray(size * size),
            clues = level.clues,
            objects = IntArray(size * size)
        )
        val solutions = solver.findSolutions(2)
        assertTrue("Solver abgebrochen", !solver.aborted)
        assertEquals("Level muss genau eine Lösung haben", 1, solutions.size)
        assertEquals(
            "Lösung des Solvers muss der generierten Lösung entsprechen",
            level.solution,
            solutions[0].toList()
        )
        assertTrue(
            "Täter muss eindeutig feststehen",
            MurdokuRules.culprit(solutions[0], size, regions, level.victimCell) >= 0
        )
    }

    @Test
    fun `gleicher Seed erzeugt gleiches Level`() {
        val a = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 5_000)
        val b = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 5_000)
        assertEquals(a, b)
    }

    @Test
    fun `generiertes Level ist eindeutig lösbar mit Täter`() {
        for (size in listOf(5, 6, 7)) {
            for (difficulty in Difficulty.entries) {
                val level = MurdokuGenerator.generate(size = size, difficulty = difficulty, seed = 1000L + size, budgetMs = 10_000)
                assertEquals(size * size, level.solution.size)
                assertUnique(level)
            }
        }
    }

    @Test
    fun `alle Clues sind in der Lösung wahr`() {
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.MEDIUM, seed = 7L, budgetMs = 10_000)
        val solution = level.solution.toIntArray()
        val regions = level.regions.toIntArray()
        for (clue in level.clues) {
            assertTrue(
                "Clue $clue muss in der Lösung gelten",
                MurdokuClueEval.holds(clue, solution, level.size, regions, level.victimCell, IntArray(level.size * level.size))
            )
        }
    }

    @Test
    fun `Lösung ist eine Permutation und Opfer-Region hat genau einen Verdächtigen`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.HARD, seed = 99L, budgetMs = 10_000)
        val size = level.size
        val solution = level.solution.toIntArray()
        // Genau eine Person pro Zeile und pro Spalte, jede Person genau einmal platziert
        for (r in 0 until size) {
            assertEquals("Zeile $r", 1, (0 until size).count { solution[r * size + it] != 0 })
        }
        for (c in 0 until size) {
            assertEquals("Spalte $c", 1, (0 until size).count { solution[it * size + c] != 0 })
        }
        assertEquals((1..size).toSet(), solution.filter { it != 0 }.toSet())
        // Genau ein Verdächtiger im Opfer-Gebiet
        val victimRegion = level.regions[level.victimCell]
        val inRegion = (1..size).count { p ->
            p != level.victimPerson && level.regions[solution.indexOf(p)] == victimRegion
        }
        assertEquals(1, inRegion)
    }

    @Test
    fun `JSON-Roundtrip bleibt gleich`() {
        val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.VERY_HARD, seed = 5L, budgetMs = 10_000)
        val text = json.encodeToString(GeneratedMurdokuLevel.serializer(), level)
        val parsed = json.decodeFromString<GeneratedMurdokuLevel>(text)
        assertEquals(level, parsed)
    }

    @Test
    fun `Gebiete sind lückenlos und groß genug`() {
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.EASY, seed = 3L, budgetMs = 10_000)
        val regions = level.regions
        assertEquals(level.size * level.size, regions.size)
        assertEquals((0..regions.max()).toList(), regions.distinct().sorted())
        for ((_, count) in regions.groupingBy { it }.eachCount()) {
            assertTrue("Gebiet zu klein: $count Zellen", count >= 3)
        }
    }
}
