package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Semantik der globalen Brett-Clues (Referenz: countOnObject / emptyRooms):
 * holds (vollständige Belegung) und violated (definitiv verletzt bei
 * Teilbelegung) – dieselbe Prädikat-Schnittstelle wie jeder Verdächtigen-Clue.
 */
class BoardCluePredicatesTest {

    private fun ctx(values: IntArray, size: Int, regions: IntArray, objects: IntArray) =
        EvalContext(values, size, regions, size, size, size * size, objects, IntArray(0), null, 0)

    @Test
    fun `PERSONS_ON_OBJECT haelt bei exakter Zahl und ist bei Ueberzahlung verletzt`() {
        // 4x4: Person 1 steht auf Zelle 0 (Objekt-Typ 1), Zelle 5 hat auch Typ 1.
        val objects = IntArray(16).also { it[0] = 1; it[5] = 1 }
        val regions = IntArray(16)
        val clue = MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = 1, value = 1, value2 = 1)

        // vollständig: genau Person 1 auf Typ 1 -> holds
        val full = IntArray(16).also { it[0] = 1; it[4] = 2; it[8] = 3; it[12] = 4 }
        assertTrue(BoardCluePredicates.PersonsOnObject.holds(clue, ctx(full, 4, regions, objects)))

        // vollständig, aber Person 2 steht auch auf Typ 1 (Zelle 5) -> holds nicht
        val twoOn = IntArray(16).also { it[0] = 1; it[5] = 2; it[8] = 3; it[12] = 4 }
        assertFalse(BoardCluePredicates.PersonsOnObject.holds(clue, ctx(twoOn, 4, regions, objects)))

        // Teilbelegung: schon 2 auf dem Objekt -> definitiv verletzt
        assertTrue(BoardCluePredicates.PersonsOnObject.violated(clue, ctx(twoOn, 4, regions, objects)))

        // Teilbelegung: 0 platziert, alle 4 unplatziert -> erreichbar, nicht verletzt
        val none = IntArray(16)
        assertFalse(BoardCluePredicates.PersonsOnObject.violated(clue, ctx(none, 4, regions, objects)))

        // Teilbelegung: Ziel 2, 3 platziert (keiner auf Typ 1) -> nicht mehr erreichbar
        val clue2 = MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = 1, value = 2, value2 = 2)
        val three = IntArray(16).also { it[4] = 2; it[8] = 3; it[12] = 4 }
        assertTrue(BoardCluePredicates.PersonsOnObject.violated(clue2, ctx(three, 4, regions, objects)))
    }

    @Test
    fun `PERSONS_ON_OBJECT zaehlt das fixe Opfer mit`() {
        // Referenz countOnObject zaehlt ALLE Solution-Eintraege inklusive Opfer.
        // Fix-Modell: Opfer liegt fest auf Zelle 5 (Objekt-Typ 1), kein Verdaechtiger dort.
        val objects = IntArray(16).also { it[5] = 1; it[0] = 2 }
        val regions = IntArray(16)
        val fixCtx = EvalContext(IntArray(16), 4, regions, 4, 4, 5, objects, IntArray(0), null, 0)
        val clue = MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = 1, value = 1, value2 = 1)
        assertTrue(BoardCluePredicates.PersonsOnObject.holds(clue, fixCtx))
        val clue2 = MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = 1, value = 2, value2 = 2)
        assertFalse(BoardCluePredicates.PersonsOnObject.holds(clue2, fixCtx))
    }

    @Test
    fun `EMPTY_AREAS haelt bei exakter Leer-Zahl und ist bei zu vielen Belegungen verletzt`() {
        // 4 Gebiete (Zellen-Blöcke à 4), genau 1 soll leer sein.
        val regions = IntArray(16) { it / 4 }
        val objects = IntArray(16)
        val clue = MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1, value2 = 1)

        // vollständig: Gebiet 3 leer (Person 4 teilt Gebiet 0) -> holds
        val full = IntArray(16).also { it[0] = 1; it[4] = 2; it[8] = 3; it[1] = 4 }
        assertTrue(BoardCluePredicates.EmptyAreas.holds(clue, ctx(full, 4, regions, objects)))

        // vollständig: alle 4 Gebiete belegt -> holds nicht
        val none = IntArray(16).also { it[1] = 1; it[5] = 2; it[9] = 3; it[13] = 4 }
        assertFalse(BoardCluePredicates.EmptyAreas.holds(clue, ctx(none, 4, regions, objects)))

        // Teilbelegung: schon 3 Gebiete sicher belegt (4 - 1 erlaubt) -> nicht verletzt
        val three = IntArray(16).also { it[0] = 1; it[4] = 2; it[8] = 3 }
        assertFalse(BoardCluePredicates.EmptyAreas.violated(clue, ctx(three, 4, regions, objects)))

        // Teilbelegung: 4 Gebiete sicher belegt -> definitiv verletzt
        val four = IntArray(16).also { it[0] = 1; it[4] = 2; it[8] = 3; it[12] = 4 }
        assertTrue(BoardCluePredicates.EmptyAreas.violated(clue, ctx(four, 4, regions, objects)))
    }

    @Test
    fun `Brett-Clues haben keine Kandidatenzellen eines Verdächtigen`() {
        val clue = MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = 1, value = 1, value2 = 1)
        val ctx = ctx(IntArray(16), 4, IntArray(16), IntArray(16))
        assertTrue(BoardCluePredicates.PersonsOnObject.candidateCells(clue, ctx).isEmpty())
        assertTrue(
            BoardCluePredicates.EmptyAreas.candidateCells(
                MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 1, value2 = 1), ctx
            ).isEmpty()
        )
    }
}
