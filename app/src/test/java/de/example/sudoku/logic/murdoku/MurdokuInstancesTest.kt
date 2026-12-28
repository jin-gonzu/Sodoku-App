package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.clues.ClueSemantics
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet des Instanz-Begriffs (objectClues.ts instances/besideCells):
 *  - Eine Instanz endet an Gebietsgrenzen („two adjacent table tiles in different
 *    rooms are TWO tables“).
 *  - Auf einer Instanz zu stehen ist nie „neben“ ihr (besideCells schliesst die
 *    Instanz-Zellen aus) – daneben neben einer ANDEREN Instanz aber sehr wohl.
 *  - Wer selbst auf einem gleichartigen Objekt steht, ist nicht „neben“ diesem
 *    Objekttyp (Board.cellsNearObject: „on the object ⇒ not beside it“).
 *  - BED_TOP ist die untere Haelfte eines vertikalen Betts und verschmilzt mit
 *    BED zu einer Instanz (Referenz hat einen Typ „bed“).
 */
class MurdokuInstancesTest {

    private val size = 4
    private val cells = size * size
    // Gebietsgrenze zwischen Zeile 1 und 2: Zellen 0-7 = Region 0, 8-15 = Region 1.
    private val regions = IntArray(cells) { if (it < 8) 0 else 1 }

    private val bed = MurdokuObject.BED.ordinal + 1
    private val bedTop = MurdokuObject.BED_TOP.ordinal + 1
    private val table = MurdokuObject.TABLE.ordinal + 1
    private val chair = MurdokuObject.CHAIR.ordinal + 1

    @Test
    fun `vertikales Bett (BED + BED_TOP) ist EINE Instanz`() {
        // Bett auf (0,1)=1 und (1,1)=5, beide Region 0.
        val objects = IntArray(cells).also { it[1] = bed; it[5] = bedTop }
        val instances = MurdokuInstances.instancesOf(objects, size, size, regions)
        assertEquals("BED und BED_TOP gehören zur selben Instanz", instances[1], instances[5])
        assertTrue(instances[1] != 0)
    }

    @Test
    fun `Instanz endet an der Gebietsgrenze`() {
        // Tisch auf (1,0)=4 (Region 0) und (2,0)=8 (Region 1): angrenzend,
        // aber verschiedenes Gebiet -> ZWEI Instanzen (Referenz-Kommentar).
        val objects = IntArray(cells).also { it[4] = table; it[8] = table }
        val instances = MurdokuInstances.instancesOf(objects, size, size, regions)
        assertNotEquals("Tisch über Gebietsgrenze ist EINE Instanz – darf nicht sein", instances[4], instances[8])
        assertTrue(instances[4] != 0 && instances[8] != 0)
    }

    @Test
    fun `auf der Instanz ist nicht neben der Instanz`() {
        // Bett auf Zellen 1, 2 (Instanz I, Region 0).
        val objects = IntArray(cells).also { it[1] = bed; it[2] = bed }
        val instances = MurdokuInstances.instancesOf(objects, size, size, regions)
        val id = instances[1]
        assertTrue("Zelle 5 (unterhalb von Bett-Zelle 1) ist neben der Instanz",
            MurdokuInstances.besideInstanceOf(5, id, instances, size, regions))
        assertFalse("Auf der Bett-Zelle 1 zu stehen ist nicht „neben“ dem Bett",
            MurdokuInstances.besideInstanceOf(1, id, instances, size, regions))
    }

    @Test
    fun `auf gleichartigem Objekt ist nicht neben dem Objekttyp`() {
        // Zwei Stühle auf Zellen 1 und 2 (Region 0).
        val objects = IntArray(cells).also { it[1] = chair; it[2] = chair }
        assertFalse("Auf einem Stuhl zu stehen ist nicht „neben einem Stuhl“ (Referenz: cellsNearObject)",
            ClueSemantics.besideObjectOfType(1, chair, size, size, regions, objects))
        assertTrue("Leere Zelle 5 neben Stuhl 1 ist daneben",
            ClueSemantics.besideObjectOfType(5, chair, size, size, regions, objects))
        // Auf einem FREMDEN Objekt bleiben neben einem Stuhl weiterhin daneben:
        val withPlant = objects.copyOf().also { it[5] = MurdokuObject.PLANT.ordinal + 1 }
        assertTrue(ClueSemantics.besideObjectOfType(5, chair, size, size, regions, withPlant))
    }

    @Test
    fun `auf Objekt A neben Instanz B zaehlt als neben derselben Instanz wie der Partner`() {
        // Stuhl A auf Zelle 1, Stuhl B auf Zelle 2 (zwei getrennte Instanzen).
        // Person 1 steht AUF Stuhl A (daneben Stuhl B -> neben Instanz B),
        // Person 2 auf Zelle 6 (neben Stuhl B) -> beide neben Instanz B.
        val objects = IntArray(cells).also { it[1] = chair; it[2] = chair }
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[6] = 2; it[15] = 3 }
        val clue = MurdokuClue(2, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 1, value = chair)
        assertTrue(MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
        assertFalse(MurdokuClueEval.violated(clue, values, size, regions, -1, objects))
    }

    @Test
    fun `NEXT_TO_OBJECT_TYPE haelt nicht fuer Person auf gleichartigem Objekt`() {
        // Stuhl auf Zelle 1; Person 1 steht AUF dem Stuhl (Zelle 1).
        val objects = IntArray(cells).also { it[1] = chair }
        val values = IntArray(cells) { 0 }.also { it[1] = 1; it[15] = 3 }
        val clue = MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = chair)
        assertFalse("Auf dem Stuhl ist der NEXT_TO_OBJECT_TYPE-Clue nicht erfüllt",
            MurdokuClueEval.holds(clue, values, size, regions, -1, objects))
    }
}
