package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NakedPairStrategyTest {

    private val strategy = NakedPairStrategy()

    /** Zeile 0: Zellen 0, 1 und 3 leer; restliches Brett gefüllt. */
    private fun rowBoard() = SudokuBoardState(
        List(81) { i -> if (i == 0 || i == 1 || i == 3) 0 else T.SOLUTION[i] }
    )

    @Test
    fun `Gueltiges Paar mit korrekter Eliminierung`() {
        val b = rowBoard()
        // Paar {2, 6} in Zelle 0 und 1; Zelle 3 trägt {2, 5, 6}.
        val c = T.candidates(
            0 to T.mask(2, 6),
            1 to T.mask(2, 6),
            3 to T.mask(2, 5, 6)
        )

        val hints = strategy.findHints(b, c)

        val h = hints.first { it.unit?.type == UnitType.ROW }
        assertEquals(Technique.NAKED_PAIR, h.technique)
        assertEquals(UnitType.ROW, h.unit?.type)
        assertEquals(setOf(2, 6), h.numbers.toSet())
        assertEquals(listOf(Cell.of(0), Cell.of(1)), h.patternCells)
        // Aus Zelle 3 werden genau 2 und 6 gestrichen.
        assertEquals(2, h.eliminations.size)
        assertEquals(setOf(3), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(2, 6), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Zwei Zellen mit unterschiedlichen Kandidaten sind kein Paar`() {
        val b = rowBoard()
        val c = T.candidates(
            0 to T.mask(2, 6),
            1 to T.mask(2, 5),
            3 to T.mask(2, 5, 6)
        )

        val hints = strategy.findHints(b, c)

        assertTrue("Unterschiedliche Kandidaten dürfen kein Paar bilden", hints.isEmpty())
    }

    @Test
    fun `Paar ohne moegliche Eliminierung liefert keinen Hinweis`() {
        val b = rowBoard()
        val c = T.candidates(
            0 to T.mask(2, 6),
            1 to T.mask(2, 6),
            3 to T.mask(1, 3, 5)
        )

        val hints = strategy.findHints(b, c)

        assertTrue("Ohne Eliminierungen gibt es keinen Erkenntnisgewinn", hints.isEmpty())
    }

    @Test
    fun `Paar mit korrekter Eliminierung veraendert das Brett nicht`() {
        val b = rowBoard()
        val valuesBefore = b.values.toList()
        strategy.findHints(b, T.candidates(0 to T.mask(2, 6), 1 to T.mask(2, 6), 3 to T.mask(2, 5, 6)))

        assertEquals("Strategien dürfen das Brett nicht verändern", valuesBefore, b.values)
    }
}
