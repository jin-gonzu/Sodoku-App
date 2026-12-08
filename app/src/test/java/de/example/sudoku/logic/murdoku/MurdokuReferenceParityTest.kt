package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests der abgebauten Referenz-Abweichungen:
 *  - 8 Himmelsrichtungen (Diagonalen + Objekt-Richtungen 0..7)
 *  - Raum-Qualifier (any/same/other) auf Objekt-Clues
 *  - nearObjectAny mit voller Typmenge
 *  - Merkmals-Clues (directionFromAttr, roomAttribute, roomCompanion, aloneWith,
 *    roomExists) mit dem Referenz-usableTrait-Modell (Opfer-Looks versteckt)
 *
 * Brett 4x4: Zellen 0..15, Zeile = cell / 4, Spalte = cell % 4.
 * Gebiete: region = Zeile (0..3). Personen 1..4, Opfer = 4.
 */
class MurdokuReferenceParityTest {

    private val size = 4
    private val cells = size * size
    private val victim = 4
    private val regions = IntArray(cells) { it / size }
    private val emptyObjects = IntArray(cells)

    /** Merkmale: p1 = Mann, p2 = Mann mit Bart, p3 = Mann mit Bart, Opfer = Frau. */
    private val attrs = IntArray(size + 1).also {
        it[1] = MurdokuTraits.pack(male = true, beard = false, glasses = false, bald = false, hair = 0)
        it[2] = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 0)
        it[3] = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 0)
        it[4] = MurdokuTraits.pack(male = false, beard = false, glasses = false, bald = false, hair = 0)
    }

    /** Werte-Array aus (Person, Zelle)-Paaren. */
    private fun values(vararg placed: Pair<Int, Int>): IntArray =
        IntArray(cells).also { v -> for ((p, c) in placed) v[c] = p }

    private fun holds(clue: MurdokuClue, values: IntArray, objects: IntArray = emptyObjects) =
        MurdokuClueEval.holds(clue, values, size, regions, values.indexOf(victim), objects, victimPerson = victim, attributes = attrs)

    private fun violated(clue: MurdokuClue, values: IntArray, objects: IntArray = emptyObjects) =
        MurdokuClueEval.violated(clue, values, size, regions, values.indexOf(victim), objects, victimPerson = victim, attributes = attrs)

    // --- Merkmals-Modell ---------------------------------------------------

    @Test
    fun `Traits - pack und matches sind konsistent`() {
        val packed = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = MurdokuTraits.HAIR_RED)
        assertTrue(MurdokuTraits.matches(packed, MurdokuTraits.ATTR_GENDER, MurdokuTraits.GENDER_M))
        assertTrue(MurdokuTraits.matches(packed, MurdokuTraits.ATTR_BEARD, 1))
        assertFalse(MurdokuTraits.matches(packed, MurdokuTraits.ATTR_GLASSES, 1))
        assertTrue(MurdokuTraits.matches(packed, MurdokuTraits.ATTR_HAIR, MurdokuTraits.HAIR_RED))
        // Glatze schliesst Haarfarbe aus (Referenz: bald -> kein Haar-Merkmal)
        val bald = MurdokuTraits.pack(male = true, beard = false, glasses = false, bald = true, hair = MurdokuTraits.HAIR_RED)
        assertEquals(0, MurdokuTraits.hairOf(bald))
    }

    @Test
    fun `Trait-Clues ohne Merkmals-Daten sind weder erfuellt noch verletzt`() {
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, other2 = 1)
        val values = values(1 to 1, 2 to 2)
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, values.indexOf(victim), emptyObjects, victimPerson = victim))
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, values.indexOf(victim), emptyObjects, victimPerson = victim))
    }

    // --- DIRECTION_FROM_ATTR ----------------------------------------------

    @Test
    fun `DIRECTION_FROM_ATTR - Existenzform haelt bei einem Matcher in der Richtung`() {
        // p1 auf Zelle 1 (Zeile 0), p2 (Maenner) auf Zelle 5 (Zeile 1) -> p1 noerdlich von p2
        val values = values(1 to 1, 2 to 5, 3 to 9, 4 to 15)
        val some = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_ATTR, other = MurdokuTraits.ATTR_GENDER, value = MurdokuTraits.GENDER_M, value2 = 0, other2 = 0)
        val all = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_ATTR, other = MurdokuTraits.ATTR_GENDER, value = MurdokuTraits.GENDER_M, value2 = 0, other2 = 1)
        assertTrue(holds(some, values))
        assertTrue(holds(all, values)) // alle Matcher (p2, p3) sind suedlich? p3 auf 9 (Zeile 2)
    }

    @Test
    fun `DIRECTION_FROM_ATTR - Universalform verletzt, wenn EIN Matcher ausserhalb steht`() {
        // Matcher p2 (Zeile 1) und p3 (Zeile 2); p1 auf Zeile 0: alle Matcher sind suedlich von p2/p3? Nein:
        // p1 noerdlich von beiden -> 'noerdlich von jedem Mann' haelt; verdreht:
        val values = values(1 to 9, 2 to 5, 3 to 1, 4 to 15)
        val all = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_ATTR, other = MurdokuTraits.ATTR_GENDER, value = MurdokuTraits.GENDER_M, value2 = 0, other2 = 1)
        // p1 (Zeile 2): p2 (Zeile 1) ist noerdlich, p3 (Zeile 0) noerdlich -> 'noerdlich von jedem' haelt NICHT
        assertFalse(holds(all, values))
        assertTrue(violated(all, values))
    }

    // --- ROOM_ATTRIBUTE ----------------------------------------------------

    @Test
    fun `ROOM_ATTRIBUTE - none, some und all mit excludeSelf`() {
        // p1 (ohne Bart) auf Zelle 1, p2 (Bart) auf Zelle 3 – selbes Gebiet (Zeile 0)
        val values = values(1 to 1, 2 to 3, 3 to 9, 4 to 15)
        val none = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_GLASSES, value = 1, value2 = 0, other2 = 1)
        val some = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, other2 = 1)
        val all = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 2, other2 = 1)
        val allGlasses = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_GLASSES, value = 1, value2 = 2, other2 = 1)
        assertTrue(holds(none, values)) // niemand im Gebiet traegt Brille
        assertTrue(holds(some, values)) // p2 (Bart) im selben Gebiet
        assertTrue(holds(all, values)) // ALLE anderen im Gebiet (p2) tragen den Bart
        assertFalse(holds(allGlasses, values)) // niemand im Gebiet traegt Brille -> 'alle' falsch
        // 'none' definitiv verletzt, wenn ein Bart-Traeger im Gebiet steht
        val noneBeard = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 0, other2 = 1)
        assertTrue(violated(noneBeard, values))
    }

    // --- ROOM_COMPANION ----------------------------------------------------

    @Test
    fun `ROOM_COMPANION - allein mit genau n Bart-Traegern im Gebiet`() {
        // p1 auf Zeile 0 allein mit p2 (Bart): n = 1
        val values = values(1 to 1, 2 to 3, 3 to 9, 4 to 15)
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1)
        assertTrue(holds(clue, values))
        val wrongCount = MurdokuClue(1, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 2)
        assertFalse(holds(wrongCount, values))
    }

    // --- ALONE_WITH ----------------------------------------------------------

    @Test
    fun `ALONE_WITH - namentliche Person und Extras mit Merkmal im Gebiet`() {
        // p1 (Zeile 0) allein mit p2 und p3 (beide Bart): named = p2, extras = [p3]
        val values = values(1 to 1, 2 to 2, 3 to 3, 4 to 15)
        val clue = MurdokuClue(1, MurdokuClueType.ALONE_WITH, other = 2, other2 = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, value3 = 0)
        assertTrue(holds(clue, values))
        // mit Richtungs-Variante: p3 steht suedlich? p3 auf Zelle 3 (Zeile 0) – nicht suedlich -> verletzt
        val dirClue = MurdokuClue(1, MurdokuClueType.ALONE_WITH, other = 2, other2 = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, value3 = 3)
        assertFalse(holds(dirClue, values))
    }

    // --- ROOM_EXISTS ---------------------------------------------------------

    @Test
    fun `ROOM_EXISTS - jemand auf dem Objekt im Gebiet, Opfer zaehlt nie`() {
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(cells).also { it[3] = chair } // Stuhl auf p2-Zelle
        val values = values(1 to 1, 2 to 3, 3 to 9, 4 to 15)
        val anyone = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, other = 0, other2 = 0, value = 0, value2 = 0, value3 = chair)
        val named = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, other = 2, other2 = 0, value = 0, value2 = 0, value3 = chair)
        val withBeard = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, other = 0, other2 = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 0, value3 = chair)
        assertTrue(holds(anyone, values, objects))
        assertTrue(holds(named, values, objects))
        assertTrue(holds(withBeard, values, objects)) // p2 hat Bart
        // niemand im Gebiet des p3 (Zeile 2, allein) steht auf einem Stuhl
        val p3Clue = MurdokuClue(3, MurdokuClueType.ROOM_EXISTS, other = 0, other2 = 0, value = 0, value2 = 0, value3 = chair)
        assertTrue(violated(p3Clue, values, objects))
    }

    // --- 8 Richtungen (Personen) ----------------------------------------------

    @Test
    fun `Diagonalen - nordoestlich und suedwestlich wie die Referenz`() {
        // p1 auf 2 (Zeile 0, Spalte 2), p2 auf 5 (Zeile 1, Spalte 1): p1 ist noerdlich UND ostlich von p2 -> NE
        val values = values(1 to 2, 2 to 5, 3 to 9, 4 to 15)
        assertTrue(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NE_OF, other = 2), values, size, regions, values.indexOf(victim)))
        assertTrue(MurdokuClueEval.holds(MurdokuClue(2, MurdokuClueType.SW_OF, other = 1), values, size, regions, values.indexOf(victim)))
        assertFalse(MurdokuClueEval.holds(MurdokuClue(1, MurdokuClueType.NW_OF, other = 2), values, size, regions, values.indexOf(victim)))
    }

    // --- Raum-Qualifier auf Objekt-Clues ---------------------------------------

    @Test
    fun `Raum-Qualifier - same verlangt selbes Gebiet, other das andere`() {
        // Pflanze auf Zelle 0 (Zeile 0), Verdächtiger-Kandidat auf Zelle 4 (Zeile 1, Spalte 0)
        val objects = IntArray(cells).also { it[0] = MurdokuObject.PLANT.ordinal + 1 }
        val values = values(1 to 4, 4 to 15)
        val anyQual = MurdokuClue(1, MurdokuClueType.SAME_LINE_AS_OBJECT, other = MurdokuObject.PLANT.ordinal + 1, value = 1, other2 = 0)
        val sameQual = MurdokuClue(1, MurdokuClueType.SAME_LINE_AS_OBJECT, other = MurdokuObject.PLANT.ordinal + 1, value = 1, other2 = 1)
        val otherQual = MurdokuClue(1, MurdokuClueType.SAME_LINE_AS_OBJECT, other = MurdokuObject.PLANT.ordinal + 1, value = 1, other2 = 2)
        assertTrue(holds(anyQual, values, objects)) // gleiche Spalte 0
        assertFalse(holds(sameQual, values, objects)) // Pflanze in anderem Gebiet
        assertTrue(holds(otherQual, values, objects))
        // DIRECTION_FROM_OBJECT mit Qualifier: suedlich von der Pflanze – Zelle 4 ist suedlich (Zeile 1 > 0)
        val dirAny = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = MurdokuObject.PLANT.ordinal + 1, value = 2, other2 = 0)
        val dirSame = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = MurdokuObject.PLANT.ordinal + 1, value = 2, other2 = 1)
        assertTrue(holds(dirAny, values, objects))
        assertFalse(holds(dirSame, values, objects))
    }

    // --- nearObjectAny: volle Typmenge -----------------------------------------

    @Test
    fun `nearObjectAny - volle Typmenge und ihr Negat`() {
        // Pflanze auf 4, Stuhl auf 6; Verdächtiger auf 5 (neben beiden, selbes Gebiet)
        val plant = MurdokuObject.PLANT.ordinal + 1
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(cells).also { it[4] = plant; it[6] = chair }
        val values = values(1 to 5, 4 to 15)
        val any = MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, types = listOf(plant, chair))
        val notAny = MurdokuClue(1, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, types = listOf(plant, chair))
        assertTrue(holds(any, values, objects))
        assertFalse(holds(notAny, values, objects))
        // weit weg: neither noch neben
        val away = values(1 to 10, 4 to 15)
        assertFalse(holds(any, away, objects))
        assertTrue(holds(notAny, away, objects))
    }
}
