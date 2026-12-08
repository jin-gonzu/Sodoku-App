package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Stufe eines gestuften Murdoku-Hinweises (Konzept §8.1):
 * 1 SUBTLE – betroffene Person/Gebiet/Familie,
 * 2 COMBINATION – relevante Clue-Kombination,
 * 3 EXPLANATION – erklärender Satz,
 * 4 CELLS – ausgeschlossene bzw. feste Zellen,
 * 5 FULL_STEP – vollständiger Deduction Step mit Regel-ID und Gewicht.
 */
enum class HintStage { SUBTLE, COMBINATION, EXPLANATION, CELLS, FULL_STEP }

/**
 * Ein gestufter Hinweis. Enthält nur Informationen aus dem [DeductionStep] –
 * nie aus der gespeicherten Lösung (Konzept §8.2).
 */
data class StagedHint(
    /** Stufe 1..5. */
    val stage: Int,
    /**
     * Identität des logischen Schritts (regelunabhängig von der Stufe, Issue #42):
     * Gleicher Schritt über alle Stufen hinweg – danach entscheidet requestHint,
     * ob ein Klick ein NEUER Hinweis ist oder nur die nächste Stufe desselben.
     */
    val stepKey: String,
    val ruleId: String,
    /** Betroffene Person (ab Stufe 1). */
    val person: Int,
    /** Indizes der referenzierten Clues in der Level-Clue-Liste (ab Stufe 2). */
    val clueIndices: List<Int>,
    /** Erklärung (ab Stufe 3). */
    val explanation: String,
    /** Betroffene Zellen: ELIMINATE → ausgeschlossene, PLACE → feste Zelle (ab Stufe 4). */
    val cells: Set<Int>,
    /** Schwierigkeitsgewicht der Regel (nur Stufe 5). */
    val difficultyWeight: Int
)

/** Baut aus einem DeductionStep die Stufe [stage] des Hinweises. */
internal object StagedHintBuilder {
    fun build(step: DeductionStep, stage: Int): StagedHint {
        val s = stage.coerceIn(1, 5)
        return StagedHint(
            stage = s,
            stepKey = stepKeyOf(step),
            ruleId = if (s >= 5) step.ruleId else "",
            person = step.affectedPerson,
            clueIndices = if (s >= 2) step.referencedClues else emptyList(),
            explanation = if (s >= 3) step.explanation else "",
            cells = if (s >= 4) (step.eliminatedCells + step.remainingCells) else emptySet(),
            difficultyWeight = if (s >= 5) step.difficultyWeight else 0
        )
    }

    /** Stabiler Schlüssel des Deduction-Schritts (unabhängig von der Hinweis-Stufe). */
    private fun stepKeyOf(step: DeductionStep): String = buildString {
        append(step.ruleId).append('|').append(step.kind).append('|')
        append(step.affectedPerson).append('|')
        append(step.eliminatedCells.sorted().joinToString(","))
    }
}
