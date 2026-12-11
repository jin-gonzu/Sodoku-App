package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WP31: Gewinn-Dialog-Inhalt (Referenz ResultDialog) – Mörder, Opfer-Gebiet,
 * Tippzahl/Solo-Ehre.
 */
class MurdokuWinSummaryTest {

    private val size = 4
    private val cells = size * size
    // Quadranten: Opfer p4 auf 15 (Gebiet 3), p3 auf 10 (Gebiet 3) -> Mörder p3
    private val regions = intArrayOf(0, 0, 1, 1, 0, 0, 1, 1, 2, 2, 3, 3, 2, 2, 3, 3)

    @Test
    fun `winSummary - Mörder mit Opfer-Gebiet, Solo bei 0 Hinweisen`() {
        val values = IntArray(cells).also {
            it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4
        }
        val win = MurdokuRules.winSummary(values, size, regions, victimCell = 15, victimPerson = 4, hints = 0)
        assertEquals(3, win!!.murderer)
        assertEquals(3, win.victimRegion)
        assertTrue(win.solo)
    }

    @Test
    fun `winSummary - mit Hinweisen nicht solo`() {
        val values = IntArray(cells).also {
            it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4
        }
        val win = MurdokuRules.winSummary(values, size, regions, 15, 4, hints = 5)
        assertEquals(5, win!!.hints)
        assertFalse(win.solo)
    }

    @Test
    fun `winSummary - null wenn Mörder nicht eindeutig`() {
        // zwei Personen im Opfer-Gebiet -> culprit -1 -> null
        val values = IntArray(cells).also {
            it[10] = 3; it[11] = 2; it[15] = 4
        }
        assertNull(MurdokuRules.winSummary(values, size, regions, 15, 4, hints = 0))
    }
}
