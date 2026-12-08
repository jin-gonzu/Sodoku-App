package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Metriken aus dem tatsächlichen Lösungsweg (Konzept §7.1).
 * Werden vom Human Solver aus seinen protokollierten [DeductionStep]s abgeleitet –
 * nicht aus der Anzahl der Clues.
 *
 * Technik-Rang (analog TECHNIQUE_RANK im Referenzprojekt): Jeder Lösungsweg braucht
 * einen Rang 1–4, der die anspruchsvollste Technik benennt, ohne die es NICHT weitergeht:
 *  - Rang 1: direkte Deduktion (einzige Kandidatenzelle, Clue-Ausschluss)
 *  - Rang 2: versteckte Single / Pointing (Zeilen-/Spalten-Querverweis)
 *  - Rang 3: Ketten-Techniken (Naked Pair / Naked Subset / Group Unit – mehrere
 *    Personen kreuzreferenzieren; im Referenzprojekt Rang 3)
 *  - Rang 4: Gebiets-/Brett-Schluss (Raum-Zählung, Brett-Clues, Alone-Reservierung;
 *    im Referenzprojekt Rang 4) – sowie die Mord-Regel, wenn der Täter vor der
 *    letzten Platzierung identifiziert werden muss (Referenz: murderRule Rang 5).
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
    val culpritStepIndex: Int,
    /** Anspruchsvollster Technik-Rang, den der Lösungsweg zwingend braucht (1–4). */
    val maxTechniqueRank: Int,
    /** Schritte mit Ketten-Techniken (Naked Pair/Subset) – Querverweis-Bonus für Hard. */
    val chainSteps: Int,
    /** Mord-Regel nötig: Täter identifiziert, bevor alle Verdächtigen platziert waren. */
    val murderRuleEarly: Boolean
) {
    companion object {

        /** Deduction Rules, die ein Kreuzreferenzieren MEHRERER Personen erfordern. */
        private val CHAIN_RULES = setOf("naked_pair", "subset")

        /**
         * Rang einer Regel für den Schwierigkeits-Rang: CULPRIT_IDENTIFIED ist die
         * Mord-Regel (Rang 4, nur zählend wenn sie vor der letzten Platzierung
         * greift – am Ende ist sie trivial), CONTRADICTION ist kein Fortschritt.
         */
        private fun rankOf(step: DeductionStep): Int = when {
            step.kind == DeductionKind.CULPRIT_IDENTIFIED -> 4
            step.kind == DeductionKind.CONTRADICTION -> 0
            else -> step.difficultyWeight
        }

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
            val lastPlaceIndex = steps.indexOfLast { it.kind == DeductionKind.PLACE }
            val culpritStepIndex = steps.indexOfFirst { it.kind == DeductionKind.CULPRIT_IDENTIFIED }
            val murderRuleEarly = culpritStepIndex in 0 until lastPlaceIndex
            // Rang nur über Fortschritts-Regeln (kein Widerspruch, kein CULPRIT am Ende):
            // die Mord-Regel wird über [murderRuleEarly] als Rang 4 eingebracht.
            val maxTechniqueRank = steps.maxOfOrNull { s ->
                if (s.kind == DeductionKind.CONTRADICTION || s.kind == DeductionKind.CULPRIT_IDENTIFIED) 0
                else s.difficultyWeight
            } ?: 0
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
                culpritStepIndex = culpritStepIndex,
                maxTechniqueRank = maxTechniqueRank,
                chainSteps = steps.count { it.ruleId in CHAIN_RULES },
                murderRuleEarly = murderRuleEarly
            )
        }
    }
}
