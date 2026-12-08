package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rang-basierte Klassifikation (Referenz-Parität): Die Schwierigkeitsklasse
 * folgt allein dem Technik-Rang des Lösungswegs – nicht Clue-Anzahl oder
 * Score-Summen. Leiter (auf DIESE Engine kalibriert): Direktdeduktion = EASY,
 * versteckte Single/Pointing = MEDIUM, Naked Pair/Subset = HARD,
 * Mord-Regel vor dem Ende = VERY_HARD.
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
    fun `Rang 1-2 ist EASY, Rang 3 MEDIUM, Rang 4 HARD`() {
        assertEquals(Difficulty.EASY, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 1)))
        assertEquals(Difficulty.EASY, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 2)))
        assertEquals(Difficulty.MEDIUM, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 3)))
        assertEquals(Difficulty.HARD, DifficultyAnalyzer.classify(metrics(maxTechniqueRank = 4)))
    }

    @Test
    fun `Mord-Regel vor dem Ende ist VERY_HARD`() {
        val m = metrics(maxTechniqueRank = 2, murderRuleEarly = true)
        assertEquals(4, DifficultyAnalyzer.techniqueRank(m))
        assertEquals(Difficulty.VERY_HARD, DifficultyAnalyzer.classify(m))
    }

    @Test
    fun `Ziel-Ränge folgen der Klassenordnung`() {
        assertEquals(1, DifficultyAnalyzer.targetRankOf(Difficulty.EASY))
        assertEquals(3, DifficultyAnalyzer.targetRankOf(Difficulty.MEDIUM))
        assertEquals(4, DifficultyAnalyzer.targetRankOf(Difficulty.HARD))
        assertEquals(4, DifficultyAnalyzer.targetRankOf(Difficulty.VERY_HARD))
    }

    @Test
    fun `fitPenalty ist 0 bei passender Klasse und wächst pro Stufe um 1000`() {
        val easy = metrics(maxTechniqueRank = 1)
        assertEquals(0, DifficultyAnalyzer.fitPenalty(easy, Difficulty.EASY))
        val hard = metrics(maxTechniqueRank = 4)
        assertEquals(1000, DifficultyAnalyzer.fitPenalty(hard, Difficulty.MEDIUM))
        assertEquals(2000, DifficultyAnalyzer.fitPenalty(hard, Difficulty.EASY))
        assertTrue(DifficultyAnalyzer.fitPenalty(hard, Difficulty.EASY) > DifficultyAnalyzer.fitPenalty(hard, Difficulty.MEDIUM))
    }
}
