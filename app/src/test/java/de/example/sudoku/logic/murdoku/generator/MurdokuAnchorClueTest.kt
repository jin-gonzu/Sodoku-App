package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Issue #61 – Anker- und Universal-Clues:
 *  - NEXT_TO_OBJECT_AT: Verdächtiger steht neben dem KONKRETEN Objekt auf einer
 *    Zelle (Anker), nicht nur neben irgendeinem gleichartigen Objekt.
 *  - NEXT_TO_EVERY_OBJECT: Verdächtiger steht neben JEDER Instanz des Typs
 *    (Schnittmenge, nicht Vereinigung).
 * Der Generator bietet beide nur an, wenn der Objekttyp mehrfach im Level
 * vorkommt (sonst wären sie Duplikate der typbasierten Clues).
 *
 * Brett 3x3 (eine Region, „neben“ = orthogonal + gleiche Region):
 *      0 1 2
 *      3 4 5
 *      6 7 8
 * Pflanzen auf Zelle 1 und Zelle 7.
 */
class MurdokuAnchorClueTest {

    private val size = 3
    private val cells = size * size
    private val plant = MurdokuObject.PLANT.ordinal + 1
    private val regions = IntArray(cells) { 0 }
    private val objects = IntArray(cells) { i -> if (i == 1 || i == 7) plant else 0 }

    private val anchorAt1 = MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_AT, other = 1)
    private val everyPlant = MurdokuClue(1, MurdokuClueType.NEXT_TO_EVERY_OBJECT, other = plant)

    // --- Anker-Clue (NEXT_TO_OBJECT_AT) ---

    @Test
    fun `Anker - holds wenn der Verdaechtige neben dem konkreten Objekt steht`() {
        // A (1) auf Zelle 4: orthogonal neben der Pflanze auf Zelle 1
        val values = IntArray(cells) { 0 }.also { it[4] = 1; it[8] = 2; it[6] = 3 }
        assertTrue(MurdokuClueEval.holds(anchorAt1, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(anchorAt1, values, size, regions, -1, objects))
    }

    @Test
    fun `Anker - verletzt neben dem ANDEREN gleichartigen Objekt`() {
        // A (1) auf Zelle 6: neben der Pflanze auf Zelle 7, aber nicht neben der auf 1.
        // Typbasierter Clue (NEXT_TO_OBJECT) waere erfuellt, der Anker-Clue nicht.
        val values = IntArray(cells) { 0 }.also { it[6] = 1; it[8] = 2; it[2] = 3 }
        assertTrue(MurdokuClueEval.violated(anchorAt1, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(anchorAt1, values, size, regions, -1, objects))
        // Kontrolle: typbasiert ist dieselbe Platzierung erlaubt
        val typeBased = MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 1)
        assertTrue(MurdokuClueEval.holds(typeBased, values, size, regions, -1, objects))
    }

    @Test
    fun `Anker - unplatziert nicht definitiv verletzt`() {
        val values = IntArray(cells) { 0 }.also { it[8] = 2; it[6] = 3 }
        assertFalse(MurdokuClueEval.violated(anchorAt1, values, size, regions, -1, objects))
    }

    // --- Universal-Clue (NEXT_TO_EVERY_OBJECT) ---

    @Test
    fun `Universal - holds nur neben ALLEN Instanzen`() {
        // A (1) auf Zelle 4: orthogonal neben beiden Pflanzen (1 und 7)
        val values = IntArray(cells) { 0 }.also { it[4] = 1; it[8] = 2; it[2] = 3 }
        assertTrue(MurdokuClueEval.holds(everyPlant, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(everyPlant, values, size, regions, -1, objects))
    }

    @Test
    fun `Universal - verletzt neben nur EINER Instanz`() {
        // A (1) auf Zelle 6: neben Pflanze 7, aber nicht neben Pflanze 1
        val values = IntArray(cells) { 0 }.also { it[6] = 1; it[8] = 2; it[2] = 3 }
        assertTrue(MurdokuClueEval.violated(everyPlant, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.holds(everyPlant, values, size, regions, -1, objects))
    }

    @Test
    fun `Universal - ohne Instanzen nicht erfuellt und nicht verletzt`() {
        val emptyObjects = IntArray(cells)
        val values = IntArray(cells) { 0 }.also { it[4] = 1; it[8] = 2; it[2] = 3 }
        assertFalse(MurdokuClueEval.holds(everyPlant, values, size, regions, -1, emptyObjects))
        assertFalse(MurdokuClueEval.violated(everyPlant, values, size, regions, -1, emptyObjects))
    }

    // --- Kandidatengenerierung ---

    @Test
    fun `Kandidaten - Anker nur bei mehrfach vorkommendem Typ, Universal nur neben allen Instanzen`() {
        // A (1) auf Zelle 4 (neben beiden Pflanzen), B (2) Opfer-artig auf 8
        val solution = IntArray(cells) { 0 }.also { it[4] = 1; it[8] = 2; it[6] = 3 }
        val candidates = MurdokuClueGen.candidatesFor(
            1, solution, size, regions, victimPerson = 2, objects, MurdokuRng(1L)
        )
        val anchors = candidates.filter { it.type == MurdokuClueType.NEXT_TO_OBJECT_AT }
        val universals = candidates.filter { it.type == MurdokuClueType.NEXT_TO_EVERY_OBJECT }
        // Anker auf beide Pflanzen-Zellen, Universal auf den Typ
        assertTrue(anchors.map { it.other }.containsAll(listOf(1, 7)))
        assertTrue(universals.all { it.other == plant } && universals.isNotEmpty())
        // Alle Kandidaten sind in der Loesung wahr
        assertTrue(candidates.all {
            MurdokuClueEval.holds(it, solution, size, regions, 8, objects)
        })
    }

    @Test
    fun `Kandidaten - neben nur einer Instanz gibt Universal-Clue nicht`() {
        // A (1) auf Zelle 6: nur neben Pflanze 7
        val solution = IntArray(cells) { 0 }.also { it[6] = 1; it[8] = 2; it[2] = 3 }
        val candidates = MurdokuClueGen.candidatesFor(
            1, solution, size, regions, victimPerson = 2, objects, MurdokuRng(1L)
        )
        assertTrue(candidates.none { it.type == MurdokuClueType.NEXT_TO_EVERY_OBJECT })
        // Anker auf die Pflanze, neben der A tatsaechlich steht, ist dabei
        assertTrue(
            candidates.any { it.type == MurdokuClueType.NEXT_TO_OBJECT_AT && it.other == 7 }
        )
    }

    @Test
    fun `Kandidaten - bei nur einer Instanz weder Anker noch Universal (kein Duplikat)`() {
        val single = IntArray(cells) { i -> if (i == 1) plant else 0 }
        // A (1) auf Zelle 4 (neben der einzigen Pflanze), C (3) auf 6
        val solution = IntArray(cells) { 0 }.also { it[4] = 1; it[8] = 2; it[6] = 3 }
        val candidates = MurdokuClueGen.candidatesFor(
            1, solution, size, regions, victimPerson = 2, single, MurdokuRng(1L)
        )
        assertTrue(candidates.none { it.type == MurdokuClueType.NEXT_TO_OBJECT_AT })
        assertTrue(candidates.none { it.type == MurdokuClueType.NEXT_TO_EVERY_OBJECT })
    }
}
