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
                setOf(4, 5, 8)       // Person 4: Zeilen 1-2 (kein k=1-Spezialfall)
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

    // --- BoardClueRule (Referenz: BoardCountTechnique/EmptyRoomsTechnique) ------

    @Test
    fun `BoardClueRule schließt volles Objekt für andere aus`() {
        // „Genau 1 Person steht auf Objekt-Typ 1“ – Person 1 steht schon auf einer
        // Typ-1-Zelle (Zelle 0), also darf Person 2 (Kandidat Zelle 5, ebenfalls
        // Typ 1) dort nicht mehr stehen.
        val objects = IntArray(16).also { it[0] = 1; it[5] = 1 }
        val s = DeductionState(
            size = 4, regions = IntArray(16), victimCell = -1, victimPerson = 0,
            givens = IntArray(16),
            clues = listOf(MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = 1, value = 1, value2 = 1)),
            objects = objects, walkable = emptySet(),
            values = IntArray(16).also { it[0] = 1 },
            candidates = Array(5) { p ->
                when (p) {
                    2 -> mutableSetOf(5, 10)
                    3 -> mutableSetOf(6)
                    4 -> mutableSetOf(7)
                    else -> mutableSetOf()
                }
            },
            marks = emptyList()
        )
        val step = BoardClueRule.findStep(s, 0)
        assertEquals(2, step?.affectedPerson)
        assertEquals(setOf(5), step?.eliminatedCells)
    }

    @Test
    fun `BoardClueRule confinet den letzten möglichen Beleger eines leeren Gebiets`() {
        // „Genau 1 Gebiet ist leer“ (von 4). Person 1 belegt sicher Gebiet 0, die
        // Verdächtigen 2 und 3 decken Gebiete 1 und 2 ab, das Opfer (Person 4)
        // belegt nie allein – Gebiet 3 ist sicher leer. Gebiet 1 kann nur Person 2
        // erreichen, also steht Person 2 sicher dort.
        val regions = IntArray(16) { it / 4 }
        val s = DeductionState(
            size = 4, regions = regions, victimCell = -1, victimPerson = 4,
            givens = IntArray(16),
            clues = listOf(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1, value2 = 1)),
            objects = IntArray(16), walkable = emptySet(),
            values = IntArray(16).also { it[0] = 1 },
            candidates = Array(5) { p ->
                when (p) {
                    2 -> mutableSetOf(4, 9)
                    3 -> mutableSetOf(8, 9)
                    4 -> mutableSetOf(12, 13)
                    else -> mutableSetOf()
                }
            },
            marks = emptyList()
        )
        val step = BoardClueRule.findStep(s, 0)
        assertEquals("Person 2 muss auf Gebiet 1 confined werden", 2, step?.affectedPerson)
        assertEquals(setOf(9), step?.eliminatedCells)
    }

    // --- RoomReasoningRule (Referenz: RoomReasoningTechnique, alone/alone-with) --

    @Test
    fun `RoomReasoningRule reserviert das sichere Gebiet eines Allein-Verdächtigen`() {
        // Person 1 („allein im Gebiet“) kann nur noch in Gebiet 0 – niemand sonst
        // darf dorthin, Person 2 verliert ihre Gebiet-0-Kandidaten.
        val regions = IntArray(16) { if (it < 4) 0 else 1 }
        val s = DeductionState(
            size = 4, regions = regions, victimCell = -1, victimPerson = 0,
            givens = IntArray(16),
            clues = listOf(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA)),
            objects = IntArray(16), walkable = emptySet(),
            values = IntArray(16),
            candidates = Array(5) { p ->
                when (p) {
                    1 -> mutableSetOf(0, 1)
                    2 -> mutableSetOf(0, 5)
                    3 -> mutableSetOf(6)
                    4 -> mutableSetOf(7)
                    else -> mutableSetOf()
                }
            },
            marks = emptyList()
        )
        val step = RoomReasoningRule.findStep(s, 0)
        assertEquals(2, step?.affectedPerson)
        assertEquals(setOf(0), step?.eliminatedCells)
    }

    @Test
    fun `RoomReasoningRule erlaubt dem Allein-mit-Partner den Zutritt`() {
        // Person 1 („allein mit Person 3“) sicher in Gebiet 0: nur Person 3 darf
        // bleiben, Person 2 scheidet aus; Person 3 wird NICHT ausgeschlossen.
        val regions = IntArray(16) { if (it < 4) 0 else 1 }
        val s = DeductionState(
            size = 4, regions = regions, victimCell = -1, victimPerson = 0,
            givens = IntArray(16),
            clues = listOf(MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA_WITH, other = 3)),
            objects = IntArray(16), walkable = emptySet(),
            values = IntArray(16),
            candidates = Array(5) { p ->
                when (p) {
                    1 -> mutableSetOf(0, 1)
                    2 -> mutableSetOf(0, 5)
                    3 -> mutableSetOf(2, 6)
                    4 -> mutableSetOf(3, 7)
                    else -> mutableSetOf()
                }
            },
            marks = emptyList()
        )
        val step = RoomReasoningRule.findStep(s, 0)
        // Person 2 (nicht Partner) fliegt aus Gebiet 0; Person 3 und 4 werden von
        // diesem Schritt nicht getroffen (4 ist Opfer-frei hier: victimPerson 0).
        assertEquals(2, step?.affectedPerson)
        assertEquals(setOf(0), step?.eliminatedCells)
    }
}
