package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenSingleStrategyTest {

    private val strategy = HiddenSingleStrategy()

    /** Referenzbrett mit den Leerungen R1C1 (Zelle 0, Ziffer 5) und R5C1 (Zelle 36, Ziffer 4). */
    private fun board(): Pair<SudokuBoardState, CandidateMap> {
        val b = SudokuBoardState(T.puzzle(0, 36))
        return b to CandidateCalculator.compute(b)
    }

    @Test
    fun `Einzige moegliche Position in einer Zeile`() {
        val (b, c) = board()
        val hints = strategy.findHints(b, c)

        val rowHint = hints.first { it.unit?.type == UnitType.ROW && it.unit?.index == 0 }
        // In Zeile 1 ist die 5 nur noch in Zelle 0 (R1C1) möglich.
        assertEquals(5, rowHint.numbers.first())
        assertEquals(0, rowHint.placements.first().cell.index)
    }

    @Test
    fun `Einzige moegliche Position in einer Spalte`() {
        val (b, c) = board()
        val hints = strategy.findHints(b, c)

        val colHints = hints.filter { it.unit?.type == UnitType.COLUMN && it.unit?.index == 0 }
        // In Spalte 1 ist die 4 nur noch in Zelle 36 (R5C1) möglich.
        val digit4 = colHints.first { it.numbers.contains(4) }
        assertEquals(36, digit4.placements.first().cell.index)
    }

    @Test
    fun `Einzige moegliche Position in einem Block`() {
        val (b, c) = board()
        val hints = strategy.findHints(b, c)

        val boxHint = hints.first { it.unit?.type == UnitType.BOX && it.unit?.index == 0 }
        // In Block 1 (oben links) ist die 5 nur noch in Zelle 0 möglich.
        assertEquals(5, boxHint.numbers.first())
        assertEquals(0, boxHint.placements.first().cell.index)
    }

    @Test
    fun `Hinweise sind Platzierungen mit vollstaendiger Beweisstruktur`() {
        val (b, c) = board()
        val hints = strategy.findHints(b, c)

        assertTrue(hints.isNotEmpty())
        hints.forEach { h ->
            assertEquals(Technique.HIDDEN_SINGLE, h.technique)
            assertEquals(1, h.placements.size)
            assertTrue("Zielzelle muss leer sein", !b.isFilled(h.placements.first().cell.index))
            assertTrue("Beweiszellen (Einheit) muessen geliefert werden", h.evidenceCells.isNotEmpty())
        }
    }
}
