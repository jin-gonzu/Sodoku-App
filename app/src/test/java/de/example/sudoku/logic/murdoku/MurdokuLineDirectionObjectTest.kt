package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Typbasierte Objekt-Clues der Referenz (sameLineAsObject, directionFromObject,
 * sameRoomAsObject samt Negationen) – die Referenz lehnt Koordinaten-Anker
 * („(Z7/S6)“) ausdruecklich ab; alle diese Clues referenzieren NUR den Typ.
 *
 * Brett 3x3 (eine Zeilen-/Spaltennummerierung):
 *      0 1 2
 *      3 4 5
 *      6 7 8
 * Gebiet 0 = Zellen 0..3, Gebiet 1 = Zellen 4..8.
 * Pflanzen (plant) je Setup siehe Test, Stuhl (chair) auf Zelle 5.
 */
class MurdokuLineDirectionObjectTest {

    private val size = 3
    private val cells = size * size
    private val plant = MurdokuObject.PLANT.ordinal + 1
    private val chair = MurdokuObject.CHAIR.ordinal + 1
    private val regions = IntArray(cells) { if (it <= 3) 0 else 1 }

    private fun values(vararg placed: Pair<Int, Int>): IntArray =
        IntArray(cells).also { v -> for ((c, p) in placed) v[c] = p }

    private fun holds(clue: MurdokuClue, values: IntArray, objects: IntArray) =
        MurdokuClueEval.holds(clue, values, size, regions, -1, objects)

    private fun violated(clue: MurdokuClue, values: IntArray, objects: IntArray) =
        MurdokuClueEval.violated(clue, values, size, regions, -1, objects)

    // --- SAME_LINE_AS_OBJECT ---------------------------------------------

    @Test
    fun `SAME_LINE Zeile - holds in der Objektzeile, verletzt daneben`() {
        val objects = IntArray(cells) { if (it == 0 || it == 8) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.SAME_LINE_AS_OBJECT, other = plant, value = 2)
        assertTrue(holds(clue, values(1 to 1), objects))
        assertFalse(holds(clue, values(4 to 1), objects))
        assertTrue(violated(clue, values(4 to 1), objects))
    }

    @Test
    fun `SAME_LINE Spalte - holds in der Objektspalte, verletzt daneben`() {
        val objects = IntArray(cells) { if (it == 0 || it == 8) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.SAME_LINE_AS_OBJECT, other = plant, value = 1)
        assertTrue(holds(clue, values(3 to 1), objects))
        assertTrue(violated(clue, values(4 to 1), objects))
    }

    @Test
    fun `SAME_LINE either - erfuellt wenn Zeile ODER Spalte passt`() {
        val objects = IntArray(cells) { if (it == 0 || it == 8) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.SAME_LINE_AS_OBJECT, other = plant, value = 3)
        assertTrue(holds(clue, values(6 to 1), objects)) // Spalte 0 wie Pflanze auf 0
        assertTrue(violated(clue, values(4 to 1), objects)) // Zeile 1, Spalte 1
    }

    @Test
    fun `NOT_SAME_LINE - holds ausserhalb aller Objektlinien`() {
        val objects = IntArray(cells) { if (it == 0 || it == 8) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.NOT_SAME_LINE_AS_OBJECT, other = plant, value = 3)
        assertTrue(holds(clue, values(4 to 1), objects)) // Zeile 1/Spalte 1: keine Pflanze
        assertTrue(violated(clue, values(1 to 1), objects)) // Zeile 0 wie Pflanze auf 0
    }

    // --- DIRECTION_FROM_OBJECT -------------------------------------------

    @Test
    fun `DIRECTION Existenzform - noerdlich von IRGENDEINER Pflanze`() {
        val objects = IntArray(cells) { if (it == 0 || it == 8) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 0)
        // Zelle 1 liegt noerdlich der Pflanze auf 8 (Zeile 0 < 2)
        assertTrue(holds(clue, values(1 to 1), objects))
        // Zelle 7 liegt weder noerdlich von 0 (Zeile 2 > 0) noch von 8
        assertTrue(violated(clue, values(7 to 1), objects))
    }

    @Test
    fun `DIRECTION Universalform - noerdlich von JEDER Pflanze ist unmoeglich`() {
        val objects = IntArray(cells) { if (it == 0 || it == 8) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 0, value2 = 1)
        // nichts liegt noerdlich der Pflanze auf 0 (oberste Zeile)
        assertFalse(holds(clue, values(1 to 1), objects))
        assertTrue(violated(clue, values(1 to 1), objects))
    }

    @Test
    fun `DIRECTION bei eindeutiger Instanz sind Existenz und Universalform gleich`() {
        val objects = IntArray(cells) { if (it == 4) plant else 0 }
        val some = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 2)
        val every = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 2, value2 = 1)
        assertTrue(holds(some, values(7 to 1), objects)) // Zeile 2 suedlich von Zeile 1
        assertTrue(holds(every, values(7 to 1), objects))
        assertTrue(violated(some, values(1 to 1), objects))
        assertTrue(violated(every, values(1 to 1), objects))
    }

    @Test
    fun `NOT_DIRECTION - holds ausserhalb der Richtung vom einzigen Objekt`() {
        val objects = IntArray(cells) { if (it == 4) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.NOT_DIRECTION_FROM_OBJECT, other = plant, value = 2)
        assertTrue(holds(clue, values(1 to 1), objects)) // nicht suedlich von Zelle 4
        assertTrue(violated(clue, values(7 to 1), objects)) // Zeile 2 > Zeile 1
    }

    // --- SAME_AREA_AS_OBJECT ----------------------------------------------

    @Test
    fun `SAME_AREA - holds wenn das Gebiet den Typ enthaelt`() {
        val objects = IntArray(cells) { if (it == 0) plant else if (it == 5) chair else 0 }
        val onPlant = MurdokuClue(1, MurdokuClueType.SAME_AREA_AS_OBJECT, other = plant)
        val onChair = MurdokuClue(1, MurdokuClueType.SAME_AREA_AS_OBJECT, other = chair)
        assertTrue(holds(onPlant, values(1 to 1), objects)) // Gebiet 0 enthaelt Pflanze
        assertTrue(violated(onPlant, values(4 to 1), objects)) // Gebiet 1 ohne Pflanze
        assertTrue(holds(onChair, values(4 to 1), objects))
        assertTrue(violated(onChair, values(1 to 1), objects))
    }

    @Test
    fun `SAME_AREA allein - nur erfuellt wenn sonst niemand im Gebiet steht`() {
        val objects = IntArray(cells) { if (it == 0) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.SAME_AREA_AS_OBJECT, other = plant, value2 = 1)
        assertTrue(holds(clue, values(1 to 1), objects))
        assertFalse(holds(clue, values(1 to 1, 3 to 2), objects)) // Person 2 im selben Gebiet
        assertTrue(violated(clue, values(1 to 1, 3 to 2), objects))
    }

    @Test
    fun `NOT_SAME_AREA - holds nur in Gebieten ohne den Typ`() {
        val objects = IntArray(cells) { if (it == 0) plant else 0 }
        val clue = MurdokuClue(1, MurdokuClueType.NOT_SAME_AREA_AS_OBJECT, other = plant)
        assertTrue(holds(clue, values(4 to 1), objects)) // Gebiet 1 ohne Pflanze
        assertTrue(violated(clue, values(1 to 1), objects)) // Gebiet 0 mit Pflanze
    }
}
