package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet von Ecke/Wand (Referenz: Board.isWall/isCorner/isAtWall):
 * Eine Seite ist eine Wand, wenn sie das Brett verlaesst ODER in ein anderes
 * Gebiet fuehrt. Ecken/Waende sind damit raumbasiert, nicht brettbasiert —
 * innere Raum-Ecken zaehlen mit.
 */
class MurdokuGeometryTest {

    // 5x5: Region 1 = 3x3-Innenblock (Zeilen 1..3, Spalten 1..3), Rest Region 0.
    private val size = 5
    private val regions = IntArray(25) { 0 }.also {
        for (r in 1..3) for (c in 1..3) it[r * 5 + c] = 1
    }

    private fun cell(r: Int, c: Int) = r * size + c

    @Test
    fun `Brettecke ist Ecke und Wand`() {
        assertTrue(MurdokuGeometry.isCorner(cell(0, 0), size, size, regions))
        assertTrue(MurdokuGeometry.isAtWall(cell(0, 0), size, size, regions))
    }

    @Test
    fun `Innenzelle eines Raums ohne jede Wand ist weder Ecke noch Wand`() {
        // (2,2) mitten im 3x3-Raum: alle vier Nachbarn liegen im selben Raum.
        assertFalse(MurdokuGeometry.isCorner(cell(2, 2), size, size, regions))
        assertFalse(MurdokuGeometry.isAtWall(cell(2, 2), size, size, regions))
    }

    @Test
    fun `Innere Raum-Ecke zaehlt als Ecke`() {
        // (1,1): Norden (0,1) und Westen (1,0) liegen in Region 0 -> zwei
        // senkrechte Waende -> Ecke des Raums, obwohl mitten im Brett.
        assertTrue(MurdokuGeometry.isCorner(cell(1, 1), size, size, regions))
        assertTrue(MurdokuGeometry.isAtWall(cell(1, 1), size, size, regions))
    }

    @Test
    fun `Raumgrenze im Brettinneren ist Wand, aber keine Ecke`() {
        // (2,1): nur Westen (2,0) ist Wand; N/S/O bleiben im selben Raum.
        assertTrue(MurdokuGeometry.isAtWall(cell(2, 1), size, size, regions))
        assertFalse(MurdokuGeometry.isCorner(cell(2, 1), size, size, regions))
    }

    @Test
    fun `Ein-Zellen-Raum hat vier Waende und ist Ecke`() {
        val regs = regions.copyOf().also { it[cell(2, 4)] = 2 }
        // (2,4): O out of bounds, N (1,4) Region 0, S (3,4) Region 0, W (2,3) Region 1.
        assertTrue(MurdokuGeometry.isCorner(cell(2, 4), size, size, regs))
        assertTrue(MurdokuGeometry.isAtWall(cell(2, 4), size, size, regs))
    }

    @Test
    fun `Brettrand ohne Gebietsgrenze ist Wand, aber keine Ecke`() {
        // (2,0): Westen verlaesst das Brett, N/S/O liegen in Region 0.
        assertTrue(MurdokuGeometry.isAtWall(cell(2, 0), size, size, regions))
        assertFalse(MurdokuGeometry.isCorner(cell(2, 0), size, size, regions))
    }
}
