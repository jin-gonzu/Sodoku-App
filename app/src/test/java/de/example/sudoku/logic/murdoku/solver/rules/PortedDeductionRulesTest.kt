package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Unit-Tests der portierten Referenz-Techniken: Gebiets-Zählung (RoomCountRule,
 * Referenz: boardCount/roomCapacity) und Naked Group über Zeilen/Spalten
 * (GroupUnitRule, Referenz: nakedGroupRows/Cols).
 *
 * candidates[0] ist unbenutzt (Person 0 existiert nicht), Personen sind 1..size.
 */
class PortedDeductionRulesTest {

    private fun state(
        size: Int,
        regions: IntArray,
        clues: List<MurdokuClue>,
        candidates: Array<Set<Int>>
    ): DeductionState {
        require(candidates.size == size + 1) { "candidates braucht size+1 Einträge" }
        return DeductionState(
            size = size,
            regions = regions,
            victimCell = -1,
            victimPerson = 0,
            givens = IntArray(size * size),
            clues = clues,
            objects = IntArray(size * size),
            walkable = emptySet(),
            values = IntArray(size * size),
            candidates = candidates.map { it.toMutableSet() }.toTypedArray(),
            marks = emptyList()
        )
    }

    @Test
    fun `RoomCountRule schließt gefülltes Gebiet für andere aus`() {
        // 4x4, Gebiet 0 = Zeile 0 (Zellen 0-3), genau 2 Personen.
        // Person 1 und 2 können NUR noch in Gebiet 0 ⇒ sie füllen es komplett –
        // Person 3 (Kandidat in Zelle 0 und Gebiet 1) scheidet in Gebiet 0 aus.
        val regions = IntArray(16) { if (it < 4) 0 else 1 }
        val s = state(
            size = 4, regions = regions,
            clues = listOf(MurdokuClue(3, MurdokuClueType.COUNT_IN_AREA, other = 0, value = 2, value2 = 2)),
            candidates = arrayOf(
                emptySet(),        // Person 0 (unbenutzt)
                setOf(0, 1),       // Person 1: nur Gebiet 0
                setOf(2, 3),       // Person 2: nur Gebiet 0
                setOf(0, 4, 5),    // Person 3: Zelle 0 in Gebiet 0, Rest Gebiet 1
                setOf(4, 5)        // Person 4: nur Gebiet 1
            )
        )
        val step = RoomCountRule.findStep(s, 0)
        assertEquals("Person 3 muss eliminiert werden", 3, step?.affectedPerson)
        assertEquals(setOf(0), step?.eliminatedCells)
    }

    @Test
    fun `RoomCountRule feuert nicht ohne confined Personen`() {
        // Niemand ist auf Gebiet 0 beschränkt ⇒ kein Schritt.
        val regions = IntArray(16) { if (it < 4) 0 else 1 }
        val s = state(
            size = 4, regions = regions,
            clues = listOf(MurdokuClue(3, MurdokuClueType.COUNT_IN_AREA, other = 0, value = 2, value2 = 2)),
            candidates = arrayOf(
                emptySet(),
                setOf(0, 4),   // Person 1: Gebiet 0 UND 1
                setOf(2, 6),   // Person 2: Gebiet 0 UND 1
                setOf(0, 5),
                setOf(4, 8)
            )
        )
        assertNull(RoomCountRule.findStep(s, 0))
    }

    @Test
    fun `GroupUnitRule schließt von 2 Personen belegte Zeilen für andere aus`() {
        // 4x4: Person 1 nur Zeilen 0-1, Person 2 nur Zeilen 0-1 ⇒ beide Zeilen sind
        // von ihnen belegt – Person 3 (Kandidat Zelle 0 in Zeile 0) scheidet dort aus.
        val s = state(
            size = 4, regions = IntArray(16),
            clues = emptyList(),
            candidates = arrayOf(
                emptySet(),
                setOf(0, 1, 4, 5),   // Person 1: Zeilen 0-1
                setOf(2, 3, 6, 7),   // Person 2: Zeilen 0-1
                setOf(0, 8, 9),      // Person 3: Zelle 0 (Zeile 0) + Zeile 2
                setOf(4, 5)          // Person 4: Zeile 1
            )
        )
        val step = GroupUnitRule.findStep(s, 0)
        assertEquals(3, step?.affectedPerson)
        assertEquals(setOf(0), step?.eliminatedCells)
    }

    @Test
    fun `GroupUnitRule feuert nicht mit weniger als 2 unplatzierten Personen`() {
        // Personen 1-3 sind platziert, nur Person 4 ist offen – keine Gruppe möglich.
        val s = DeductionState(
            size = 4,
            regions = IntArray(16),
            victimCell = -1,
            victimPerson = 0,
            givens = IntArray(16),
            clues = emptyList(),
            objects = IntArray(16),
            walkable = emptySet(),
            values = IntArray(16).also {
                it[0] = 1
                it[4] = 2
                it[8] = 3
            },
            candidates = Array(5) { p -> if (p == 4) mutableSetOf(5, 9, 13) else mutableSetOf() },
            marks = emptyList()
        )
        assertNull(GroupUnitRule.findStep(s, 0))
        assertNull(RoomCountRule.findStep(s, 0))
    }
}
