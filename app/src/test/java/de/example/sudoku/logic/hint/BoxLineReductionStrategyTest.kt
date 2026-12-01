package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoxLineReductionStrategyTest {

    private val strategy = BoxLineReductionStrategy()

    private fun board(vararg empty: Int) =
        SudokuBoardState(List(81) { i -> if (i in empty) 0 else T.SOLUTION[i] })

    @Test
    fun `Kandidaten beschraenken sich auf einen Block`() {
        // Zeile 1: Die 5 steht nur in Zelle 3 und 4 (beide in Block 2, Spalte 4-6).
        // Weitere 5-Kandidaten im selben Block: Zelle 12 (R2C4).
        val b = board(3, 4, 12)
        val c = T.candidates(
            3 to T.mask(5),
            4 to T.mask(5),
            12 to T.mask(5)
        )

        val hints = strategy.findHints(b, c)

        val h = hints.first { it.unit?.type == UnitType.ROW }
        assertEquals(Technique.BOX_LINE_REDUCTION, h.technique)
        assertEquals(UnitType.BOX, h.extraUnit?.type)
        assertEquals(5, h.numbers.first())
        assertEquals(listOf(Cell.of(3), Cell.of(4)), h.patternCells)
        assertEquals(setOf(12), h.eliminations.map { it.cell.index }.toSet())
        assertEquals(setOf(5), h.eliminations.map { it.candidate }.toSet())
    }

    @Test
    fun `Kandidaten ueber mehrere Bloecke verteilt ergeben keinen Hinweis`() {
        // Zeile 1: Die 5 in Zelle 3 (Block 2) und Zelle 8 (Block 3) – zwei
        // verschiedene Blöcke, keine Box-Line-Reduction möglich.
        val b = board(3, 8, 12)
        val c = T.candidates(
            3 to T.mask(5),
            8 to T.mask(5),
            12 to T.mask(5)
        )

        val hints = strategy.findHints(b, c)

        assertTrue("Über Blöcke verteilte Kandidaten ergeben keinen Hinweis", hints.isEmpty())
    }

    @Test
    fun `Nur ein Kandidat in der Zeile ist kein Box-Line-Muster`() {
        // Ein einzelner Kandidat wäre ein Hidden Single, keine Box-Line-Reduction.
        val b = board(3, 12)
        val c = T.candidates(
            3 to T.mask(5),
            12 to T.mask(5)
        )

        val hints = strategy.findHints(b, c)

        assertTrue(hints.isEmpty())
    }

    @Test
    fun `Spaltenvariante beschraenkt auf einen Block`() {
        // Spalte 1: Die 7 steht nur in Zelle 27 und 45 (beide in Block 4, Zeilen 4-6).
        // Zelle 28 liegt im selben Block, aber nicht in der Spalte.
        val b = board(27, 45, 28)
        val c = T.candidates(
            27 to T.mask(7),
            45 to T.mask(7),
            28 to T.mask(7)
        )

        val hints = strategy.findHints(b, c)

        val h = hints.first { it.unit?.type == UnitType.COLUMN }
        assertEquals(setOf(28), h.eliminations.map { it.cell.index }.toSet())
    }
}
