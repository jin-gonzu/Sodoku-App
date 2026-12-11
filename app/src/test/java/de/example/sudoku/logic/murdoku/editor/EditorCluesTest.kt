package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Clue-Builder: Condition ↔ MurdokuClue (Referenz: editorClues.ts condJson /
 * jsonToCondition / groupToClues / cluesToGroup).
 */
class EditorCluesTest {

    private val suspect = 2

    @Test
    fun `LINE wird zu IN ROW IN COL`() {
        val row = condToClue(Condition(CondKind.LINE, axis = 0, lineIndex = 3), suspect)!!
        assertEquals(MurdokuClueType.IN_ROW, row.type)
        assertEquals(3, row.value)
        assertEquals(suspect, row.suspect)
        val col = condToClue(Condition(CondKind.LINE, axis = 1, lineIndex = 2), suspect)!!
        assertEquals(MurdokuClueType.IN_COL, col.type)
        assertEquals(2, col.value)
    }

    @Test
    fun `ROOM Modus in allein faltet NICHT in die Occupancy`() {
        val plain = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_IN, room = 3), suspect)!!
        assertEquals(MurdokuClueType.IN_AREA, plain.type)
        assertEquals(3, plain.other)
        assertEquals(-1, plain.value2)
        val alone = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_IN, room = 3, alone = true), suspect)!!
        assertEquals(0, alone.value2) // allein
        val notAlone = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_IN, room = 3, alone = true, not = true), suspect)!!
        assertEquals(MurdokuClueType.IN_AREA, notAlone.type)
        assertEquals(1, notAlone.value2) // nicht allein – nicht doppelt negiert
        val notIn = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_IN, room = 3, not = true), suspect)!!
        assertEquals(MurdokuClueType.NOT_IN_AREA, notIn.type)
    }

    @Test
    fun `ROOM Modus allein und mit jemandem`() {
        val alone = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_ALONE), suspect)!!
        assertEquals(MurdokuClueType.ALONE_IN_AREA, alone.type)
        val notAlone = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_ALONE, not = true), suspect)!!
        assertEquals(MurdokuClueType.NOT_ALONE, notAlone.type)
        val with = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_PERSON, other = 5), suspect)!!
        assertEquals(MurdokuClueType.SAME_AREA_AS, with.type)
        assertEquals(5, with.other)
        val withAlone = condToClue(
            Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_PERSON, other = 5, alone = true), suspect
        )!!
        assertEquals(MurdokuClueType.ALONE_IN_AREA_WITH, withAlone.type)
        val anyone = condToClue(Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_ANYONE), suspect)!!
        assertEquals(MurdokuClueType.NOT_ALONE, anyone.type)
    }

    @Test
    fun `ROOM mit Merkmal Quantoren ok`() {
        val some = condToClue(
            Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_ATTR,
                attribute = MurdokuTraits.ATTR_HAIR, attrValue = MurdokuTraits.HAIR_RED), suspect
        )!!
        assertEquals(MurdokuClueType.ROOM_ATTRIBUTE, some.type)
        assertEquals(MurdokuTraits.ATTR_HAIR, some.other)
        assertEquals(MurdokuTraits.HAIR_RED, some.value)
        assertEquals(1, some.value2) // some
        assertEquals(1, some.other2) // excludeSelf
        val all = condToClue(
            Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_ATTR,
                attribute = MurdokuTraits.ATTR_BEARD, quantifier = QUANT_ALL), suspect
        )!!
        assertEquals(2, all.value2) // all
        assertEquals(1, all.value) // boolesches Merkmal -> 1
        val none = condToClue(
            Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_ATTR,
                attribute = MurdokuTraits.ATTR_BEARD, quantifier = QUANT_NONE), suspect
        )!!
        assertEquals(0, none.value2)
        val exact = condToClue(
            Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_ATTR,
                attribute = MurdokuTraits.ATTR_HAIR, attrValue = 1, quantifier = QUANT_SOME, count = 2, exact = true), suspect
        )!!
        assertEquals(3, exact.value2) // genau count
        assertEquals(2, exact.value3)
        val companion = condToClue(
            Condition(CondKind.ROOM, roomMode = ROOM_MODE_WITH, roomTarget = TARGET_ATTR, alone = true,
                attribute = MurdokuTraits.ATTR_GLASSES, quantifier = QUANT_SOME, count = 2), suspect
        )!!
        assertEquals(MurdokuClueType.ROOM_COMPANION, companion.type)
        assertEquals(2, companion.value2)
    }

    @Test
    fun `ON und NEAR Objekt mit einzig`() {
        val on = condToClue(Condition(CondKind.ON_OBJECT, objectType = 5), suspect)!!
        assertEquals(MurdokuClueType.ON_OBJECT, on.type)
        assertEquals(5, on.other)
        val uniqueOn = condToClue(Condition(CondKind.ON_OBJECT, objectType = 5, unique = true), suspect)!!
        assertEquals(MurdokuClueType.ALONE_ON_OBJECT, uniqueOn.type)
        val near = condToClue(Condition(CondKind.NEAR_OBJECT, objectTypes = listOf(5)), suspect)!!
        assertEquals(MurdokuClueType.NEXT_TO_OBJECT_TYPE, near.type)
        assertEquals(5, near.other)
        val nearMulti = condToClue(Condition(CondKind.NEAR_OBJECT, objectTypes = listOf(5, 7)), suspect)!!
        assertEquals(listOf(5, 7), nearMulti.types)
        val nearUnique = condToClue(Condition(CondKind.NEAR_OBJECT, objectTypes = listOf(5), unique = true), suspect)!!
        assertEquals(MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, nearUnique.type)
    }

    @Test
    fun `PORTAL Fenster und Tür`() {
        assertEquals(MurdokuClueType.NEAR_WINDOW, condToClue(Condition(CondKind.PORTAL, portal = 0), suspect)!!.type)
        assertEquals(MurdokuClueType.NEAR_DOOR, condToClue(Condition(CondKind.PORTAL, portal = 1), suspect)!!.type)
        assertEquals(MurdokuClueType.UNIQUE_NEAR_WINDOW, condToClue(Condition(CondKind.PORTAL, portal = 0, unique = true), suspect)!!.type)
        assertEquals(MurdokuClueType.UNIQUE_NEAR_DOOR, condToClue(Condition(CondKind.PORTAL, portal = 1, unique = true), suspect)!!.type)
    }

    @Test
    fun `INOUT und INSIDE_XOR`() {
        assertEquals(MurdokuClueType.INSIDE, condToClue(Condition(CondKind.INOUT, side = 0), suspect)!!.type)
        assertEquals(MurdokuClueType.UNIQUE_OUTSIDE, condToClue(Condition(CondKind.INOUT, side = 1, unique = true), suspect)!!.type)
        val xor = condToClue(Condition(CondKind.INSIDE_XOR, other = 4), suspect)!!
        assertEquals(MurdokuClueType.INSIDE_XOR, xor.type)
        assertEquals(4, xor.other)
    }

    @Test
    fun `DIRECTION von Person Objekt und Merkmal`() {
        val dir = condToClue(Condition(CondKind.DIRECTION, dirTarget = DIR_TARGET_PERSON, other = 3, dir = 4), suspect)!!
        assertEquals(MurdokuClueType.NE_OF, dir.type)
        assertEquals(3, dir.other)
        val fromObj = condToClue(
            Condition(CondKind.DIRECTION, dirTarget = DIR_TARGET_OBJECT, objectType = 5, dir = 2, quantifier = QUANT_ALL), suspect
        )!!
        assertEquals(MurdokuClueType.DIRECTION_FROM_OBJECT, fromObj.type)
        assertEquals(5, fromObj.other)
        assertEquals(2, fromObj.value)
        assertEquals(1, fromObj.value2) // all
        val fromAttr = condToClue(
            Condition(CondKind.DIRECTION, dirTarget = DIR_TARGET_ATTR, attribute = MurdokuTraits.ATTR_BEARD, dir = 0), suspect
        )!!
        assertEquals(MurdokuClueType.DIRECTION_FROM_ATTR, fromAttr.type)
        assertEquals(MurdokuTraits.ATTR_BEARD, fromAttr.other)
        assertEquals(0, fromAttr.value2) // some
    }

    @Test
    fun `OFFSET kardinal`() {
        val n = condToClue(Condition(CondKind.OFFSET, other = 3, dir = 0, dist = 2), suspect)!!
        assertEquals(MurdokuClueType.EXACT_ROW_OFFSET, n.type)
        assertEquals(-2, n.value)
        val e = condToClue(Condition(CondKind.OFFSET, other = 3, dir = 1, dist = 1), suspect)!!
        assertEquals(MurdokuClueType.EXACT_COL_OFFSET, e.type)
        assertEquals(1, e.value)
    }

    @Test
    fun `NICHT wird als NOT_OF gewrappt`() {
        val c = condToClue(Condition(CondKind.ON_OBJECT, objectType = 5, not = true), suspect)!!
        assertEquals(MurdokuClueType.NOT_ON_OBJECT, c.type)
        val wrapped = condToClue(Condition(CondKind.LINE, axis = 0, lineIndex = 1, not = true), suspect)!!
        assertEquals(MurdokuClueType.NOT_OF, wrapped.type)
        assertEquals(MurdokuClueType.IN_ROW, wrapped.alternatives[0].type)
    }

    @Test
    fun `unvollständige Bedingung liefert null`() {
        assertNull(condToClue(Condition(CondKind.ON_OBJECT, objectType = 0), suspect))
        assertNull(condToClue(Condition(CondKind.DIRECTION, dirTarget = DIR_TARGET_PERSON, other = 0), suspect))
        assertNull(condToClue(Condition(CondKind.NEAR_OBJECT, objectTypes = emptyList(), objectType = 0), suspect))
    }

    @Test
    fun `groupToClues baut UND ODER und einzelne Clues`() {
        val single = groupToClues(ClueGroup(conditions = listOf(Condition(CondKind.LINE, axis = 0, lineIndex = 0))), suspect)
        assertEquals(1, single.size)
        assertEquals(MurdokuClueType.IN_ROW, single[0].type)
        val and = groupToClues(
            ClueGroup(
                connector = Connector.AND,
                conditions = listOf(
                    Condition(CondKind.LINE, axis = 0, lineIndex = 0),
                    Condition(CondKind.PORTAL, portal = 0)
                )
            ), suspect
        )
        assertEquals(1, and.size)
        assertEquals(MurdokuClueType.AND_OF, and[0].type)
        assertEquals(2, and[0].alternatives.size)
        val or = groupToClues(
            ClueGroup(
                connector = Connector.OR,
                conditions = listOf(
                    Condition(CondKind.LINE, axis = 0, lineIndex = 0),
                    Condition(CondKind.LINE, axis = 1, lineIndex = 1)
                )
            ), suspect
        )
        assertEquals(MurdokuClueType.ANY_OF, or[0].type)
        assertEquals(emptyList<MurdokuClue>(), groupToClues(ClueGroup(), suspect))
    }

    @Test
    fun `cluesToGroup ist die Inverse von groupToClues`() {
        val group = ClueGroup(
            connector = Connector.AND,
            conditions = listOf(
                Condition(CondKind.ROOM, roomMode = ROOM_MODE_IN, room = 2, alone = true),
                Condition(CondKind.NEAR_OBJECT, objectTypes = listOf(5, 7)),
                Condition(CondKind.DIRECTION, dirTarget = DIR_TARGET_PERSON, other = 3, dir = 6),
                Condition(CondKind.BOARD_POS, pos = 1, not = true),
                Condition(CondKind.INOUT, side = 1, unique = true)
            )
        )
        val clues = groupToClues(group, suspect)
        val back = cluesToGroup(clues)
        assertEquals(Connector.AND, back.connector)
        assertEquals(group.conditions.size, back.conditions.size)
        // Spot-Checks der Rückübersetzung
        val room = back.conditions[0]
        assertEquals(CondKind.ROOM, room.kind)
        assertEquals(ROOM_MODE_IN, room.roomMode)
        assertEquals(2, room.room)
        assertTrue(room.alone)
        val near = back.conditions[1]
        assertEquals(listOf(5, 7), near.objectTypes)
        val dir = back.conditions[2]
        assertEquals(CondKind.DIRECTION, dir.kind)
        assertEquals(6, dir.dir)
        assertEquals(3, dir.other)
        val pos = back.conditions[3]
        assertEquals(CondKind.BOARD_POS, pos.kind)
        assertEquals(1, pos.pos)
        assertTrue(pos.not)
        val inout = back.conditions[4]
        assertEquals(CondKind.INOUT, inout.kind)
        assertEquals(1, inout.side)
        assertTrue(inout.unique)
    }

    @Test
    fun `clueToCond rundet NICHT und Alle`() {
        val not = clueToCond(MurdokuClue(suspect, MurdokuClueType.NOT_OF, alternatives = listOf(MurdokuClue(suspect, MurdokuClueType.INSIDE))))
        assertEquals(CondKind.INOUT, not!!.kind)
        assertTrue(not.not)
        assertEquals(0, not.side)
    }
}
