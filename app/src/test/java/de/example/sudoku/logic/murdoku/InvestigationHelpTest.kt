package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.clues.EvalContext
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ermittlungshilfe beim Auswählen (WP26, Referenz GameScreen highlight/refMarks/
 * relatedCards + game/helpMarks.ts + clueRefs.ts).
 */
class InvestigationHelpTest {

    private val size = 4
    private val cells = size * size
    // Quadranten als Gebiete: 0 0 1 1 / 0 0 1 1 / 2 2 3 3 / 2 2 3 3
    private val regions = intArrayOf(0, 0, 1, 1, 0, 0, 1, 1, 2, 2, 3, 3, 2, 2, 3, 3)

    private fun ctx(
        objects: IntArray = IntArray(cells),
        attributes: IntArray = IntArray(size + 1),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ) = EvalContext(
        values = IntArray(cells), size = size, regions = regions, victimCell = -1,
        objects = objects, attributes = attributes, personCell = null,
        victimPerson = 0, features = features
    )

    private fun clue(type: MurdokuClueType, suspect: Int = 1, other: Int = 0, value: Int = 0, value2: Int = -1, other2: Int = 0) =
        MurdokuClue(suspect = suspect, type = type, other = other, value = value, value2 = value2, other2 = other2)

    // ------------------------------------------------------------- FULL (Assistent)

    @Test
    fun `FULL - Schnittmenge der strukturellen Kandidatenmengen`() {
        val clues = listOf(
            clue(MurdokuClueType.IN_ROW, value = 0),
            clue(MurdokuClueType.IN_COL, value = 0)
        )
        // Zeile 0 ∩ Spalte 0 = {0}
        assertEquals(setOf(0), InvestigationHelp.candidateHighlight(1, clues, ctx()))
    }

    @Test
    fun `FULL - relationale Clues ohne Kandidatenmenge werden uebersprungen`() {
        // nur SAME_AREA_AS (relational, fixedCandidateCells = null) -> kein Highlight
        val clues = listOf(clue(MurdokuClueType.SAME_AREA_AS, other = 2))
        assertNull(InvestigationHelp.candidateHighlight(1, clues, ctx()))
        // gemischt: IN_ROW 0 + SAME_AREA_AS -> nur die Zeile zaehlt
        val mixed = clues + clue(MurdokuClueType.IN_ROW, value = 0)
        assertEquals((0..3).toSet(), InvestigationHelp.candidateHighlight(1, mixed, ctx()))
    }

    @Test
    fun `FULL - Clues anderer Verdächtiger zaehlen nicht`() {
        val clues = listOf(clue(MurdokuClueType.IN_ROW, suspect = 2, value = 0))
        assertNull(InvestigationHelp.candidateHighlight(1, clues, ctx()))
    }

    // ------------------------------------------------------------- REDUCED (Kommissar)

    @Test
    fun `REDUCED - Zeile als eigene Area-Kontur, nicht negiert`() {
        val marks = InvestigationHelp.helpMarks(listOf(clue(MurdokuClueType.IN_ROW, value = 1)), 1, ctx())
        assertEquals(listOf(InvestigationHelp.AreaMark((4..7).toSet(), neg = false)), marks.areas)
        assertTrue(marks.ring.isEmpty())
    }

    @Test
    fun `REDUCED - negierte Clues markieren dieselbe Referenz in Rot`() {
        val marks = InvestigationHelp.helpMarks(
            listOf(
                clue(MurdokuClueType.NOT_IN_AREA, value = 2),
                clue(MurdokuClueType.NOT_ON_OBJECT, other = MurdokuObject.TABLE.ordinal + 1)
            ),
            1, ctx(objects = IntArray(cells).also { it[5] = MurdokuObject.TABLE.ordinal + 1 })
        )
        assertEquals(setOf(2), marks.redRooms)
        assertTrue(marks.rooms.isEmpty())
        assertEquals(setOf(5), marks.redRing)
        assertTrue(marks.ring.isEmpty())
    }

    @Test
    fun `REDUCED - Objekt-Clues ringeln alle Objekt-Zellen des Typs auch blockierte`() {
        val objects = IntArray(cells).also {
            it[0] = MurdokuObject.TABLE.ordinal + 1
            it[1] = MurdokuObject.TABLE.ordinal + 1   // 2-Zellen-Tisch = eine Instanz, zwei Zellen
            it[9] = MurdokuObject.CHAIR.ordinal + 1
        }
        val marks = InvestigationHelp.helpMarks(
            listOf(clue(MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = MurdokuObject.TABLE.ordinal + 1)),
            1, ctx(objects = objects)
        )
        assertEquals(setOf(0, 1), marks.ring)
    }

    @Test
    fun `REDUCED - sameRoomAsObject ringelt Objekt UND umrandet dessen Gebiet`() {
        val objects = IntArray(cells).also { it[6] = MurdokuObject.TABLE.ordinal + 1 } // Zelle 6 liegt in Gebiet 1
        val marks = InvestigationHelp.helpMarks(
            listOf(clue(MurdokuClueType.SAME_AREA_AS_OBJECT, other = MurdokuObject.TABLE.ordinal + 1)),
            1, ctx(objects = objects)
        )
        assertEquals(setOf(6), marks.ring)
        assertEquals(setOf(1), marks.rooms)
    }

    @Test
    fun `REDUCED - Fenster und Tueren leuchten auf`() {
        val marks = InvestigationHelp.helpMarks(
            listOf(
                clue(MurdokuClueType.NEAR_WINDOW),
                clue(MurdokuClueType.UNIQUE_NEAR_DOOR)
            ),
            1, ctx()
        )
        assertTrue(marks.windows)
        assertTrue(marks.doors)
        assertFalse(marks.redWindows)
    }

    @Test
    fun `REDUCED - NOT_OF wird entpackt und landet rot`() {
        val notOf = MurdokuClue(
            suspect = 1, type = MurdokuClueType.NOT_OF,
            alternatives = listOf(clue(MurdokuClueType.IN_AREA, value = 3))
        )
        val marks = InvestigationHelp.helpMarks(listOf(notOf), 1, ctx())
        assertEquals(setOf(3), marks.redRooms)
        assertTrue(marks.rooms.isEmpty())
    }

    @Test
    fun `REDUCED - relationale Clues markieren nichts`() {
        val marks = InvestigationHelp.helpMarks(listOf(clue(MurdokuClueType.NORTH_OF, other = 2)), 1, ctx())
        assertTrue(marks.isEmpty())
    }

    // ------------------------------------------------------------- related suspects

    @Test
    fun `related - namentliche Bezugsperson wird markiert, Selbst und Opfer nicht`() {
        val clues = listOf(
            clue(MurdokuClueType.SAME_AREA_AS, other = 2),
            clue(MurdokuClueType.NORTH_OF, other = 3)
        )
        assertEquals(setOf(2, 3), InvestigationHelp.relatedSuspects(clues, selfId = 1, size = 4, attributes = IntArray(5), victimPerson = 4))
        // Opfer als Bezug -> ausgeschlossen
        val withVictim = clues + clue(MurdokuClueType.NEXT_TO, other = 4)
        assertEquals(setOf(2, 3), InvestigationHelp.relatedSuspects(withVictim, 1, 4, IntArray(5), victimPerson = 4))
        // Selbst als Bezug -> ausgeschlossen
        val withSelf = clues + clue(MurdokuClueType.NEXT_TO, other = 1)
        assertEquals(setOf(2, 3), InvestigationHelp.relatedSuspects(withSelf, 1, 4, IntArray(5), victimPerson = 4))
    }

    @Test
    fun `related - erwaehntes Merkmal markiert alle Verdächtigen mit diesem Merkmal`() {
        // p3 traegt Bart (ATTR_BEARD = 1)
        val attributes = IntArray(5)
        attributes[2] = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 0)
        val clues = listOf(clue(MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1))
        assertEquals(setOf(3), InvestigationHelp.relatedSuspects(clues, 1, 4, attributes, victimPerson = 4))
    }

    @Test
    fun `related - ohne Referenzen leer`() {
        val clues = listOf(clue(MurdokuClueType.IN_ROW, value = 0))
        assertTrue(InvestigationHelp.relatedSuspects(clues, 1, 4, IntArray(5), victimPerson = 4).isEmpty())
    }
}
