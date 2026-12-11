package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * WP28: Gestenmodell der Referenz (BoardCanvas.tsx onPointerDown/endPointer).
 */
class MurdokuGestureTest {

    @Test
    fun `LongPress 1000 ms wie Referenz LONGPRESS_MS`() {
        assertEquals(1000L, MurdokuRules.LONG_PRESS_MS)
    }

    @Test
    fun `besetzte Zelle - Tap selektiert die Figur, LongPress entfernt sie`() {
        assertEquals(
            MurdokuRules.CellGesture.SELECT_OCCUPANT,
            MurdokuRules.gestureAction(occupied = true, canEdit = true, canNote = false, longPress = false)
        )
        assertEquals(
            MurdokuRules.CellGesture.REMOVE,
            MurdokuRules.gestureAction(occupied = true, canEdit = true, canNote = false, longPress = true)
        )
        // nicht editierbar (Vorgabe): LongPress nur Selektion, nie Entfernen
        assertEquals(
            MurdokuRules.CellGesture.SELECT_OCCUPANT,
            MurdokuRules.gestureAction(occupied = true, canEdit = false, canNote = false, longPress = true)
        )
    }

    @Test
    fun `leere Zelle - Tap toggelt Notiz, LongPress platziert`() {
        assertEquals(
            MurdokuRules.CellGesture.NOTE_TOGGLE,
            MurdokuRules.gestureAction(occupied = false, canEdit = true, canNote = true, longPress = false)
        )
        assertEquals(
            MurdokuRules.CellGesture.PLACE,
            MurdokuRules.gestureAction(occupied = false, canEdit = true, canNote = true, longPress = true)
        )
        // nicht notierbar (z. B. Objekt-Zelle): Tap macht nichts
        assertEquals(
            MurdokuRules.CellGesture.NONE,
            MurdokuRules.gestureAction(occupied = false, canEdit = false, canNote = false, longPress = false)
        )
    }
}
