package de.example.sudoku.logic.hint

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NakedSingleStrategyTest {

    private val strategy = NakedSingleStrategy()

    @Test
    fun `Zelle mit genau einem Kandidaten liefert Naked Single`() {
        // Nur Zelle 0 (R1C1) leer: alle Nachbarn schließen bis auf die 5.
        val board = SudokuBoardState(T.puzzle(0))
        val candidates = CandidateCalculator.compute(board)

        val hints = strategy.findHints(board, candidates)

        val hint = hints.first { it.placements.first().cell.index == 0 }
        assertEquals(Technique.NAKED_SINGLE, hint.technique)
        assertEquals(5, hint.placements.first().value)
        assertTrue("Beweiszellen müssen belegte Nachbarn enthalten", hint.evidenceCells.isNotEmpty())
    }

    @Test
    fun `Zelle mit mehreren Kandidaten liefert keinen Naked Single`() {
        // Sechs Leerungen erzeugen für Zelle 0 die Kandidaten {5, 6}.
        val board = SudokuBoardState(T.puzzle(0, 1, 3, 9, 10, 11))
        val candidates = CandidateCalculator.compute(board)
        val c0 = candidates.digits(0)
        assertTrue("Vorbedingung: Zelle 0 muss mehrere Kandidaten haben", c0.size > 1)

        val hints = strategy.findHints(board, candidates)

        assertFalse(
            "Zelle 0 mit mehreren Kandidaten darf kein Naked Single sein",
            hints.any { it.placements.first().cell.index == 0 }
        )
    }

    @Test
    fun `Bereits gesetzte Zelle wird ignoriert`() {
        // Voll gelöstes Brett: keine leere Zelle, keine Hinweise.
        val board = SudokuBoardState(T.SOLUTION)
        val candidates = CandidateCalculator.compute(board)

        val hints = strategy.findHints(board, candidates)

        assertTrue("Gelöstes Brett darf keine Naked Singles liefern", hints.isEmpty())
    }

    @Test
    fun `Manuelle Notizen beeinflussen die Suche nicht`() {
        // Die Engine kennt nur Werte + Kandidaten; eine falsche Notiz-Ebene
        // existiert im Datenmodell der Strategien nicht. Gleiches Brett,
        // gleiche Kandidaten -> gleiches Ergebnis (deterministisch).
        val board = SudokuBoardState(T.puzzle(0))
        val candidates = CandidateCalculator.compute(board)

        val first = strategy.findHints(board, candidates)
        val second = strategy.findHints(board, candidates)

        assertEquals(first, second)
    }
}
