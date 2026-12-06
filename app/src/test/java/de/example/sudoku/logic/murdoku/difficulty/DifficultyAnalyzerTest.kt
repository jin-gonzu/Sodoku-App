package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DifficultyAnalyzerTest {

    private fun metrics(
        totalSteps: Int = 10,
        multiStep: Int = 0,
        combinations: Int = 0,
        maxWeight: Int = 1,
        chain: Int = 2
    ) = DifficultyMetrics(
        totalSteps = totalSteps,
        directEliminations = totalSteps - multiStep,
        multiStepConclusions = multiStep,
        distinctRulesUsed = 2,
        distinctClueFamilies = 2,
        maxChainLength = chain,
        combinationCount = combinations,
        avgRemainingCandidates = 3.0,
        maxRuleWeight = maxWeight,
        culpritStepIndex = totalSteps - 1
    )

    @Test
    fun `wenige direkte Schritte sind EASY`() {
        assertEquals(Difficulty.EASY, DifficultyAnalyzer.classify(metrics(totalSteps = 10)))
    }

    @Test
    fun `lange Ketten und schwere Regeln sind VERY_HARD`() {
        val m = metrics(totalSteps = 120, multiStep = 40, combinations = 20, maxWeight = 3, chain = 30)
        assertEquals(Difficulty.VERY_HARD, DifficultyAnalyzer.classify(m))
    }

    @Test
    fun `fitPenalty ist 0 bei passender Klasse und wächst mit der Abweichung`() {
        val easy = metrics(totalSteps = 10)
        assertEquals(0, DifficultyAnalyzer.fitPenalty(easy, Difficulty.EASY))
        val hard = metrics(totalSteps = 120, multiStep = 40, combinations = 20, maxWeight = 3, chain = 30)
        assertTrue(DifficultyAnalyzer.fitPenalty(hard, Difficulty.EASY) > 0)
        assertEquals(0, DifficultyAnalyzer.fitPenalty(hard, Difficulty.VERY_HARD))
        assertTrue(
            DifficultyAnalyzer.fitPenalty(hard, Difficulty.MEDIUM) <
                DifficultyAnalyzer.fitPenalty(hard, Difficulty.EASY)
        )
    }
}
