package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Referenz-Parität der onObject-Praepositionen (Referenz ON_OBJECT_KEY_SUFFIX,
 * unaryClues.ts): "in" statt "auf" fuer Objekte, in denen man liegt – lokal
 * Kutsche und Haengematte ("unter" fuer parasol existiert im lokalen
 * Sprite-Satz nicht). Gilt fuer onObject, not(onObject) und uniqueOnObject.
 */
class OnObjectPrepositionTest {

    private val textCtx = object : ClueTextContext {
        override val size = 4
        override val victimPerson = 4
        override val objects = List(16) { 0 }
        override fun objectNameOf(type: Int) = "Objekt$type"
        override fun areaNameOf(region: Int) = "Raum$region"
    }

    private fun displayOf(type: MurdokuClueType, obj: MurdokuObject): Int {
        val clue = MurdokuClue(1, type, other = obj.ordinal + 1)
        return CluePredicates.of(type).display(clue, textCtx).templateRes
    }

    @Test
    fun `Kutsche und Haengematte liegen IN, Stuhl steht AUF`() {
        assertEquals(R.string.murdoku_clue_on_object_in, displayOf(MurdokuClueType.ON_OBJECT, MurdokuObject.CARRIAGE))
        assertEquals(R.string.murdoku_clue_on_object_in, displayOf(MurdokuClueType.ON_OBJECT, MurdokuObject.HAMMOCK))
        assertEquals(R.string.murdoku_clue_on_object, displayOf(MurdokuClueType.ON_OBJECT, MurdokuObject.CHAIR))
    }

    @Test
    fun `Negation und Einzigkeit folgen derselben Praeposition`() {
        assertEquals(R.string.murdoku_clue_not_on_object_in, displayOf(MurdokuClueType.NOT_ON_OBJECT, MurdokuObject.CARRIAGE))
        assertEquals(R.string.murdoku_clue_not_on_object, displayOf(MurdokuClueType.NOT_ON_OBJECT, MurdokuObject.CHAIR))
        assertEquals(R.string.murdoku_clue_alone_on_object_in, displayOf(MurdokuClueType.ALONE_ON_OBJECT, MurdokuObject.HAMMOCK))
        assertEquals(R.string.murdoku_clue_alone_on_object, displayOf(MurdokuClueType.ALONE_ON_OBJECT, MurdokuObject.CHAIR))
    }
}
