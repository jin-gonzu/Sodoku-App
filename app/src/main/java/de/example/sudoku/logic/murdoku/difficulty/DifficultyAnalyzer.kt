package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty

/**
 * Leitet die Schwierigkeitsklasse aus dem tatsächlichen Lösungsweg ab
 * (Konzept §7). Die Schwellen sind eine initiale Heuristik (§7.3 Kalibrierung):
 * sie werden später anhand vieler generierter Rätsel und Spielerfahrung kalibriert.
 *
 * Grundsatz (§7.3): Ein Rätsel mit 5 Hinweisen kann schwieriger sein als eines
 * mit 12 – die Clue-Anzahl allein ist kein Schwierigkeitsmerkmal.
 */
internal object DifficultyAnalyzer {

    /** Rohwert der Komplexität aus den Metriken. */
    fun complexityScore(m: DifficultyMetrics): Int =
        m.totalSteps +
            m.multiStepConclusions * 4 +
            m.combinationCount * 3 +
            m.maxRuleWeight * 8 +
            m.maxChainLength * 2

    /** Ordnet die Metriken einer Schwierigkeitsklasse zu (initiale Schwellen). */
    fun classify(m: DifficultyMetrics): Difficulty {
        return when (val c = complexityScore(m)) {
            in 0..39 -> Difficulty.EASY
            in 40..89 -> Difficulty.MEDIUM
            in 90..159 -> Difficulty.HARD
            else -> Difficulty.VERY_HARD
        }
    }

    /**
     * Abweichung der tatsächlichen Schwierigkeit von der gewünschten Klasse:
     * 0 = passt genau, jede Klassenstufe +1000. Wird im Generator-Score verwendet,
     * damit Lösbarkeit und Schwierigkeits-Fit stärker gewichtet werden als die
     * reine Clue-Anzahl (Konzept §12.3).
     */
    fun fitPenalty(m: DifficultyMetrics, target: Difficulty): Int =
        kotlin.math.abs(classify(m).ordinal - target.ordinal) * 1000
}
