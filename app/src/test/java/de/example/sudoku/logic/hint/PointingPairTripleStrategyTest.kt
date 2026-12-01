package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PointingPairTripleStrategyTest {

    private val strategy = PointingPairTripleStrategy()

    /** Brett: nur die genannten Zellen sind leer, Rest gefüllt. */
    private fun board(vararg empty: Int) =
        SudokuBoardState(List(81) { i -> if (i in empty) 0 else T.SOLUTION[i] })

    @Test
    fun `Kandidaten innerhalb eines Blocks in einer Zeile (Pointing Pair)`() {
        val b = board(0, 1, 5)
        // Die 8 in Block 0 nur in Zelle 0 und 1 (Zeile 1); Zelle 5 (Zeile 1,
        // außerhalb des Blocks) trägt ebenfalls die 8.
        val c = T.candidates(
            0 to T.mask(8),
            1 to T.mask(8),
            5 to T.mask(8)
        )

        val hints = strategy.findHints(b, c)

        assertEquals(1, hints.size)
        val h = hints.first()
        assertEquals(Technique.POINTING_PAIR_TRIPLE, h.technique)
        assertEquals(UnitType.BOX, h.unit?.type)
        assertEquals(UnitType.ROW, h.extraUnit?.type)
        assertEquals(8, h.numbers.first())
        assertEquals(listOf(Cell.of(0), Cell.of(1)), h.patternCells)
        assertEquals(setOf(5), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(8), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Kandidaten innerhalb eines Blocks in einer Spalte`() {
        val b = board(0, 9, 36)
        // Die 8 in Block 0 nur in Zelle 0 und 9 (Spalte 1); Zelle 36 (Spalte 1,
        // außerhalb des Blocks) trägt ebenfalls die 8.
        val c = T.candidates(
            0 to T.mask(8),
            9 to T.mask(8),
            36 to T.mask(8)
        )

        val hints = strategy.findHints(b, c)

        assertEquals(1, hints.size)
        val h = hints.first()
        assertEquals(UnitType.COLUMN, h.extraUnit?.type)
        assertEquals(listOf(Cell.of(0), Cell.of(9)), h.patternCells)
        assertEquals(setOf(36), h.eliminations.map { it.cell.index }.toSet())
    }

    @Test
    fun `Pointing Triple in einer Zeile`() {
        val b = board(0, 1, 2, 5)
        val c = T.candidates(
            0 to T.mask(8),
            1 to T.mask(8),
            2 to T.mask(8),
            5 to T.mask(8)
        )

        val hints = strategy.findHints(b, c)

        assertEquals(1, hints.size)
        assertEquals(3, hints.first().patternCells.size)
        assertEquals(setOf(5), hints.first().eliminations.map { it.cell.index }.toSet())
    }

    @Test
    fun `Verteilte Kandidaten erlauben keine Eliminierung`() {
        // 8-Positionen in Block 0: Zelle 0 (Zeile 1, Spalte 1) und Zelle 19
        // (Zeile 3, Spalte 2) – weder gleiche Zeile noch gleiche Spalte.
        val b = board(0, 19, 5)
        val c = T.candidates(
            0 to T.mask(8),
            19 to T.mask(8),
            5 to T.mask(8)
        )

        val hints = strategy.findHints(b, c)

        assertTrue("Verteilte Kandidaten dürfen keinen Pointing-Hinweis ergeben", hints.isEmpty())
    }

    @Test
    fun `Ohne Eliminierungsziel in der Zeile kein Hinweis`() {
        // Die 8 liegt zwar in einer Zeile im Block, aber außerhalb des Blocks
        // gibt es keinen weiteren 8-Kandidaten -> kein Erkenntnisgewinn.
        val b = board(0, 1)
        val c = T.candidates(
            0 to T.mask(8),
            1 to T.mask(8)
        )

        val hints = strategy.findHints(b, c)

        assertTrue(hints.isEmpty())
    }
}
