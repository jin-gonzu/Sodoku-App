package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.solver.rules.CompanionPairingRule
import de.example.sudoku.logic.murdoku.solver.rules.CompanionRoomFitRule
import de.example.sudoku.logic.murdoku.solver.rules.GroupRoomRule
import de.example.sudoku.logic.murdoku.solver.rules.ObjectPigeonholeRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomBijectionRule
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Referenz-Paritaet Batch C2: RoomBijection, GroupRoom, CompanionRoomFit,
 * CompanionPairing, ObjectPigeonhole.
 */
class BatchC2ParityTest {

    private fun engine(vararg rules: DeductionRule) = DeductionEngine(rules.toList())

    private fun state(
        size: Int,
        regions: IntArray,
        clues: List<MurdokuClue> = emptyList(),
        marks: List<Int> = emptyList(),
        victimPerson: Int,
        attributes: IntArray = IntArray(0),
        objects: IntArray = IntArray(size * size)
    ) = engine().initialState(
        size = size, regions = regions, victimCell = -1, givens = IntArray(size * size),
        clues = clues, objects = objects, walkable = walkableCellsOf(objects.toList()).toSet(),
        values = IntArray(size * size), marks = marks, victimPerson = victimPerson,
        attributes = attributes
    )

    /** mask: Bit p-1 ausgeschlossen; erlaubt = Zellen-Set pro Person. */
    private fun marksByAllowed(size: Int, allowed: Map<Int, Set<Int>>): List<Int> {
        val cells = size * size
        return (0 until cells).map { c ->
            var m = 0
            for (p in 1..size) {
                if (p in allowed && c !in allowed.getValue(p)) m = m or (1 shl (p - 1))
            }
            m
        }
    }

    @Test
    fun `roomBijection schneidet Gebiete, die die Richtungs-Beziehung verbietet`() {
        // 4x4, Gebiete 0 (Zellen 0-5), 1 (6-11), 2 (12-15). p1 und p2 teilen die
        // Gebiete 0+1, p3 nur Gebiet 2 -> geschlossene Gruppe {p1,p2} auf {0,1}.
        // „p1 ist noerdlich von p2“ verbietet p1 in Gebiet 1 (Zeilen 1-2), denn
        // p2 muesste dann in Gebiet 0 (Zeilen 0-1) stehen – noerdlich geht nie.
        val size = 4
        val regions = IntArray(size * size) { it / 6 }
        val marks = marksByAllowed(
            size, mapOf(
                1 to (0..11).toSet(),
                2 to (0..11).toSet(),
                3 to (12..15).toSet()
            )
        )
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.NORTH_OF, other = 2),
            MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = 0)
        )
        val st = state(size, regions, clues, marks, victimPerson = 4)
        val step = engine(RoomBijectionRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("room_bijection", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals((6..11).toSet(), step.eliminatedCells)
    }

    @Test
    fun `groupRoom saettigt das Gebiet und haelt Fremde raus`() {
        // 4x4, Gebiet 0 = Zellen 0-11 (Kapazitaet 3), Gebiet 1 = 12-15.
        // „p1 allein mit p2 und einem Bart-Träger“: p1, p2 und der Bart-Träger
        // p3 sind sicher in Gebiet 0 -> das Opfer (p4) kann nicht hinein.
        val size = 4
        val regions = IntArray(size * size) { if (it < 12) 0 else 1 }
        val allowed = (0..11).toSet()
        val marks = marksByAllowed(size, mapOf(1 to allowed, 2 to allowed, 3 to allowed))
        val attrs = IntArray(size + 1).also {
            it[3] = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 1)
        }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.ALONE_WITH, other = 2, other2 = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1)
        )
        val st = state(size, regions, clues, marks, victimPerson = 4, attributes = attrs)
        val step = engine(GroupRoomRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("group_room", step!!.ruleId)
        assertEquals(4, step.affectedPerson)
        assertEquals((0..11).toSet(), step.eliminatedCells)
    }

    @Test
    fun `companionFit streicht Zellen ohne passenden Begleiter-Platz`() {
        // 4x4, Gebiet 0 = Zellen 8-15 (Zeilen 2-3), Gebiet 1 = 0-7. p1 ist per
        // Markierung auf Gebiet 0 beschraenkt und braucht genau einen Bart-
        // Traeger im Gebiet; p2 (Bart) erreicht dort nur Zeile 2 (Zellen 8-11).
        // Fuer p1-Zellen in Zeile 2 gibt es keinen nicht-konfligierenden Sitz.
        val size = 4
        val regions = IntArray(size * size) { if (it >= 8) 0 else 1 }
        val marks = marksByAllowed(size, mapOf(1 to (8..15).toSet(), 2 to (8..11).toSet()))
        val attrs = IntArray(size + 1).also {
            it[2] = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 1)
        }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1)
        )
        val st = state(size, regions, clues, marks, victimPerson = 4, attributes = attrs)
        val step = engine(CompanionRoomFitRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("companion_fit", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals((8..11).toSet(), step.eliminatedCells)
    }

    @Test
    fun `companionPairing confinet die knapp benoetigten Merkmals-Traeger`() {
        // 5x5, Quadrant-Gebiete. p1 und p2 brauchen je GENAU einen Bart-Traeger
        // im Gebiet (roomCompanion) in verschiedenen Gebieten; nur p3 und p4
        // tragen den Bart -> beide sind auf die Gebiete {0,1,2} festgelegt.
        val size = 5
        // Gebiete: 0 (Zeilen 0-2, Spalten 0-2), 1 (Zeilen 0-2, Spalten 3-4),
        // 2 (Zeilen 3-4, Spalten 0-2), 3 (Zeilen 3-4, Spalten 3-4)
        val regions = IntArray(size * size) { (it / 5) / 3 * 2 + (it % 5) / 3 }
        val marks = marksByAllowed(
            size, mapOf(
                1 to (0..14).toSet(), // Zeilen 0-2 = Gebiete 0+1
                2 to (listOf(0, 1, 2, 5, 6, 7, 10, 11, 12) + listOf(15, 16, 17, 20, 21, 22)).toSet() // Gebiete 0+2
            )
        )
        val beard = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 1)
        val attrs = IntArray(size + 1).also { it[3] = beard; it[4] = beard }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1),
            MurdokuClue(2, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1)
        )
        val st = state(size, regions, clues, marks, victimPerson = 5, attributes = attrs)
        val step = engine(CompanionPairingRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("companion_pairing", step!!.ruleId)
        assertEquals(3, step.affectedPerson)
        // Gebiet 3 = Zellen (3..4, 3..4): 18, 19, 23, 24
        assertEquals(setOf(18, 19, 23, 24), step.eliminatedCells)
    }

    @Test
    fun `objectPigeonhole laesst die Dreiecks-Stuhl-Zelle leer`() {
        // 5x5, Stuehle auf 0=(0,0), 4=(0,4), 20=(4,0). p1 steht sicher auf
        // einem Stuhl (onObject); p2s Hinweis erzwingt einen Bart-Traeger
        // (p3/p4) auf einem Stuhl. Beide brauchen nicht-konfligierende Stuehle
        // – eine Belegung von Zelle 0 wuerde beiden ihre Restzellen (4/20,
        // gleiche Zeile/Spalte wie 0) nehmen: Zelle 0 bleibt fuer alle leer.
        val size = 5
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val objects = IntArray(size * size).also { it[0] = chair; it[4] = chair; it[20] = chair }
        val beard = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 1)
        val attrs = IntArray(size + 1).also { it[3] = beard; it[4] = beard }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = chair),
            MurdokuClue(2, MurdokuClueType.ROOM_EXISTS, other2 = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 0, value3 = chair)
        )
        val st = state(size, IntArray(size * size), clues, emptyList(), victimPerson = 5, attributes = attrs, objects = objects)
        val step = engine(ObjectPigeonholeRule).nextStep(st, 0)
        assertNotNull(step)
        assertEquals("object_pigeonhole", step!!.ruleId)
        assertEquals(1, step.affectedPerson)
        assertEquals(setOf(0), step.eliminatedCells)
    }
}
