package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty

/**
 * Leitet die Schwierigkeitsklasse aus dem tatsächlichen Lösungsweg ab
 * (Konzept §7). Grundlage ist der Technik-Rang (siehe [DifficultyMetrics]):
 * Ehrliche Stufen wie im Referenzprojekt – ein Level wird nach der
 * anspruchsvollsten Technik benannt, die sein Lösungsweg zwingend braucht.
 *
 * Die Leiter folgt der Referenz-Rangliste (TECHNIQUE_RANK), auf unsere Engine
 * übertragen: Direktdeduktion (Rang 1) und versteckte Single/Pointing (Rang 2)
 * sind easy-typisch, das Kreuzreferenzieren mehrerer Personen (Rang 3 –
 * Naked Pair/Subset/Group) macht ein Level medium, der Gebiets-/Brett-Schluss
 * (Rang 4 – Raum-Zählung, Brett-Clues, Alone-Reservierung) hard, und die
 * Mord-Regel (Täter per Gebiets-Schluss BEFORE allen Platzierungen) ist die
 * very-hard-Spitze (Referenz: murderRule Rang 5 = Beginn von hard).
 */
internal object DifficultyAnalyzer {

    /** Ziel-Rang pro Schwierigkeitsklasse (Referenz: TARGET_RANK easy 1 / medium 4 / hard 5). */
    fun targetRankOf(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> 1
        Difficulty.MEDIUM -> 3
        Difficulty.HARD -> 4
        Difficulty.VERY_HARD -> 4
    }

    /** Ehrlicher Rang eines Lösungswegs (1–4, siehe [DifficultyMetrics]). */
    fun techniqueRank(m: DifficultyMetrics): Int =
        if (m.murderRuleEarly) 4 else m.maxTechniqueRank

    /** Ordnet die Metriken einer Schwierigkeitsklasse zu (ehrlich, rang-basiert). */
    fun classify(m: DifficultyMetrics): Difficulty = when {
        m.murderRuleEarly -> Difficulty.VERY_HARD
        techniqueRank(m) >= 4 -> Difficulty.HARD
        techniqueRank(m) == 3 -> Difficulty.MEDIUM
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
