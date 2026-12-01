package de.example.sudoku.logic.hint

import de.example.sudoku.logic.RuleChecker
import de.example.sudoku.model.KillerCage

/**
 * Priorisiert gefundene logische Schritte. Kriterien (in dieser Reihenfolge,
 * alle deterministisch ohne Zufall):
 * 1. Geringerer Schwierigkeitsgrad der Technik.
 * 2. Weniger betroffene Zellen (kleinerer, übersichtlicherer Schritt).
 * 3. Weniger Muster-Zellen.
 * 4. Stabile Reihenfolge über die Zell-Indizes (erste Stelle im Raster gewinnt).
 */
object HintPrioritizer {

    fun select(hints: List<SudokuHint>): SudokuHint? {
        if (hints.isEmpty()) return null
        return hints.minWithOrNull(
            compareBy(
                { it.difficulty },
                { it.affectedCells.size },
                { it.patternCells.size },
                { it.affectedCells.joinToString(",") { c -> c.index.toString() } },
                { it.numbers.joinToString(",") }
            )
        )
    }
}

/**
 * Ergebnis der Hinweissuche. Unterscheidet explizit die Situationen:
 * einfacher logischer Schritt, ausschließlich fortgeschrittene Schritte
 * (implizit über die Technik des Schritts), kein unterstützter Schritt,
 * Brett bereits gelöst, Brett widersprüchlich, Regelverstoß des Spielers.
 */
sealed interface HintResult {
    /** Es existiert ein logischer Schritt – aufbereitet in vier Stufen. */
    data class Step(val presentation: HintPresentation) : HintResult

    /** Der Spieler hat einen Regelverstoß im Brett erzeugt (Duplicate). */
    data class Mistake(val presentation: HintPresentation) : HintResult

    /** Brett vollständig und regelkonform gefüllt. */
    data object Solved : HintResult

    /** Brett enthält Regelverstöße – keine sinnvolle logische Analyse möglich. */
    data object Contradictory : HintResult

    /**
     * Kein unterstützter logischer Schritt gefunden. Es wird bewusst KEINE
     * Ziffer aus einer fertigen Lösung verraten – die Engine besitzt einen
     * solchen Beweis nicht.
     */
    data object NoStepFound : HintResult
}

/**
 * Sudoku Hint Engine: verarbeitet die Ergebnisse der Analyzer-Strategien,
 * priorisiert den besten nächsten Schritt und lässt den Presenter die vier
 * Hinweisstufen erzeugen. Deterministisch: identischer Brettzustand und
 * identische Strategiekonfiguration ergeben identische Hinweise.
 *
 * Die Hint Engine greift NIEMALS auf eine gespeicherte Gesamtlösung zurück.
 */
object HintEngine {

    /**
     * Analysiert den Brettzustand mit allen registrierten Strategien
     * (Analyzer-Schritt) und liefert alle gefundenen logischen Schritte.
     */
    fun analyze(
        values: List<Int>,
        cages: List<KillerCage> = emptyList(),
        eliminations: List<Int>? = null
    ): List<SudokuHint> {
        val board = SudokuBoardState(values, cages)
        val candidates = CandidateCalculator.compute(board, eliminations)
        return StrategyRegistry.strategies.flatMap { it.findHints(board, candidates) }
    }

    /**
     * Bestimmt den besten nächsten logischen Schritt inklusive vierstufiger
     * Aufbereitung.
     */
    fun nextStep(
        values: List<Int>,
        cages: List<KillerCage> = emptyList(),
        eliminations: List<Int>? = null
    ): HintResult {
        val conflicts = RuleChecker.conflicts(values, cages)
        val board = SudokuBoardState(values, cages)

        if (board.isSolved && conflicts.isEmpty()) return HintResult.Solved

        // Widersprüchliches Brett: Duplicate haben Vorrang vor jeder Strategie.
        if (conflicts.isNotEmpty()) {
            val filledConflicts = conflicts.filter { values[it] != 0 }
            if (filledConflicts.isNotEmpty()) {
                val cell = filledConflicts.min()
                val hint = SudokuHint(
                    technique = Technique.MISTAKE,
                    difficulty = Technique.MISTAKE.difficulty,
                    affectedCells = listOf(Cell.of(cell)),
                    evidenceCells = (conflicts + cell).sorted().map { Cell.of(it) },
                    placements = emptyList(),
                    eliminations = emptyList(),
                    patternCells = listOf(Cell.of(cell)),
                    numbers = listOf(values[cell])
                )
                return HintResult.Mistake(HintPresenter.present(hint))
            }
            return HintResult.Contradictory
        }

        val best = HintPrioritizer.select(analyze(values, cages, eliminations))
            ?: return HintResult.NoStepFound
        return HintResult.Step(HintPresenter.present(best))
    }

    /**
     * Eliminierungen eines Hinweises als Bitmasken-Overlay (Bit d-1 = Ziffer d),
     * kompatibel zum Eliminierungs-Overlay im GameState: Notiz-Hinweise
     * fortschreiten lassen, ohne Ziffern zu setzen.
     */
    fun eliminationOverlay(hint: SudokuHint): List<Int> {
        val overlay = IntArray(81)
        for (e in hint.eliminations) {
            overlay[e.cell.index] = overlay[e.cell.index] or (1 shl (e.candidate - 1))
        }
        return overlay.toList()
    }
}
