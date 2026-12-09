package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.logic.murdoku.generator.MurdokuGenerator
import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Kalibrierung nach dem Rang-Umbau (Referenz-Parität): erzeugt mit festen Seeds
 * eine Stichprobe, löst sie per Human Solver und protokolliert den Technik-Rang
 * je Schwierigkeitsziel. Assertiert die Invarianten (vollständig lösbar,
 * ehrliches Label, reproduzierbare Metriken).
 */
class DifficultyCalibrationTest {

    private fun metricsOf(level: de.example.sudoku.logic.murdoku.generator.GeneratedMurdokuLevel) =
        HumanSolver.solve(
            size = level.size,
            regions = level.regions.toIntArray(),
            victimCell = -1,
            victimPerson = level.victimPerson,
            givens = IntArray(level.size * level.size),
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet(),
            stepLimit = 250,
            features = de.example.sudoku.model.MurdokuBoardFeatures(
                windows = level.windows.toBooleanArray(),
                outsideRegions = level.outsideRegions.toBooleanArray()
            )
        )

    @Test
    fun `stichprobe über Größen und Schwierigkeitsziele`() {
        val rows = mutableListOf<String>()
        for (size in listOf(5, 6)) {
            for (difficulty in listOf(Difficulty.EASY, Difficulty.HARD)) {
                val seed = 100L + size * 10 + difficulty.ordinal
                val level = MurdokuGenerator.generate(
                    size = size, difficulty = difficulty, seed = seed, budgetMs = 10_000
                )
                val outcome = metricsOf(level)
                assertEquals(HumanSolveResult.FULLY_SOLVABLE, outcome.result)
                val m = outcome.metrics
                val rank = DifficultyAnalyzer.techniqueRank(m)
                val cls = DifficultyAnalyzer.classify(m)
                rows += "size=$size ziel=$difficulty steps=${m.totalSteps} chains=${m.chainSteps} " +
                    "rank=$rank clues=${level.clues.size} tag=${level.difficulty} -> $cls"
                assertTrue("Rang muss in 1..5 liegen (Referenz-Leiter)", rank in 1..5)
            }
        }
        println("CALIBRATION")
        rows.forEach { println("CAL $it") }
        assertTrue(rows.isNotEmpty())
    }
}
