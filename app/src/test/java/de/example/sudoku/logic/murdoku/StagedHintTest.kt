package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StagedHintTest {

    private val size = 5
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
    private val victimCell = 23
    private val givens = IntArray(25).also { it[victimCell] = 5 }

    // p2..p5 platziert, p1 fehlt; freie Zeile 0, freie Spalte 0 -> PLACE auf Zelle 0
    private val values = IntArray(25).also { it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
    private val clues = listOf(MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0))

    private fun staged(stage: Int) = MurdokuHintEngine.nextStagedHint(
        values, size, regions, victimCell, givens, clues, IntArray(25), emptySet(), List(25) { 0 }, 0, attributes = IntArray(0), stage = stage
    )!!

    @Test
    fun `Stufe 1 nennt nur die betroffene Person`() {
        val h = staged(1)
        assertEquals(1, h.stage)
        assertEquals(1, h.person)
        assertTrue(h.clueIndices.isEmpty())
        assertTrue(h.cells.isEmpty())
        assertTrue(h.explanation.isEmpty())
        assertEquals("", h.ruleId)
    }

    @Test
    fun `Stufe 2 zeigt die kombinierten Clues`() {
        val h = staged(2)
        assertEquals(listOf(0), h.clueIndices)
        assertTrue(h.cells.isEmpty())
    }

    @Test
    fun `Stufe 3 liefert die Erklärung`() {
        val h = staged(3)
        assertTrue(h.explanation.isNotBlank())
    }

    @Test
    fun `Stufe 4 zeigt die feste Zelle`() {
        val h = staged(4)
        assertEquals(setOf(0), h.cells)
    }

    @Test
    fun `Stufe 5 ist der vollständige Deduction Step`() {
        val h = staged(5)
        assertEquals("single_candidate", h.ruleId)
        assertEquals(1, h.difficultyWeight)
        assertTrue(h.explanation.isNotBlank())
        assertEquals(setOf(0), h.cells)
    }

    @Test
    fun `kein Schritt ergibt null`() {
        val full = IntArray(25).also { it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5 }
        val h = MurdokuHintEngine.nextStagedHint(
            full, size, regions, victimCell, givens, clues, IntArray(25), emptySet(), List(25) { 0 }, 0, attributes = IntArray(0), stage = 5
        )
        // Brett voll: höchstens Culprit, aber kein Brett-Schritt
        assertTrue(h == null || h.cells.isEmpty())
    }
}
