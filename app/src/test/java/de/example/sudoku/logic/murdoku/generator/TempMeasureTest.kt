package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.rules.ClueFamily
import de.example.sudoku.model.Difficulty
import org.junit.Test

/** TEMPORAER: misst Generierungsgesundheit nach der Semantik-Umstellung. Nicht committen. */
class TempMeasureTest {

    private fun measure(size: Int, difficulty: Difficulty, seed: Long, budgetMs: Long, themeId: String? = null) {
        val attempts = mutableListOf<de.example.sudoku.logic.murdoku.validation.AttemptDiagnostics>()
        val start = System.currentTimeMillis()
        val level = runCatching {
            MurdokuGenerator.generate(
                size = size, difficulty = difficulty, seed = seed, budgetMs = budgetMs,
                themeId = themeId, onAttempt = { attempts.add(it) }
            )
        }
        val ms = System.currentTimeMillis() - start
        val accepted = attempts.count { it.accepted }
        val reasons = attempts.filter { !it.accepted }.groupingBy { it.rejectReason }.eachCount()
        println(
            "MEASURE size=$size diff=$difficulty seed=$seed theme=$themeId: " +
                (level.getOrNull()?.let { "OK clues=${it.clues.size}" } ?: "FEHLER") +
                " in ${ms}ms, Versuche=${attempts.size}, akzeptiert=$accepted, Gründe=$reasons"
        )
        level.getOrNull()?.let { lvl ->
            val counts = MurdokuClueGen.familyCounts(lvl.clues)
            println("  Familien: $counts")
        }
    }

    @Test
    fun messung() {
        measure(10, Difficulty.EASY, 124L, 60_000, "supermarkt")
        measure(10, Difficulty.EASY, 125L, 60_000, "supermarkt")
        measure(10, Difficulty.EASY, 123L, 60_000)
        measure(10, Difficulty.EASY, 124L, 60_000)
    }

    @Test
    fun bauernhof() {
        for (seed in listOf(5L, 6L, 7L, 8L)) {
            val level = runCatching {
                MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = seed, budgetMs = 10_000, themeId = "bauernhof")
            }.getOrNull() ?: continue
            val objs = level.objects.mapNotNull { if (it > 0) de.example.sudoku.model.MurdokuObject.entries.getOrElse(it - 1) { null } else null }.toSet()
            val animals = setOf(de.example.sudoku.model.MurdokuObject.PIG, de.example.sudoku.model.MurdokuObject.BEAR, de.example.sudoku.model.MurdokuObject.HORSE, de.example.sudoku.model.MurdokuObject.CAT)
            println("BAUERNHOF seed=$seed Tiere=${objs.any { it in animals }} Objekte=$objs")
            if (objs.any { it in animals }) break
        }
    }
}
