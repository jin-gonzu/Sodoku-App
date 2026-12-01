package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuClueEvalTest {

    // 5x5-Szenario: Person p steht in Zeile p-1, Spalte (p*2)%5
    // p1 -> (0,0)=0, p2 -> (1,2)=7, p3 -> (2,4)=14, p4 -> (3,1)=16, p5 -> (4,3)=23
    private val size = 5
    private val solution = IntArray(25).also {
        it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
    }
    private val victimCell = 23
    private val regions = IntArray(25) { 0 }.also {
        it[16] = 1  // p4 teilt das Gebiet mit dem Opfer (p5)
        it[23] = 1
    }

    private fun holds(clue: MurdokuClue) =
        MurdokuClueEval.holds(clue, solution, size, regions, victimCell)

    private fun violated(clue: MurdokuClue) =
        MurdokuClueEval.violated(clue, solution, size, regions, victimCell)

    @Test
    fun `IN_ROW und IN_COL`() {
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1)))
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0)))
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.IN_COL, value = 2)))
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.IN_COL, value = 0)))
    }

    @Test
    fun `Gebiets-Clues`() {
        // p4 (Zelle 16) und Opfer (Zelle 23) teilen Gebiet 1
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.SAME_AREA_AS, other = 5)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 5)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.DIFF_AREA_FROM, other = 5)))
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_AREA_OF_VICTIM)))
        assertFalse(holds(MurdokuClue(4, MurdokuClueType.NOT_AREA_OF_VICTIM)))
    }

    @Test
    fun `Nachbarschafts-Clues`() {
        // Opfer auf Zelle 23 = (4,3); Nachbarn: 18 (3,3), 22 (4,2)
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_VICTIM)))   // (0,0)
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_NEXT_TO_VICTIM)))
        // p2 auf (1,2)=7: Nachbar von (0,2)=2? p1 ist auf 0=(0,0) -> nicht benachbart
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO, other = 2)))
        // p1 (0,0) und Zelle 1 (0,1) wären benachbart, aber dort steht niemand;
        // p4 (3,1)=16 und p5 (4,3)=23 nicht benachbart
        assertFalse(holds(MurdokuClue(4, MurdokuClueType.NEXT_TO, other = 5)))
    }

    @Test
    fun `Zeile-Spalte-des-Opfers-Clues`() {
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_IN_ROW_OF_VICTIM)))  // Zeile 0 != 4
        assertFalse(holds(MurdokuClue(5, MurdokuClueType.NOT_IN_ROW_OF_VICTIM))) // Opfer selbst in Zeile 4
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_IN_COL_OF_VICTIM)))  // Spalte 0 != 3
    }

    @Test
    fun `Ecke und Rand`() {
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.CORNER)))   // (0,0)
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.EDGE)))
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.CORNER)))  // (1,2)
        assertFalse(holds(MurdokuClue(2, MurdokuClueType.EDGE)))
        assertTrue(holds(MurdokuClue(3, MurdokuClueType.EDGE)))     // (2,4) Rand, keine Ecke
    }

    @Test
    fun `NEXT_TO_OBJECT`() {
        // p1 auf Zelle 0 = (0,0); Zelle 1 = (0,1) ist benachbart, Zelle 7 = (1,2) nicht
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1)))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 7)))
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 7)))
        assertFalse(violated(MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1)))
    }

    @Test
    fun `violated bei Teilbelegung nur wenn Verdächtiger platziert`() {
        val empty = IntArray(25)
        // noch niemand platziert -> nichts verletzt
        assertFalse(MurdokuClueEval.violated(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0), empty, size, regions, victimCell))
        // p2 falsch platziert (Zeile 0 statt 1)
        val wrong = IntArray(25).also { it[3] = 2 }
        assertTrue(MurdokuClueEval.violated(MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1), wrong, size, regions, victimCell))
        // relationaler Clue mit unplatzierter Bezugsperson ist nicht verletzt
        val partial = IntArray(25).also { it[0] = 1 }
        assertFalse(MurdokuClueEval.violated(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 4), partial, size, regions, victimCell))
    }
}
