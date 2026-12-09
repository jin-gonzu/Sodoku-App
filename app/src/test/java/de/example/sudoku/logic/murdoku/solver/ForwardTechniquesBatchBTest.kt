package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.BoardClueRule
import de.example.sudoku.logic.murdoku.solver.rules.CrossCenterRule
import de.example.sudoku.logic.murdoku.solver.rules.InsideXorRule
import de.example.sudoku.logic.murdoku.solver.rules.RectangleRule
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Referenz-Paritaet Batch B: CrossCenter, Rectangle, InsideXor sowie die
 * fehlenden Brett-Clue-Teilregeln LINE COVER (BoardCountTechnique Fall 3)
 * und LINE PROJECTION (EmptyRoomsTechnique Teil C).
 */
class ForwardTechniquesBatchBTest {

    private val size = 4
    private val cells = size * size

    private fun engine(vararg rules: DeductionRule) = DeductionEngine(rules.toList())

    private fun state(
        regions: IntArray = IntArray(cells),
        clues: List<MurdokuClue> = emptyList(),
        objects: IntArray = IntArray(cells),
        marks: List<Int> = emptyList(),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ) = engine().initialState(
        size = size, regions = regions, victimCell = -1, givens = IntArray(cells),
        clues = clues, objects = objects, walkable = walkableCellsOf(objects.toList()).toSet(),
        values = IntArray(cells), marks = marks, features = features
    )

    @Test
    fun `crossCenter eliminiert die bewiesen leere Mittel-Zelle`() {
        // p1 nur auf den Diagonal-Zellen 5=(1,1) und 10=(2,2) – ihr Kreuz
        // schneidet sich in Zelle 6=(1,2), die fuer p1 selbst unmoeglich ist.
        val marks = (0 until cells).map { c ->
            if (c == 5 || c == 10) 0 else 1 shl 0 // p1 nur auf 5 und 10
        }
        val st = state(marks = marks)
        val step = engine(CrossCenterRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("cross_center", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(6), step.eliminatedCells)
    }

    @Test
    fun `rectangle eliminiert die immer blockierte Kreuzungs-Zelle`() {
        // p1 nur auf den Ecken 0=(0,0) und 15=(3,3): egal wo, die Zelle 3=(0,3)
        // teilt immer Zeile oder Spalte mit ihr – fuer andere unmoeglich.
        val marks = (0 until cells).map { c ->
            if (c == 0 || c == 15) 0 else 1 shl 0
        }
        val st = state(marks = marks)
        val step = engine(RectangleRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("rectangle", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(3), step.eliminatedCells)
    }

    @Test
    fun `insideXor zwingt die Gegenseite`() {
        // Gebiet 0 (Zellen 0..7) innen, Gebiet 1 (8..15) aussen.
        // p1 ist per Markierung auf innen festgelegt -> p2 (insideXor mit p1)
        // verliert alle Innen-Zellen.
        val regions = IntArray(cells) { if (it < 8) 0 else 1 }
        val features = MurdokuBoardFeatures(outsideRegions = booleanArrayOf(false, true))
        val marks = (0 until cells).map { c ->
            if (c >= 8) 1 shl 0 else 0 // p1 nur innen
        }
        val clue = MurdokuClue(1, MurdokuClueType.INSIDE_XOR, other = 2)
        val st = state(regions, listOf(clue), marks = marks, features = features)
        val step = engine(InsideXorRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("inside_xor", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals((0..7).toSet(), step.eliminatedCells)
    }

    @Test
    fun `boardCount LINE COVER streicht Nicht-Objekt-Zellen der Linien`() {
        // „Genau 1 Person steht auf einem Stuhl“ – Stuehle nur in Zeile 1
        // (Zellen 4, 5): Der Zeilen-Beleger steht auf einem Stuhl, alle
        // uebrigen Zeile-1-Zellen sind fuer jeden frei.
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(cells).also { it[4] = chair; it[5] = chair }
        val clue = MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = chair, value = 1)
        val st = state(objects = objects, clues = listOf(clue))
        val step = engine(BoardClueRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("board_clue", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(6, 7), step.eliminatedCells)
    }

    @Test
    fun `emptyRooms LINE PROJECTION streicht den Linien-Rest ausserhalb des Gebiets`() {
        // 4 Quadrant-Gebiete, genau 1 soll leer bleiben. Gebiet 3 ist fuer
        // niemanden erreichbar. Gebiet 1 (Zellen 2,3,6,7) kann nur in Zeile 1
        // (Zellen 6,7) belegt werden -> der Zeilen-Beleger steht im Gebiet 1,
        // Zellen 4,5 (Zeile 1, Gebiet 0) sind fuer alle leer.
        val regions = IntArray(cells) { (it / 4) / 2 * 2 + (it % 4) / 2 }
        val clue = MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1)
        // erlaubte Zellen je Person: p1 {4,5,6,7}, p2 {0,1,4,5}, p3 {8,9,12,13}, p4 {4,5,6,7}
        fun mask(c: Int): Int {
            val allowed = when {
                c == 4 || c == 5 -> setOf(1, 2, 4)
                c == 6 || c == 7 -> setOf(1, 4)
                c == 0 || c == 1 -> setOf(2)
                c == 8 || c == 9 || c == 12 || c == 13 -> setOf(3)
                else -> emptySet()
            }
            var m = 0
            for (p in 1..4) if (p !in allowed) m = m or (1 shl (p - 1))
            return m
        }
        val marks = (0 until cells).map { mask(it) }
        val st = state(regions, listOf(clue), marks = marks)
        val step = engine(BoardClueRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("board_clue", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(4, 5), step.eliminatedCells)
    }
}
