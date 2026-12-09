package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet der Occupancy- und Zaehl-Clues:
 *  - notAlone (NotAloneClue): mindestens eine weitere Person inkl. Opfer im Gebiet.
 *  - inRoom + occupancy (InRoomClue 'alone'/'notAlone'): IN_AREA value2 0/1.
 *  - roomAttribute mit count/exact (RoomAttributeClue 'some' + count/exact):
 *    value2 = 1 mit value3 = N (>= N), value2 = 3 mit value3 = N (genau N).
 *  - everyRoomCount (EveryRoomCountClue): in JEDEM Gebiet genau N Personen.
 */
class MurdokuOccupancyParityTest {

    private val size = 4
    private val cells = size * size
    // Region = Zeile (0..3). Person 4 = Opfer (bewegliches Modell).
    private val regions = IntArray(cells) { it / size }
    private val victimPerson = 4

    private val beard = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 1)
    private val plain = MurdokuTraits.pack(male = true, beard = false, glasses = false, bald = false, hair = 2)

    private fun traits(vararg packed: Int): IntArray =
        IntArray(size + 1).also { for (i in 1..size) it[i] = packed.getOrElse(i - 1) { plain } }

    private fun holds(clue: MurdokuClue, values: IntArray, attrs: IntArray = traits()) =
        MurdokuClueEval.holds(clue, values, size, regions, -1, IntArray(cells), victimPerson = victimPerson, attributes = attrs)

    private fun violated(clue: MurdokuClue, values: IntArray, attrs: IntArray = traits()) =
        MurdokuClueEval.violated(clue, values, size, regions, -1, IntArray(cells), victimPerson = victimPerson, attributes = attrs)

    // Eine Person pro Zeile: p1@0 (Z0), p2@5 (Z1), p3@10 (Z2), Opfer p4@15 (Z3).
    private val onePerRow = IntArray(cells) { 0 }.also { it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4 }

    @Test
    fun `NOT_ALONE haelt ab zwei Personen im Gebiet - Opfer zaehlt mit`() {
        // p2 zusaetzlich in Region 0 (Zelle 1): p1 ist nicht allein.
        val shared = onePerRow.copyOf().also { it[5] = 0; it[1] = 2 }
        assertTrue(holds(MurdokuClue(1, MurdokuClueType.NOT_ALONE), shared))
        assertFalse(violated(MurdokuClue(1, MurdokuClueType.NOT_ALONE), shared))

        // Opfer teilt das Gebiet: p1 (Zelle 0) und Opfer p4 (Zelle 3) in Region 0.
        val withVictim = onePerRow.copyOf().also { it[15] = 0; it[3] = 4 }
        assertTrue("Opfer zaehlt mit (Referenz allIds)", holds(MurdokuClue(1, MurdokuClueType.NOT_ALONE), withVictim))

        // Alle platziert und allein im Gebiet: definitiv verletzt.
        assertTrue(violated(MurdokuClue(1, MurdokuClueType.NOT_ALONE), onePerRow))
        assertFalse(holds(MurdokuClue(1, MurdokuClueType.NOT_ALONE), onePerRow))
    }

    @Test
    fun `IN_AREA mit Occupancy alone und notAlone`() {
        // value2 = 0 (allein): p1 ist allein in Region 0.
        val alone = MurdokuClue(1, MurdokuClueType.IN_AREA, other = 0, value2 = 0)
        assertTrue(holds(alone, onePerRow))
        val shared = onePerRow.copyOf().also { it[5] = 0; it[1] = 2 }
        assertFalse("p2 teilt Region 0 -> nicht allein", holds(alone, shared))
        // Occupancy praegt nicht in violated (Referenz: candidateCells bleiben Gebiets-Zellen)
        assertFalse(violated(alone, shared))

        // value2 = 1 (nicht allein): haelt nur mit Gesellschaft.
        val notAlone = MurdokuClue(1, MurdokuClueType.IN_AREA, other = 0, value2 = 1)
        assertFalse(holds(notAlone, onePerRow))
        assertTrue(holds(notAlone, shared))

        // value2 = -1 (klassisch): reine Gebietszugehoerigkeit.
        val plainArea = MurdokuClue(1, MurdokuClueType.IN_AREA, other = 0, value2 = -1)
        assertTrue(holds(plainArea, onePerRow))
    }

    @Test
    fun `ROOM_ATTRIBUTE mit mindestens-N und genau-N`() {
        // Region 0 enthaelt p1 und p2+p3 (beide mit Bart).
        val shared = onePerRow.copyOf().also { it[5] = 0; it[10] = 0; it[1] = 2; it[2] = 3 }
        val attrs = traits(plain, beard, beard, plain)

        // mindestens 2 weitere mit Bart (Referenz: some + count=2)
        val minTwo = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, value3 = 2, other2 = 1)
        assertTrue(holds(minTwo, shared, attrs))
        val minThree = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, value3 = 3, other2 = 1)
        assertFalse("nur 2 Bart-Traeger im Gebiet", holds(minThree, shared, attrs))

        // genau 2 (Referenz: some + count=2 + exact)
        val exactTwo = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 3, value3 = 2, other2 = 1)
        assertTrue(holds(exactTwo, shared, attrs))
        val exactThree = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 3, value3 = 3, other2 = 1)
        assertFalse(holds(exactThree, shared, attrs))

        // value3 = 0 ist das einfache 'some' (>= 1) – abwaertskompatibel.
        val plainSome = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = 1, other2 = 1)
        assertTrue(holds(plainSome, shared, attrs))
    }

    @Test
    fun `EVERY_AREA_COUNT - in jedem Gebiet genau N Personen`() {
        // Eine Person pro Zeile -> jedes Gebiet genau 1.
        val one = MurdokuClue(0, MurdokuClueType.EVERY_AREA_COUNT, value = 1)
        assertTrue(holds(one, onePerRow))
        assertFalse(holds(MurdokuClue(0, MurdokuClueType.EVERY_AREA_COUNT, value = 2), onePerRow))

        // Zwei Personen in Region 0: value=1 ueberschritten -> definitiv verletzt.
        val shared = onePerRow.copyOf().also { it[5] = 0; it[1] = 2 }
        assertTrue(violated(one, shared))
        assertFalse(holds(one, shared))
    }
}
