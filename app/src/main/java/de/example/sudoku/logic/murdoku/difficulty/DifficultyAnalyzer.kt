package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty

/**
 * Leitet die Schwierigkeitsklasse aus dem tatsächlichen Lösungsweg ab
 * (Konzept §7). Grundlage ist der Technik-Rang (siehe [DifficultyMetrics]):
 * Ehrliche Stufen wie im Referenzprojekt – ein Level wird nach der
 * anspruchsvollsten Technik benannt, die sein Lösungsweg zwingend braucht,
 * nicht nach einer Clue-Anzahl oder Score-Summe.
 *
 * Die Leiter ist auf DIESE Engine kalibriert (die Referenz hat andere Techniken
 * und deshalb andere Rang-Abstände): Direktdeduktion ist easy-typisch, die
 * versteckte Single/das Pointing macht ein Level medium, Naked Pair/Subset
 * (Kreuzreferenz mehrerer Personen) hard, die Mord-Regel (Täter-Identifikation
 * per Gebiets-Schluss vor dem Ende) very hard.
 */
internal object DifficultyAnalyzer {

    /** Ziel-Rang pro Schwierigkeitsklasse (Referenz: TARGET_RANK). */
    fun targetRankOf(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> 1
        Difficulty.MEDIUM -> 2
        Difficulty.HARD -> 3
        Difficulty.VERY_HARD -> 4
    }

    /** Ehrlicher Rang eines Lösungswegs (1–4, siehe [DifficultyMetrics]). */
    fun techniqueRank(m: DifficultyMetrics): Int =
        if (m.murderRuleEarly) 4 else m.maxTechniqueRank

    /** Ordnet die Metriken einer Schwierigkeitsklasse zu (ehrlich, rang-basiert). */
    fun classify(m: DifficultyMetrics): Difficulty = when (techniqueRank(m)) {
        2 -> Difficulty.MEDIUM
        3 -> Difficulty.HARD
        4 -> Difficulty.VERY_HARD
        else -> Difficulty.EASY
    }

    /**
     * Rohwert der Komplexität aus den Metriken (Diagnose/Kalibrierung, z. B.
     * DifficultyCalibrationTest). Kein Eingang in [classify] – der Rang ist die
     * Single Source of Truth für die Schwierigkeitsklasse.
     */
    fun complexityScore(m: DifficultyMetrics): Int =
        m.totalSteps +
            m.multiStepConclusions * 4 +
            m.combinationCount * 3 +
            m.maxRuleWeight * 8 +
            m.maxChainLength * 2

    /**
     * Abweichung der tatsächlichen Schwierigkeit von der gewünschten Klasse:
     * 0 = passt genau, jede Klassenstufe +1000. Wird im Generator-Score verwendet
     * (Konzept §12.3), damit Best-of-N gezielt auf den Ziel-Rang hinfiebern kann.
     */
    fun fitPenalty(m: DifficultyMetrics, target: Difficulty): Int =
        kotlin.math.abs(classify(m).ordinal - target.ordinal) * 1000
}