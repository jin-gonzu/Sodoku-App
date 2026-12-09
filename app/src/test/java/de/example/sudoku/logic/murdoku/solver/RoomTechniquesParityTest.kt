package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.MurderRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomAssignmentRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomCapacityRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomCoverageRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Referenz-Paritaet Batch C1: MurderTechnique (voll), RoomCoverage,
 * RoomCapacity, RoomAssignment.
 */
class RoomTechniquesParityTest {

    private val size = 4
    private val cells = size * size

    private fun engine(vararg rules: DeductionRule) = DeductionEngine(rules.toList())

    private fun state(
        regions: IntArray,
        clues: List<MurdokuClue> = emptyList(),
        marks: List<Int> = emptyList(),
        victimPerson: Int = 4,
        values: IntArray = IntArray(cells)
    ) = engine().initialState(
        size = size, regions = regions, victimCell = -1, givens = IntArray(cells),
        clues = clues, objects = IntArray(cells), walkable = emptySet(),
        values = values, marks = marks, victimPerson = victimPerson
    )

    // 4 Gebiete: Quadranten. Opfer = Person 4 (beweglich).
    private val quadrantRegions = IntArray(cells) { (it / 4) / 2 * 2 + (it % 4) / 2 }

    @Test
    fun `murderRule identifiziert den Taeter und raeumt das Gebiet`() {
        // Opfer (p4) per Markierung auf Gebiet 0 (Zellen 0,1,4,5) beschraenkt,
        // p1 ebenfalls -> p1 ist der Taeter: p2 verliert seine Gebiet-0-Zellen.
        val marks = (0 until cells).map { c ->
            var m = 0
            val q = quadrantRegions[c]
            if (q != 0) m = m or (1 shl 3) // Opfer nur Gebiet 0
            if (q != 0) m = m or (1 shl 0) // p1 nur Gebiet 0
            m
        }
        val st = state(quadrantRegions, marks = marks)
        val step = engine(MurderRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("murder_rule", step!!.ruleId)
        // erster betroffener anderer Verdächtiger: p2 (unplatziert, ohne sicheres Gebiet)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(0, 1, 4, 5), step.eliminatedCells)
    }

    @Test
    fun `murderRule schliesst Gebiete mit zwei sicheren Verdaechtigen fuer das Opfer aus`() {
        // p1 und p2 sicher in Gebiet 1 (Zellen 2,3,6,7) -> das Opfer kann nicht
        // dort stehen (sonst waere es mit ZWEIEN allein gewesen).
        val marks = (0 until cells).map { c ->
            var m = 0
            val q = quadrantRegions[c]
            if (q != 1) m = m or (1 shl 0) // p1 nur Gebiet 1
            if (q != 1) m = m or (1 shl 1) // p2 nur Gebiet 1
            m
        }
        val st = state(quadrantRegions, marks = marks)
        val step = engine(MurderRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("murder_rule", step!!.ruleId)
        assertEquals(4, step.affectedPerson)
        assertEquals(setOf(2, 3, 6, 7), step.eliminatedCells)
    }

    @Test
    fun `roomCoverage reserviert das sichere Gebiet eines Verdaechtigen`() {
        // Kein leeres Gebiet + 3 Verdaechtige + 3 Gebiete (Zeilen-Bloecke
        // 0-5/6-11/12-15): p1 sicher in Gebiet 0 -> p2 verliert Gebiet 0.
        val regions = IntArray(cells) { it / 6 }
        val marks = (0 until cells).map { c ->
            if (c >= 6) 1 shl 0 else 0 // p1 nur Gebiet 0
        }
        val clues = listOf(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 0))
        val st = state(regions, clues, marks)
        val step = engine(RoomCoverageRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("room_coverage", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals((0..5).toSet(), step.eliminatedCells)
    }

    @Test
    fun `roomCapacity sperrt ein volles Gebiet`() {
        // Gebiet 0 (2x2, Kapazitaet 2): p1 und das Opfer sicher dort -> voll;
        // p2 kann nicht mehr hinein.
        val marks = (0 until cells).map { c ->
            var m = 0
            if (quadrantRegions[c] != 0) m = m or (1 shl 0) or (1 shl 3) // p1+Opfer nur Gebiet 0
            m
        }
        val clues = listOf(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 4))
        val st = state(quadrantRegions, clues, marks)
        val step = engine(RoomCapacityRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("room_capacity", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(0, 1, 4, 5), step.eliminatedCells)
    }

    @Test
    fun `roomAssignment confinet den einzigen moeglichen Allein-Beleger`() {
        // Genau 1 leeres Gebiet (Gebiet 3 unerreichbar). Verdaechtige p1..p3,
        // 3 lebende Gebiete, surplus 0, niemand nie-allein -> Bijektion:
        // Gebiet 2 kann nur p3 erreichen -> p3 wird hinein geconfined.
        val marks = (0 until cells).map { c ->
            var m = 0
            val q = quadrantRegions[c]
            if (q == 3) m = m or (1 shl 0) or (1 shl 1) or (1 shl 2) or (1 shl 3)
            // p1 erreicht Gebiet 0+1, p2 Gebiet 0+1, p3 NUR Gebiet 2
            if (q == 2) m = m or (1 shl 0) or (1 shl 1)
            m
        }
        val clues = listOf(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1))
        val st = state(quadrantRegions, clues, marks)
        val step = engine(RoomAssignmentRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("room_assignment", step!!.ruleId)
        assertEquals(3, step.affectedPerson)
        assertEquals((0..7).toSet(), step.eliminatedCells)
    }
}
