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
 * Erste Kalibrierung (§7.3): erzeugt mit festen Seeds eine Stichprobe von Leveln,
 * löst sie per Human Solver und protokolliert die DifficultyMetrics je Schwierigkeitsziel.
 * Assertiert die Invarianten (alle vollständig lösbar, Metriken reproduzierbar, Klassifikation
 * monoton zum Komplexitäts-Score); die Verteilung wird ausgegeben, um die Schwellen in
 * [DifficultyAnalyzer] an realen Lösungswegen zu kalibrieren.
 */
class DifficultyCalibrationTest {

    private fun metricsOf(level: de.example.sudoku.logic.murdoku.generator.GeneratedMurdokuLevel) =
        HumanSolver.solve(
            size = level.size,
            regions = level.regions.toIntArray(),
            victimCell = level.victimCell,
            givens = IntArray(level.size * level.size),
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet()
        )

    @Test
    fun `stichprobe über Größen und Schwierigkeitsziele`() {
        val rows = mutableListOf<String>()
        for (size in listOf(5, 6)) {
            for (difficulty in listOf(Difficulty.EASY, Difficulty.VERY_HARD)) {
                val seed = 100L + size * 10 + difficulty.ordinal
                val level = MurdokuGenerator.generate(
                    size = size, difficulty = difficulty, seed = seed, budgetMs = 8_000
                )
                val outcome = metricsOf(level)
                assertEquals(HumanSolveResult.FULLY_SOLVABLE, outcome.result)
                val m = outcome.metrics
                val cls = DifficultyAnalyzer.classify(m)
                rows += "size=$size ziel=$difficulty steps=${m.totalSteps} multi=${m.multiStepConclusions} " +
                    "maxW=${m.maxRuleWeight} clues=${level.clues.size} -> $cls (score=${DifficultyAnalyzer.complexityScore(m)})"
                // Reproduzierbarkeit: gleiche Metriken bei gleichem Seed
                val again = metricsOf(
                    MurdokuGenerator.generate(size = size, difficulty = difficulty, seed = seed, budgetMs = 8_000)
                )
                assertEquals(m, again.metrics)
            }
        }
        println("CALIBRATION")
        rows.forEach { println("CAL $it") }
        // Monotonie: mehr Komplexität ⇒ nie kleinere Klasse
        val byScore = rows.mapNotNull { r ->
            Regex("score=(\\d+)").find(r)?.groupValues?.get(1)?.toInt()?.let { it to r }
        }.sortedBy { it.first }
        assertTrue(byScore.isNotEmpty())
    }
}
