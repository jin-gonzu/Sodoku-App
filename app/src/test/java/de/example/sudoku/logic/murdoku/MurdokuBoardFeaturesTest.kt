package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet der Brett-Feature-Clues (unaryClues/uniquenessClues/
 * relationalClues): inside/outside, nearWindow/nearDoor, uniqueInside/
 * uniqueOutside/uniqueNearWindow/uniqueNearDoor, insideXor.
 */
class MurdokuBoardFeaturesTest {

    private val size = 4
    private val cells = size * size
    // Region 0 (Zellen 0-7) = innen, Region 1 (Zellen 8-15) = draußen.
    private val regions = IntArray(cells) { if (it < 8) 0 else 1 }
    // Person 4 = Opfer (bewegliches Modell).
    private val victimPerson = 4

    // Fenster auf Zelle 1 und 5 (Region 0), Tür auf Zelle 8 (Region 1).
    private val windows = BooleanArray(cells) { it == 1 || it == 5 }
    private val doors = BooleanArray(cells) { it == 8 }
    private val features = MurdokuBoardFeatures(
        windows = windows,
        doors = doors,
        outsideRegions = booleanArrayOf(false, true)
    )

    // p1 (0, innen), p2 (5, innen am Fenster), Opfer p4 (9, draußen); p3 unplatziert.
    private val values = IntArray(cells) { 0 }.also { it[0] = 1; it[5] = 2; it[9] = 4 }

    private fun holds(clue: MurdokuClue, vals: IntArray = values) =
        MurdokuClueEval.holds(clue, vals, size, regions, -1, IntArray(cells), victimPerson = victimPerson, features = features)

    private fun violated(clue: MurdokuClue, vals: IntArray = values) =
        MurdokuClueEval.violated(clue, vals, size, regions, -1, IntArray(cells), victimPerson = victimPerson, features = features)

    private fun candidateCells(clue: MurdokuClue) =
        MurdokuClueEval.candidateCells(clue, values, size, regions, -1, IntArray(cells), victimPerson = victimPerson, features = features)

    @Test
    fun `INSIDE und OUTSIDE nach Außen-Flag`() {
        val inside = MurdokuClue(1, MurdokuClueType.INSIDE)
        assertTrue(holds(inside))          // p1 auf Zelle 0 (Region 0 = innen)
        assertFalse(violated(inside))
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.OUTSIDE)))

        // p4 (Opfer) steht draußen: OUTSIDE haelt fuer das Opfer.
        assertTrue(holds(MurdokuClue(4, MurdokuClueType.OUTSIDE)))
        // Kandidaten von OUTSIDE sind nur Außen-Zellen (ohne die vom Opfer belegte Zelle 9).
        assertEquals((8 until cells).filter { it != 9 }.toSet(), candidateCells(MurdokuClue(1, MurdokuClueType.OUTSIDE)))
    }

    @Test
    fun `UNIQUE_INSIDE zaehlt das Opfer mit`() {
        // p1 innen, p2 innen, Opfer draußen: p1 ist NICHT die einzige Person drinnen.
        val uniqueInside = MurdokuClue(1, MurdokuClueType.UNIQUE_INSIDE)
        assertFalse(holds(uniqueInside))
        assertTrue(violated(uniqueInside))

        // Ohne p2 drinnen: p1 ist die einzige Person drinnen (Opfer ist draußen).
        val vals = values.copyOf().also { it[5] = 0; it[8] = 2 }
        assertTrue(holds(uniqueInside, vals))
        assertFalse(violated(uniqueInside, vals))

        // Steht das OPFER drinnen, ist der Clue verletzt (Referenz: solution.entries inkl. Opfer).
        val valsVictimInside = values.copyOf().also { it[5] = 0; it[9] = 0; it[6] = 4 }
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.UNIQUE_INSIDE), valsVictimInside))
    }

    @Test
    fun `NEAR_WINDOW und UNIQUE_NEAR_WINDOW`() {
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.NEAR_WINDOW)))   // p2 auf Zelle 5 (Fenster)
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.NEAR_WINDOW)))

        // p2 ist die einzige Person am Fenster (p1 nicht, Opfer nicht).
        assertTrue(holds(MurdokuClue(2, MurdokuClueType.UNIQUE_NEAR_WINDOW)))
        // p1 (Zelle 0) ist nicht am Fenster -> unique verletzt.
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.UNIQUE_NEAR_WINDOW)))
        // steht p1 AUCH am Fenster, ist p2 nicht mehr einzig:
        val vals = values.copyOf().also { it[0] = 0; it[1] = 1 }
        assertTrue(violated(MurdokuClue(2, MurdokuClueType.UNIQUE_NEAR_WINDOW), vals))
    }

    @Test
    fun `NEAR_DOOR und UNIQUE_NEAR_DOOR`() {
        // Tür auf Zelle 8; Opfer p4 auf 9 ist nicht daran, p3 auf 8 waere es.
        val vals = values.copyOf().also { it[8] = 3; it[9] = 0; it[10] = 4 }
        assertTrue(
            MurdokuClueEval.holds(
                MurdokuClue(3, MurdokuClueType.NEAR_DOOR), vals, size, regions, -1, IntArray(cells),
                victimPerson = victimPerson, features = features
            )
        )
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.NEAR_DOOR)))
    }

    @Test
    fun `INSIDE_XOR haelt nur bei gemischten Seiten`() {
        val clue = MurdokuClue(1, MurdokuClueType.INSIDE_XOR, other = 2)
        // p1 innen, p2 innen -> verletzt.
        assertTrue(violated(clue))
        assertFalse(holds(clue))
        // p1 innen, p2 (5) bleibt innen, Opfer draußen -> XOR gegen das OPFER haelt.
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.INSIDE_XOR, other = 4)))
    }

    @Test
    fun `ohne Features ist nearWindow unerfuellbar und inside unbeschraenkt`() {
        val none = MurdokuBoardFeatures.NONE
        val emptyVals = IntArray(cells)
        // Referenz: cellsNearWindow() leer -> Kandidatenmenge leer.
        val candidates = MurdokuClueEval.candidateCells(
            MurdokuClue(1, MurdokuClueType.NEAR_WINDOW), emptyVals, size, regions, -1, IntArray(cells),
            victimPerson = victimPerson, features = none
        )
        assertTrue(candidates.isEmpty())
        // Kein Außen-Gebiet: INSIDE schraenkt nicht ein, OUTSIDE ist unerfuellbar.
        val inside = MurdokuClueEval.candidateCells(
            MurdokuClue(1, MurdokuClueType.INSIDE), emptyVals, size, regions, -1, IntArray(cells),
            victimPerson = victimPerson, features = none
        )
        assertEquals(cells, inside.size)
        val outside = MurdokuClueEval.candidateCells(
            MurdokuClue(1, MurdokuClueType.OUTSIDE), emptyVals, size, regions, -1, IntArray(cells),
            victimPerson = victimPerson, features = none
        )
        assertTrue(outside.isEmpty())
    }

    @Test
    fun `neue Clue-Typen serialisieren roundtrip-stabil`() {
        // „Hinten angefuegt“-Konvention: JSON-Roundtrip bleibt typstabil.
        val clue = MurdokuClue(2, MurdokuClueType.NEAR_WINDOW)
        val json = kotlinx.serialization.json.Json.encodeToString(MurdokuClue.serializer(), clue)
        val decoded = kotlinx.serialization.json.Json.decodeFromString<MurdokuClue>(json)
        assertEquals(clue, decoded)
        assertEquals(MurdokuClueType.NEAR_WINDOW, decoded.type)
    }
}
