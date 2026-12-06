package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Metriken aus dem tatsächlichen Lösungsweg (Konzept §7.1).
 * Werden vom Human Solver aus seinen protokollierten [DeductionStep]s abgeleitet –
 * nicht aus der Anzahl der Clues.
 */
internal data class DifficultyMetrics(
    /** Anzahl aller Deduction Steps. */
    val totalSteps: Int,
    /** Direkte Ausschlüsse (Regelgewicht 1). */
    val directEliminations: Int,
    /** Mehrstufige Schlussfolgerungen (Regelgewicht >= 2). */
    val multiStepConclusions: Int,
    /** Anzahl unterschiedlicher verwendeter Deduction Rules. */
    val distinctRulesUsed: Int,
    /** Anzahl unterschiedlicher Clue-Familien im Level. */
    val distinctClueFamilies: Int,
    /** Längste Kette aufeinanderfolgender ELIMINATE-Schritte. */
    val maxChainLength: Int,
    /** Schritte, die mehrere Hinweise kombinieren (> 1 referenzierter Clue). */
    val combinationCount: Int,
    /** Durchschnittlich verbleibende Kandidaten pro Schritt. */
    val avgRemainingCandidates: Double,
    /** Schwierigkeit der anspruchsvollsten verwendeten Regel. */
    val maxRuleWeight: Int,
    /** Index des Schritts, an dem der Täter eindeutig identifiziert wurde (-1 = nie). */
    val culpritStepIndex: Int
) {
    companion object {
        fun from(steps: List<DeductionStep>, finalState: DeductionState): DifficultyMetrics {
            val eliminations = steps.count { it.kind == DeductionKind.ELIMINATE }
            var chain = 0
            var maxChain = 0
            var remainingSum = 0L
            for (step in steps) {
                chain = if (step.kind == DeductionKind.ELIMINATE) chain + 1 else 0
                maxChain = maxOf(maxChain, chain)
                remainingSum += step.remainingCells.size
            }
            return DifficultyMetrics(
                totalSteps = steps.size,
                directEliminations = steps.count { it.kind == DeductionKind.ELIMINATE && it.difficultyWeight <= 1 },
                multiStepConclusions = steps.count { it.difficultyWeight >= 2 },
                distinctRulesUsed = steps.map { it.ruleId }.distinct().size,
                distinctClueFamilies = ClueFamilies.familyCounts(finalState.clues).keys.size,
                maxChainLength = maxChain,
                combinationCount = steps.count { it.referencedClues.size > 1 },
                avgRemainingCandidates = if (steps.isEmpty()) 0.0 else remainingSum.toDouble() / steps.size,
                maxRuleWeight = steps.maxOfOrNull { it.difficultyWeight } ?: 0,
                culpritStepIndex = steps.indexOfFirst { it.kind == DeductionKind.CULPRIT_IDENTIFIED }
            )
        }
    }
}
