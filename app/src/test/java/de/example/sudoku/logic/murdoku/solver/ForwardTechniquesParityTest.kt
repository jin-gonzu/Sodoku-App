package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.ForcedCellRule
import de.example.sudoku.logic.murdoku.solver.rules.GroupUnitRule
import de.example.sudoku.logic.murdoku.solver.rules.HiddenSingleRowRule
import de.example.sudoku.logic.murdoku.solver.rules.RelationalRule
import de.example.sudoku.logic.murdoku.solver.rules.SameObjectRule
import de.example.sudoku.logic.murdoku.solver.rules.UniqueConstraintRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Referenz-Paritaet der Forward-Techniken (Batch A):
 *  - UniqueConstraintTechnique: "einzige Person"-Clues sperren ihre Zellmenge.
 *  - HiddenSingleTechnique: nur eine Person erreicht eine Zeile/Spalte -> ihr belongt sie.
 *  - ForcedCellTechnique: eine Zeile/Spalte mit einer offenen Zelle verbraucht die senkrechte.
 *  - RelationalTechnique: Bound-Propagation (Richtung, Offset, sameRoom, not-sameRoom).
 *  - SameObjectTechnique: Subjekt-Schnitt und Partner-Zwang.
 *  - NakedGroupTechnique: exhaustiv k=1..min(4, n-1) (GroupUnitRule).
 */
class ForwardTechniquesParityTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) { 0 }

    private fun engine(vararg rules: DeductionRule) = DeductionEngine(rules.toList())

    private fun state(
        values: IntArray,
        clues: List<MurdokuClue> = emptyList(),
        objects: IntArray = IntArray(cells),
        marks: List<Int> = emptyList(),
        victimCell: Int = -1,
        victimPerson: Int = 0
    ) = engine().initialState(
        size = size, regions = regions, victimCell = victimCell, givens = IntArray(cells),
        clues = clues, objects = objects, walkable = walkableCellsOf(objects.toList()).toSet(),
        values = values, marks = marks, victimPerson = victimPerson
    )

    @Test
    fun `uniqueConstraint sperrt die exklusive Zellmenge fuer alle anderen`() {
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(cells).also { it[2] = chair; it[6] = chair }
        val clue = MurdokuClue(1, MurdokuClueType.ALONE_ON_OBJECT, other = chair)
        val st = state(IntArray(cells), listOf(clue), objects)
        val step = engine(UniqueConstraintRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("unique_constraint", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(2, 6), step.eliminatedCells)
    }

    @Test
    fun `hiddenSingle beschraenkt die einzige erreichende Person auf die Zeile`() {
        // p1 platziert auf Zelle 0 (Zeile 0). p2 (Bit 1) und p4 (Bit 3) sind per
        // Markierung aus Zeile 1 (Zellen 4..7) ausgeschlossen -> nur p3 kann
        // Zeile 1 noch erreichen; alle p3-Kandidaten ausserhalb entfallen.
        val marks = (0 until cells).map { c ->
            if (c in 4..7) (1 shl 1) or (1 shl 3) else 0 // p2 und p4 ausschliessen
        }
        val values = IntArray(cells).also { it[0] = 1 }
        val st = state(values, marks = marks)
        val step = engine(HiddenSingleRowRule).nextStep(st, 0)
        assertNotNull("hidden_single_row muss feuern", step)
        assertEquals("hidden_single_row", step!!.ruleId)
        assertEquals(3, step.affectedPerson)
        // entfernt: alle p3-Kandidaten ausserhalb Zeile 1 (Spalte 0 durch p1 belegt)
        assertEquals(setOf(9, 10, 11, 13, 14, 15), step.eliminatedCells)
    }

    @Test
    fun `forcedCell verbraucht die senkrechte Linie der einzigen offenen Zelle`() {
        // p1@0, p2@5. Unbenutzte Zeile 2: durch Spalten 0/1 und Markierung bleibt
        // nur Zelle 10 offen -> Spalte 2 ist verbraucht: 14 faellt fuer p3/p4.
        val marks = (0 until cells).map { c ->
            if (c == 11) (1 shl 2) or (1 shl 3) else 0 // p3 und p4 aus Zelle 11
        }
        val values = IntArray(cells).also { it[0] = 1; it[5] = 2 }
        val st = state(values, marks = marks)
        val step = engine(ForcedCellRule).nextStep(st, 0)
        assertNotNull("forced_cell muss feuern", step)
        assertEquals("forced_cell", step!!.ruleId)
        assertEquals(3, step.affectedPerson)
        assertEquals(setOf(14), step.eliminatedCells)
    }

    @Test
    fun `relational sameRoom schneidet die Domänen gegenseitig zu`() {
        // Zwei Gebiete: 0 = Zellen 0..7, 1 = 8..15. p2 ist platziert (Zelle 1,
        // Gebiet 0) -> p1 (SAME_AREA_AS p2) verliert alle Gebiet-1-Zellen.
        val regions2 = IntArray(cells) { if (it < 8) 0 else 1 }
        val clue = MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 2)
        val values = IntArray(cells).also { it[1] = 2 }
        val st = DeductionEngine().initialState(
            size = size, regions = regions2, victimCell = -1, givens = IntArray(cells),
            clues = listOf(clue), objects = IntArray(cells), walkable = emptySet(),
            values = values, marks = emptyList()
        )
        val step = engine(RelationalRule).nextStep(st, 0)
        assertNotNull("relational (sameRoom) muss feuern", step)
        assertEquals("relational", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(8, 10, 11, 12, 14, 15), step.eliminatedCells)
    }

    @Test
    fun `relational Richtung schneidet Halbebenen beidseitig`() {
        // p1 ist suedlich von p2. p2 kann nur Zeilen 0/1 erreichen (Markierungen)
        // -> p1 verliert Zeile 0 (row <= min(0,1) = 0).
        val marks = (0 until cells).map { c -> if (c / size >= 2) (1 shl 1) else 0 } // p2 unten raus
        val clue = MurdokuClue(1, MurdokuClueType.SOUTH_OF, other = 2)
        val st = state(IntArray(cells), listOf(clue), marks = marks)
        val step = engine(RelationalRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("relational", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(0, 1, 2, 3), step.eliminatedCells)
    }

    @Test
    fun `relational Offset beschraenkt auf erlaubte Zeilen`() {
        // p1 steht exakt 2 Zeilen unter p2 (EXACT_ROW_OFFSET value=+2).
        // p2 erreicht nur Zeilen 0/1 -> p1 nur Zeilen 2/3.
        val marks = (0 until cells).map { c -> if (c / size >= 2) (1 shl 1) else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.EXACT_ROW_OFFSET, other = 2, value = 2)
        val st = state(IntArray(cells), listOf(clue), marks = marks)
        val step = engine(RelationalRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("relational", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals((0..7).toSet(), step.eliminatedCells) // Zeilen 0/1 faellen
    }

    @Test
    fun `sameObject Partner-Zwang pinnt den einzigen moeglichen Mate`() {
        // Ein Stuhl auf Zelle 1; p1 (Subjekt) steht auf Zelle 2 daneben.
        // Gueltige Partner-Zelle ist nur 5 (andere Zeile UND andere Spalte).
        // Nur p2 kann der namentliche Mate sein -> p2 wird auf Zelle 5 gepinnt.
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(cells).also { it[1] = chair }
        val clue = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 2, value = chair)
        val values = IntArray(cells).also { it[2] = 1 }
        val st = state(values, listOf(clue), objects)
        val step = engine(SameObjectRule).nextStep(st, 0)
        assertNotNull("same_object (Partner-Zwang) muss feuern", step)
        assertEquals("same_object", step!!.ruleId)
        assertEquals(2, step.affectedPerson)
        assertEquals(setOf(4, 7, 8, 9, 11, 12, 13, 15), step.eliminatedCells)
    }

    @Test
    fun `nakedGroup k=1 haelt andere aus der besitzenden Zeile`() {
        // p2 ist per Markierung auf Zeile 1 beschraenkt, p3/p4 ebenfalls per
        // Markierung? Nein: k=1 heisst, EINE Person fuellt EINE Zeile. p2 nur
        // Zeile 1 erreichbar -> niemand sonst darf in Zeile 1 stehen.
        val marks = (0 until cells).map { c ->
            var m = 1 shl 0 // p1 ueberall ausschliessen (leere Domäne)
            if (c / size != 1) m = m or (1 shl 1) // p2 nur Zeile 1 erreichbar
            m
        }
        val st = state(IntArray(cells), marks = marks)
        val step = engine(GroupUnitRule).nextStep(st, 0)
        assertNotNull("group_unit (k=1) muss feuern", step)
        assertEquals("group_unit", step!!.ruleId)
        assertEquals(3, step.affectedPerson)
        assertEquals(setOf(4, 5, 6, 7), step.eliminatedCells)
    }
}
