package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rang-basierte Klassifikation (Referenz-Parität): Die Schwierigkeitsklasse
 * folgt allein dem Technik-Rang des Lösungswegs – exakt wie die Referenz
 * difficultyOf: Rang ≤1 easy, ≤4 medium (auch Raum-Schluss), ≤6 hard
 * (Mord-Ketten/Fallanalyse), sonst expert. Ziel-Ränge wie TARGET_RANK:
 * easy 1 / medium 4 / hard 5.
 */
class DifficultyAnalyzerTest {

    private fun metrics(
        maxTechniqueRank: Int,
        chainSteps: Int = 0,
        murderRuleEarly: Boolean = false
    ) = DifficultyMetrics(
        totalSteps = 10,
        directEliminations = 10,
        multiStepConclusions = 0,
        distinctRulesUsed = 2,
        distinctClueFamilies = 2,
        maxChainLength = 2,
        combinationCount = 0,
        avgRemainingCandidates = 3.0,
        maxRuleWeight = maxTechniqueRank,
        culpritStepIndex = if (murderRuleEarly) 0 else 9,
        maxTechniqueRank = maxTechniqueRank,
        chainSteps = chainSteps,
        murderRuleEarly = murderRuleEarly
    )

    @Test
    fun `Referenz-Leiter difficultyOf - Rang 1 EASY, 2-4 MEDIUM, 5-6 HARD, ab 7 VERY_HARD`() {
        assertEquals(Difficulty.EASY, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 1)))
        assertEquals(Difficulty.MEDIUM, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 2)))
        assertEquals(Difficulty.MEDIUM, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 3)))
        assertEquals(Difficulty.MEDIUM, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 4)))
        assertEquals(Difficulty.HARD, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 5)))
        assertEquals(Difficulty.HARD, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 6)))
        assertEquals(Difficulty.VERY_HARD, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 7)))
    }

    @Test
    fun `techniqueRank folgt maxTechniqueRank - murderRuleEarly ist keine Rang-Erhoehung`() {
        val m = metrics(maxTechniqueRank = 2, murderRuleEarly = true)
        assertEquals(2, DifficultyAnalyzer.techniqueRank(m))
        assertEquals(Difficulty.MEDIUM, DifficultyAnalyzer.classify(m))
    }

    @Test
    fun `Ziel-Ränge folgen der Referenz TARGET_RANK`() {
        assertEquals(1, DifficultyAnalyzer.targetRankOf(Difficulty.EASY))
        assertEquals(4, DifficultyAnalyzer.targetRankOf(Difficulty.MEDIUM))
        assertEquals(5, DifficultyAnalyzer.targetRankOf(Difficulty.HARD))
        assertEquals(5, DifficultyAnalyzer.targetRankOf(Difficulty.VERY_HARD))
    }

    @Test
    fun `fitPenalty ist 0 bei passender Klasse und wächst pro Stufe um 1000`() {
        val easy = metrics(maxTechniqueRank = 1)
        assertEquals(0, DifficultyAnalyzer.fitPenalty(easy, Difficulty.EASY))
        val medium = metrics(maxTechniqueRank = 4)
        assertEquals(1000, DifficultyAnalyzer.fitPenalty(medium, Difficulty.EASY))
        assertEquals(2000, DifficultyAnalyzer.fitPenalty(medium, Difficulty.EASY) * 2)
        val hard = metrics(maxTechniqueRank = 5)
        assertEquals(1000, DifficultyAnalyzer.fitPenalty(hard, Difficulty.MEDIUM))
        assertTrue(DifficultyAnalyzer.fitPenalty(hard, Difficulty.EASY) > DifficultyAnalyzer.fitPenalty(hard, Difficulty.MEDIUM))
    }
}
