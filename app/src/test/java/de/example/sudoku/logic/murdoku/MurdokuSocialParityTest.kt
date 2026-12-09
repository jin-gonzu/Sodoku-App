package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.MurdokuTraits.ATTR_BEARD
import de.example.sudoku.model.MurdokuTraits.ATTR_HAIR
import de.example.sudoku.model.MurdokuTraits.HAIR_WHITE
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet der Sozial-Clues (socialClues.ts):
 *  - Das Opfer ist eine Person wie jede andere (allIds) und zaehlt in
 *    ALONE_IN_AREA, ROOM_ATTRIBUTE, DIRECTION_FROM_ATTR und als moeglicher
 *    „extra“ in ALONE_WITH mit.
 *  - DIRECTION_FROM_ATTR 'all' ohne Matcher ist vacuous true (every()).
 *  - ROOM_EXISTS: eine namentliche Person ueberschreibt das Merkmal.
 *  - besideSameObject: Mate ist nie das Opfer (mates() filtert suspects).
 */
class MurdokuSocialParityTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) { if (it < 8) 0 else 1 }
    private val chair = MurdokuObject.CHAIR.ordinal + 1
    private val objects = IntArray(cells).also { it[1] = chair; it[2] = chair }

    // Person 4 = Opfer (bewegliches Modell). Trait-Array: Index = Person, [0] unbenutzt.
    private val beardedMale = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 1)
    private val plainMale = MurdokuTraits.pack(male = true, beard = false, glasses = false, bald = false, hair = 2)

    // p1 (0), p2 (3), Opfer p4 (5) in Region 0; p3 (8) in Region 1.
    private val values = IntArray(cells) { 0 }.also { it[0] = 1; it[3] = 2; it[5] = 4; it[8] = 3 }
    private val victimPerson = 4

    private fun traits(victim: Int): IntArray =
        IntArray(size + 1).also { it[1] = plainMale; it[2] = plainMale; it[3] = plainMale; it[4] = victim }

    private fun holds(clue: MurdokuClue, attrs: IntArray) =
        MurdokuClueEval.holds(clue, values, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs)

    private fun violated(clue: MurdokuClue, attrs: IntArray) =
        MurdokuClueEval.violated(clue, values, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs)

    @Test
    fun `ALONE_IN_AREA zaehlt das Opfer mit`() {
        // Opfer (p4) steht mit p1 in Region 0 -> p1 ist nicht allein.
        val clue = MurdokuClue(1, MurdokuClueType.ALONE_IN_AREA)
        assertFalse(holds(clue, traits(beardedMale)))
        assertTrue(violated(clue, traits(beardedMale)))
    }

    @Test
    fun `ROOM_ATTRIBUTE none zaehlt das Opfer mit`() {
        // Opfer mit Bart im Raum -> „niemand im Raum hat einen Bart“ verletzt.
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_ATTRIBUTE, other = ATTR_BEARD, value = 1, value2 = 0)
        assertTrue(violated(clue, traits(beardedMale)))
        assertFalse(holds(clue, traits(beardedMale)))
        // Ohne Opfer-Bart haelt der Clue.
        assertTrue(holds(clue, traits(plainMale)))
    }

    @Test
    fun `DIRECTION_FROM_ATTR all ohne Matcher ist vacuous true`() {
        // Niemand trägt weißes Haar.
        val clueAll = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_ATTR, other = ATTR_HAIR, value = HAIR_WHITE, value2 = 0, other2 = 1)
        assertTrue("'all' über leere Matcher-Menge ist true (Referenz every())", holds(clueAll, traits(plainMale)))
        assertFalse(violated(clueAll, traits(plainMale)))

        val clueSome = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_ATTR, other = ATTR_HAIR, value = HAIR_WHITE, value2 = 0, other2 = 0)
        assertFalse("'some' ohne Matcher ist nicht erfüllt", holds(clueSome, traits(plainMale)))
        assertFalse("'some' ohne Matcher ist nicht definitiv verletzt", violated(clueSome, traits(plainMale)))
    }

    @Test
    fun `ALONE_WITH zaehlt das Opfer als Extra`() {
        // „p1 war allein mit p2 und einer weiteren Person mit Bart“ – das Opfer
        // (mit Bart) im Raum erfüllt den Extra (Referenz allIds).
        val clue = MurdokuClue(1, MurdokuClueType.ALONE_WITH, other = 2, other2 = ATTR_BEARD, value = 1, value2 = 1)
        assertTrue(holds(clue, traits(beardedMale)))
        assertFalse(violated(clue, traits(beardedMale)))

        // Opfer OHNE Bart: der Extra passt nicht -> nicht erfüllt und verletzt.
        assertFalse(holds(clue, traits(plainMale)))
        assertTrue(violated(clue, traits(plainMale)))
    }

    @Test
    fun `ROOM_EXISTS namentliche Person ueberschreibt das Merkmal`() {
        // p3 (im Gebiet? nein – p3 ist in Region 1) … Setup: p3 auf Stuhl-Zelle 2.
        val vals = values.copyOf().also { it[8] = 0; it[2] = 3 }
        fun holds3(attrs: IntArray) = MurdokuClueEval.holds(
            MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, other = 3, other2 = ATTR_BEARD, value = 1, value2 = 0, value3 = chair),
            vals, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs
        )
        // p3 ohne Bart, aber namentlich genannt und auf dem Stuhl -> Merkmal wird
        // ignoriert (Referenz: „person set → must be that suspect“).
        assertTrue(holds3(traits(plainMale)))
    }

    @Test
    fun `NEXT_TO_SAME_OBJECT_AS mit Opfer als Mate ist nie erfuellt`() {
        // p2 und das Opfer (p4) stehen beide neben dem Stuhl auf Zelle 2 – der
        // Mate darf aber nie das Opfer sein (Referenz mates()).
        val vals = IntArray(cells) { 0 }.also { it[3] = 2; it[5] = 4; it[0] = 1 }
        val clue = MurdokuClue(2, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 4, value = chair)
        val attrs = traits(plainMale)
        assertFalse(
            MurdokuClueEval.holds(clue, vals, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs)
        )
        assertFalse(
            MurdokuClueEval.violated(clue, vals, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs)
        )
    }
}
