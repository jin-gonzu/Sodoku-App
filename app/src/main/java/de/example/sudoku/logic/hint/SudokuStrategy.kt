package de.example.sudoku.logic.hint

/**
 * Einheitliches Interface für alle Sudoku-Strategien. Jede Strategie ist
 * unabhängig implementier- und testbar; neue Strategien erfordern keine
 * Änderung an bestehenden.
 *
 * Eine Strategie liefert nur strukturierte Ergebnisse ([SudokuHint]) – keine
 * Texte und keine UI-Informationen. Der [HintPresenter] erzeugt daraus die
 * vier Hinweisstufen.
 */
interface SudokuStrategy {

    val technique: Technique

    /** Schwierigkeitsgrad; Standard ist der der Technik. */
    val difficulty: Int get() = technique.difficulty

    /**
     * Sucht alle logischen Schritte dieser Strategie im aktuellen Zustand.
     * Das Board und die Kandidaten werden nicht verändert. Gibt nur Schritte
     * mit echtem Erkenntnisgewinn zurück (Platzierung oder mindestens eine
     * Eliminierung).
     */
    fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint>
}

/**
 * Zentrale, konfigurierbare Strategie-Liste. Die Reihenfolge definiert die
 * Priorität: einfachste logische Erkenntnis zuerst (siehe HintPrioritizer).
 */
object StrategyRegistry {

    /** Phase-1-Strategien plus übernommene Phase-2-Techniken der Alt-Engine. */
    val DEFAULT: List<SudokuStrategy> = listOf(
        NakedSingleStrategy(),
        HiddenSingleStrategy(),
        NakedPairStrategy(),
        PointingPairTripleStrategy(),
        BoxLineReductionStrategy(),
        HiddenPairStrategy(),
        NakedTripleStrategy(),
        HiddenTripleStrategy(),
        XWingStrategy(),
        NakedQuadStrategy(),
        HiddenQuadStrategy(),
        SwordfishStrategy(),
        XYWingStrategy()
    )

    /** Aktive Strategien in Prioritätsreihenfolge – zentral austauschbar. */
    @Volatile
    var strategies: List<SudokuStrategy> = DEFAULT
}
