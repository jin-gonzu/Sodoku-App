package de.example.sudoku.logic.hint

import de.example.sudoku.logic.Grid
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

    /**
     * Der Spieler hat nirgendwo sichtbare Notizen eingetragen. Kandidaten-
     * basierte Hinweise sind dann nicht nachvollziehbar – zuerst sollen
     * Notizen stehen (Konzept: Notizen vor Hinweis).
     */
    data object NoNotes : HintResult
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
     *
     * @param visibleNotes sichtbare Notizen des Spielers (Auto-Notizebene im
     *        Auto-Modus, sonst die manuellen Notizen; 81 Mengen, eine pro Feld).
     *        Wenn gesetzt, basieren die Kandidaten der Analyse auf diesen
     *        sichtbaren Notizen (abgeglichen mit den regelbasierten Kandidaten).
     *        Wenn null, werden die Kandidaten rein aus den Regeln berechnet.
     */
    fun analyze(
        values: List<Int>,
        cages: List<KillerCage> = emptyList(),
        eliminations: List<Int>? = null,
        visibleNotes: List<Set<Int>>? = null
    ): List<SudokuHint> {
        val board = SudokuBoardState(values, cages)
        val candidates = candidatesFor(board, eliminations, visibleNotes)
        return StrategyRegistry.strategies.flatMap { it.findHints(board, candidates) }
    }

    /**
     * Bestimmt den besten nächsten logischen Schritt inklusive vierstufiger
     * Aufbereitung.
     *
     * @param visibleNotes siehe [analyze]. Zusätzlich gilt: Enthält ein Feld
     *        eine sichtbare Notiz, die laut Regeln nicht möglich ist, wird
     *        zuerst ein WRONG_NOTE-Hinweis geliefert („Falsche Notiz“). Sind
     *        gar keine Notizen vorhanden, wird [HintResult.NoNotes] geliefert.
     */
    fun nextStep(
        values: List<Int>,
        cages: List<KillerCage> = emptyList(),
        eliminations: List<Int>? = null,
        visibleNotes: List<Set<Int>>? = null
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

        if (visibleNotes != null) {
            // Falsche Notizen haben Vorrang vor jedem logischen Schritt.
            val wrongNotes = wrongNoteHints(board, visibleNotes)
            if (wrongNotes.isNotEmpty()) {
                val bestWrong = HintPrioritizer.select(wrongNotes)!!
                return HintResult.Step(HintPresenter.present(bestWrong))
            }
            // Ohne jegliche sichtbare Notiz zuerst Notizen verlangen.
            val hasAnyNotes = visibleNotes.withIndex().any { (i, n) ->
                n.isNotEmpty() && !board.isFilled(i)
            }
            if (!hasAnyNotes) return HintResult.NoNotes
        }

        val best = HintPrioritizer.select(analyze(values, cages, eliminations, visibleNotes))
            ?: return HintResult.NoStepFound
        return HintResult.Step(HintPresenter.present(best))
    }

    /**
     * Kandidatenkarte für die Analyse: ohne [visibleNotes] rein regelbasiert
     * (abzüglich des Eliminierungs-Overlays), sonst aus den sichtbaren Notizen
     * abgeglichen mit den regelbasierten Kandidaten (falsche Notizen bleiben
     * hier außen vor, sie werden separat als WRONG_NOTE gemeldet).
     */
    private fun candidatesFor(
        board: SudokuBoardState,
        eliminations: List<Int>?,
        visibleNotes: List<Set<Int>>?
    ): CandidateMap {
        if (visibleNotes == null) return CandidateCalculator.compute(board, eliminations)
        require(visibleNotes.size == 81) { "Sichtbare Notizen müssen 81 Felder haben" }
        val legal = RuleChecker.candidates(board.values, board.cages)
        val masks = IntArray(81)
        for (i in 0..80) {
            if (board.isFilled(i)) continue
            var m = 0
            for (d in visibleNotes[i]) {
                if (d in 1..9 && (legal[i] and (1 shl (d - 1))) != 0) m = m or (1 shl (d - 1))
            }
            masks[i] = m
        }
        return CandidateMap(masks)
    }

    /**
     * Findet sichtbare Notizen, die laut Sudoku-Regeln in ihrem Feld nicht
     * möglich sind (manuell falsch eingetragen oder „falsch gewordene“
     * Alt-Notiz). Pro falscher Notiz ein WRONG_NOTE-Hinweis; das Elimination-
     * Feld sorgt dafür, dass applyHint die Notiz beim Ausführen entfernt.
     */
    private fun wrongNoteHints(board: SudokuBoardState, visibleNotes: List<Set<Int>>): List<SudokuHint> {
        val legal = RuleChecker.candidates(board.values, board.cages)
        val hints = mutableListOf<SudokuHint>()
        for (i in 0..80) {
            if (board.isFilled(i)) continue
            for (d in visibleNotes[i].sorted()) {
                if (d !in 1..9 || (legal[i] and (1 shl (d - 1))) != 0) continue
                hints.add(
                    SudokuHint(
                        technique = Technique.WRONG_NOTE,
                        difficulty = Technique.WRONG_NOTE.difficulty,
                        affectedCells = listOf(Cell.of(i)),
                        evidenceCells = Grid.PEERS[i]
                            .filter { board.values[it] == d }
                            .map { Cell.of(it) },
                        placements = emptyList(),
                        eliminations = listOf(Elimination(Cell.of(i), d)),
                        patternCells = listOf(Cell.of(i)),
                        numbers = listOf(d)
                    )
                )
            }
        }
        return hints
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
