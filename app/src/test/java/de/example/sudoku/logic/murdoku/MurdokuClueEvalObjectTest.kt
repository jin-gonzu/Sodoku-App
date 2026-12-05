package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuClueEvalObjectTest {

    private val size = 3
    private val cells = size * size
    private val carpet = MurdokuObject.CARPET.ordinal + 1
    private val regions = IntArray(cells) { 0 }
    // Teppich auf Zelle 0 und 4
    private val objects = IntArray(cells) { i -> if (i == 0 || i == 4) carpet else 0 }

    private fun clue(type: MurdokuClueType) = MurdokuClue(suspect = 1, type = type, other = carpet)

    @Test
    fun `ALONE_ON_OBJECT holds wenn nur der Verdächtige auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertTrue(MurdokuClueEval.holds(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT holds schlägt fehl wenn eine andere Person auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1; it[4] = 2 }
        assertFalse(MurdokuClueEval.holds(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT holds schlägt fehl wenn der Verdächtige nicht auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 1 }
        assertFalse(MurdokuClueEval.holds(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT violated bei anderer Person auf dem Teppich`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1; it[4] = 2 }
        assertTrue(MurdokuClueEval.violated(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT violated wenn der Verdächtige nicht auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[1] = 1 }
        assertTrue(MurdokuClueEval.violated(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `ALONE_ON_OBJECT nicht verletzt wenn nur der Verdächtige auf dem Teppich steht`() {
        val values = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertFalse(MurdokuClueEval.violated(clue(MurdokuClueType.ALONE_ON_OBJECT), values, size, regions, -1, objects))
    }

    @Test
    fun `NOT_ON_OBJECT holds neben dem Teppich und violated auf dem Teppich`() {
        val neben = IntArray(cells) { 0 }.also { it[1] = 1 }
        val auf = IntArray(cells) { 0 }.also { it[0] = 1 }
        assertTrue(MurdokuClueEval.holds(clue(MurdokuClueType.NOT_ON_OBJECT), neben, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(clue(MurdokuClueType.NOT_ON_OBJECT), auf, size, regions, -1, objects))
        assertTrue(MurdokuClueEval.violated(clue(MurdokuClueType.NOT_ON_OBJECT), auf, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(clue(MurdokuClueType.NOT_ON_OBJECT), neben, size, regions, -1, objects))
    }
}
