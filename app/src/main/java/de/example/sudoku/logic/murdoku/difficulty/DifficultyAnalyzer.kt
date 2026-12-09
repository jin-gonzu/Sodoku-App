package de.example.sudoku.logic.murdoku.difficulty

import de.example.sudoku.model.Difficulty

/**
 * Leitet die Schwierigkeitsklasse aus dem tatsächlichen Lösungsweg ab
 * (Konzept §7). Grundlage ist der Technik-Rang (siehe [DifficultyMetrics]):
 * Ehrliche Stufen wie im Referenzprojekt – ein Level wird nach der
 * anspruchsvollsten Technik benannt, die sein Lösungsweg zwingend braucht.
 *
 * Die Leiter folgt EXAKT der Referenz (DeductionStep.ts difficultyOf):
 *   maxRank <= 1 -> easy (reine Direktdeduktion)
 *   maxRank <= 4 -> medium (auch Raum-/Gebiets-Schluss ist noch medium –
 *                   reine Forward-Logik ohne Trial-Plazierung)
 *   maxRank <= 6 -> hard (Mord-Ketten, Konvergenz-Fallanalyse, Widerspruch)
 *   sonst       -> expert (SAT-Suche – im Spieler-Weg unerreichbar)
 * Generator-Ziel-Ränge (Referenz Generator.ts TARGET_RANK):
 *   easy 1 / medium 4 / hard 5. Die lokale Klasse VERY_HARD ("expert") ist ein
 *   UI-Zusatz ohne Referenz-Generierungsziel und zielt auf den härtesten
 *   erreichbaren Rang (5) plus Hart-Komposition.
 */
internal object DifficultyAnalyzer {

    /** Ziel-Rang pro Schwierigkeitsklasse (Referenz: TARGET_RANK easy 1 / medium 4 / hard 5). */
    fun targetRankOf(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.EASY -> 1
        Difficulty.MEDIUM -> 4
        Difficulty.HARD -> 5
        Difficulty.VERY_HARD -> 5
    }

    /** Ehrlicher Rang eines Lösungswegs (Referenz: maxRank über alle Schritte). */
    fun techniqueRank(m: DifficultyMetrics): Int = m.maxTechniqueRank

    /** Referenz difficultyOf: ≤1 easy, ≤4 medium, ≤6 hard, sonst expert. */
    fun classify(m: DifficultyMetrics): Difficulty = when {
        techniqueRank(m) <= 1 -> Difficulty.EASY
        techniqueRank(m) <= 4 -> Difficulty.MEDIUM
        techniqueRank(m) <= 6 -> Difficulty.HARD
        else -> Difficulty.VERY_HARD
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
