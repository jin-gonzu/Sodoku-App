package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.generator.MurdokuClueGen
import de.example.sudoku.logic.murdoku.generator.MurdokuRng
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue #60 – Mehrzellen-Objekte sind EINE Instanz:
 *  - Ein 2-Zellen-Bett (oder Tisch/Teppich) zählt als EIN Objekt; zwei Stühle
 *    nebeneinander sind ZWEI.
 *  - NEXT_TO_SAME_OBJECT_AS („neben demselben <Objekt> wie <Person>“) unterscheidet
 *    „am selben Tisch“ von „an zwei verschiedenen Tischen“ – über Instanz-Identität,
 *    nicht über den bloßen Zelltyp.
 *
 * Brett 4x4 (eine Region):
 *      0  1  2  3
 *      4  5  6  7
 *      8  9  10 11
 *      12 13 14 15
 */
class MurdokuSameObjectTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) { 0 }
    private val table = MurdokuObject.TABLE.ordinal + 1
    private val bed = MurdokuObject.BED.ordinal + 1
    private val chair = MurdokuObject.CHAIR.ordinal + 1

    // --- Instanz-Begriff ---

    @Test
    fun `2-Zellen-Bett ist EINE Instanz`() {
        // Bett auf Zellen 1 und 2 (horizontal)
        val objects = IntArray(cells).also { it[1] = bed; it[2] = bed }
        val instances = MurdokuInstances.instancesOf(objects, size, size, regions)
        assertEquals("beide Bett-Zellen gehören zur selben Instanz", instances[1], instances[2])
        assertTrue(instances[1] != 0)
    }

    @Test
    fun `zwei Stuehle nebeneinander sind ZWEI Instanzen`() {
        val objects = IntArray(cells).also { it[1] = chair; it[2] = chair }
        val instances = MurdokuInstances.instancesOf(objects, size, size, regions)
        assertNotEquals("Stühle bleiben getrennte Instanzen", instances[1], instances[2])
    }

    @Test
    fun `zwei getrennte Betten sind ZWEI Instanzen, ein 2x2-Tisch EINE`() {
        // Bett A: Zellen 1, 2; Bett B: Zellen 9, 10 (getrennt); Tisch: 4, 5, 8, 9? –
        // Tisch als 2x2-Block auf 4, 5, 8, 9 und Bett B auf 13, 14
        val objects = IntArray(cells).also {
            it[1] = bed; it[2] = bed
            it[4] = table; it[5] = table; it[8] = table; it[9] = table
            it[13] = bed; it[14] = bed
        }
        val instances = MurdokuInstances.instancesOf(objects, size, size, regions)
        assertEquals("2x2-Tisch ist eine Instanz", instances[4], instances[9])
        assertEquals(instances[4], instances[5])
        assertEquals(instances[4], instances[8])
        assertEquals("zweites Bett ist eine eigene Instanz", instances[13], instances[14])
        assertNotEquals("zwei getrennte Better sind getrennte Instanzen", instances[1], instances[13])
    }

    // --- NEXT_TO_SAME_OBJECT_AS: „neben demselben Objekt wie Person“ ---

    // Zwei 2-Zellen-Tische: Tisch I auf Zellen 0, 1; Tisch II auf Zellen 10, 11.
    // A (1) auf Zelle 4: neben Tisch I (Zelle 0). B (2) auf Zelle 5: neben Tisch I
    // (Zelle 1). B' auf Zelle 14: neben Tisch II (Zelle 10) – gleicher Typ, andere Instanz.
    private val twoTables = IntArray(cells).also {
        it[0] = table; it[1] = table
        it[10] = table; it[11] = table
    }

    @Test
    fun `holds wenn beide neben DEMSELBEN Tisch stehen`() {
        // A (1) auf 4 (neben Tisch-I-Zelle 0), B (2) auf 5 (neben Tisch-I-Zelle 1)
        val values = IntArray(cells) { 0 }.also { it[4] = 1; it[5] = 2; it[15] = 3 }
        val clue = MurdokuClue(2, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 1, value = table)
        assertTrue(MurdokuClueEval.holds(clue, values, size, regions, -1, twoTables))
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, twoTables))
    }

    @Test
    fun `verletzt wenn beide neben verschiedenen Tischen stehen`() {
        // B (2) auf 14: neben Tisch II (Zelle 10), A (1) auf 4: neben Tisch I –
        // gleicher TYP, andere INSTANZ.
        val values = IntArray(cells) { 0 }.also { it[4] = 1; it[14] = 2; it[15] = 3 }
        val clue = MurdokuClue(2, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 1, value = table)
        assertTrue(MurdokuClueEval.violated(clue, values, size, regions, -1, twoTables))
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, twoTables))
    }

    @Test
    fun `Bezugsperson unplatziert - nicht erfuellt und nicht verletzt`() {
        val values = IntArray(cells) { 0 }.also { it[4] = 2; it[15] = 3 }
        val clue = MurdokuClue(2, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 1, value = table)
        assertFalse(MurdokuClueEval.holds(clue, values, size, regions, -1, twoTables))
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, twoTables))
    }

    @Test
    fun `2-Zellen-Bett verbindet Personen an beiden Enden als selbe Instanz`() {
        // Bett auf 5, 6. A (1) auf 1 (neben Bett-Zelle 5), B (2) auf 10 (neben Bett-Zelle 6):
        // „am selben Bett“ – trotz verschiedener Bett-Zellen.
        val objects = IntArray(cells).also { it[5] = bed; it[6] = bed }
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[10] = 2; it[15] = 3 }
        val clue = MurdokuClue(2, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 1, value = bed)
        assertTrue(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
    }

    // --- Kandidatengenerierung ---

    @Test
    fun `Kandidaten nur bei gemeinsamer Instanz`() {
        // Lösung: A (1) auf 4, B (2) auf 5 (beide neben Tisch I), C (3) auf 15
        val solution = IntArray(cells) { 0 }.also { it[4] = 1; it[5] = 2; it[15] = 3 }
        val candidates = MurdokuClueGen.candidatesFor(
            2, solution, size, regions, victimPerson = 3, twoTables, MurdokuRng(1L)
        )
        // B neben demselben Tisch wie A: Kandidat existiert
        assertTrue(
            candidates.any {
                it.type == MurdokuClueType.NEXT_TO_SAME_OBJECT_AS &&
                    it.other == 1 && it.value == table
            }
        )
        // alle Kandidaten sind in der Lösung wahr
        assertTrue(candidates.all { MurdokuClueEval.holds(it, solution, size, regions, 15, twoTables) })
    }

    @Test
    fun `kein Kandidat bei verschiedenen Instanzen desselben Typs`() {
        // Lösung: A (1) auf 4 (neben Tisch I), B (2) auf 14 (neben Tisch II)
        val solution = IntArray(cells) { 0 }.also { it[4] = 1; it[14] = 2; it[15] = 3 }
        val candidates = MurdokuClueGen.candidatesFor(
            2, solution, size, regions, victimPerson = 3, twoTables, MurdokuRng(1L)
        )
        assertTrue(candidates.none { it.type == MurdokuClueType.NEXT_TO_SAME_OBJECT_AS })
    }
}
