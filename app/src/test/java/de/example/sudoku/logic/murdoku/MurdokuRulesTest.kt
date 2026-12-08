package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuRulesTest {

    @Test
    fun `conflicts markiert doppelte Person in einer Zeile`() {
        // 5x5, Person 1 doppelt in Zeile 0
        val values = IntArray(25)
        values[0] = 1
        values[4] = 1
        val conflicts = MurdokuRules.conflicts(values, 5)
        assertEquals(setOf(0, 4), conflicts)
    }

    @Test
    fun `conflicts markiert doppelte Person in einer Spalte`() {
        val values = IntArray(25)
        values[2] = 3   // Zeile 0, Spalte 2
        values[12] = 3  // Zeile 2, Spalte 2
        val conflicts = MurdokuRules.conflicts(values, 5)
        assertEquals(setOf(2, 12), conflicts)
    }

    @Test
    fun `conflicts ist leer bei gültiger Permutation`() {
        // Person p steht in Zeile p-1, Spalte (p*2) % 5
        val size = 5
        val values = IntArray(25)
        for (p in 1..size) values[(p - 1) * size + (p * 2) % size] = p
        assertTrue(MurdokuRules.conflicts(values, size).isEmpty())
    }

    @Test
    fun `gleiche Person in verschiedener Zeile und Spalte ist kein Zeilen-Spalten-Konflikt`() {
        val values = IntArray(25)
        values[0] = 2  // (0,0)
        values[7] = 2  // (1,2)
        assertTrue(MurdokuRules.conflicts(values, 5).isEmpty())
    }

    @Test
    fun `culprit ist die einzige Person im Gebiet des Opfers`() {
        // 5x5: Opfer p5 auf 23 (4,3), Gebiet 1 = {16, 23}; p4 auf 16 -> Täter p4
        val size = 5
        val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
        val values = IntArray(25).also {
            it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
        }
        assertEquals(4, MurdokuRules.culprit(values, size, regions, 23))
    }

    @Test
    fun `culprit schließt das Opfer über die Person aus, nicht über die Zelle`() {
        // Opfer (p5) steht NICHT auf victimCell (Solver-/Generator-Kontext möglich):
        // Zell-Logik (Fallback, Opfer-Person unbekannt) zählt das Opfer als Täter,
        // personen-basierte Prüfung schließt es aus und findet den echten Täter p4.
        val size = 5
        val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
        val values = IntArray(25).also { it[16] = 5; it[23] = 4 }
        assertEquals(5, MurdokuRules.culprit(values, size, regions, 23))
        assertEquals(4, MurdokuRules.culprit(values, size, regions, 23, victimPerson = 5))
    }

    @Test
    fun `culprit ist -1 wenn nicht eindeutig`() {
        val size = 5
        val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }
        // Teilbelegung: nur Opfer platziert -> noch kein Täter feststellbar
        val partial = IntArray(25).also { it[23] = 5 }
        assertEquals(-1, MurdokuRules.culprit(partial, size, regions, 23))
        // zwei Personen im Opfer-Gebiet (falsch, aber uneindeutig) -> -1
        val two = IntArray(25).also { it[16] = 4; it[22] = 2; it[23] = 5 }
        val regions2 = regions.copyOf().also { it[22] = 1 }
        assertEquals(-1, MurdokuRules.culprit(two, size, regions2, 23))
    }

    @Test
    fun `applyPlacement verschiebt eine Person ohne Dopplung`() {
        val values = MutableList(25) { 0 }.also {
            it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
        }
        // Person 2 von Zelle 7 auf Zelle 8 verschieben
        val moved = MurdokuRules.applyPlacement(values, 8, 2)
        assertEquals(0, moved[7])
        assertEquals(2, moved[8])
        // genau einmal Person 2 auf dem Brett
        assertEquals(1, moved.count { it == 2 })
        // Original unverändert (immutable)
        assertEquals(2, values[7])
    }

    @Test
    fun `toggleMark setzt und entfernt Bit der Person`() {
        var marks = List(25) { 0 }
        assertFalse(MurdokuRules.isMarked(marks, 3, 2))
        marks = MurdokuRules.toggleMark(marks, 3, 2, 25)
        assertTrue(MurdokuRules.isMarked(marks, 3, 2))
        assertFalse(MurdokuRules.isMarked(marks, 3, 1)) // andere Person unberührt
        assertFalse(MurdokuRules.isMarked(marks, 4, 2)) // andere Zelle unberührt
        marks = MurdokuRules.toggleMark(marks, 3, 2, 25)
        assertFalse(MurdokuRules.isMarked(marks, 3, 2))
    }

    @Test
    fun `removeNotesForPerson entfernt alle Notizen der Person auf dem gesamten Brett`() {
        // 5x5, Person 2 (Bit 1) auf mehreren Zellen verteilt.
        val notes = List(25) { 0 }.toMutableList().also {
            it[0] = 2    // weit entfernt
            it[12] = 2   // irgendwo in der Mitte
            it[24] = 3   // Person 2 + Person 1
        }
        val result = MurdokuRules.removeNotesForPerson(notes, 2, 25)
        assertEquals(0, result[0])
        assertEquals(0, result[12])
        assertEquals(1, result[24]) // nur Bit 0 (Person 1) bleibt
        // alle anderen Zellen unverändert (waren 0)
        assertEquals(25, result.size)
    }

    @Test
    fun `removeNotesForPerson lässt Notizen anderer Personen unberührt`() {
        val notes = List(25) { 0 }.toMutableList().also {
            it[3] = 1   // nur Person 1
            it[7] = 4   // nur Person 3
            it[10] = 6  // Person 2 + Person 3
        }
        val result = MurdokuRules.removeNotesForPerson(notes, 2, 25)
        assertEquals(1, result[3])  // Person 1 unberührt
        assertEquals(4, result[7])  // Person 3 unberührt
        assertEquals(4, result[10]) // Person 3 bleibt, Person 2 entfernt
    }

    @Test
    fun `removeNotesForPerson ist no-op wenn keine Notiz gesetzt`() {
        val notes = List(25) { 0 }
        val result = MurdokuRules.removeNotesForPerson(notes, 3, 25)
        assertEquals(notes, result)
    }

    @Test
    fun `clearNote löscht nur die Notiz der Person auf einer Zelle`() {
        val notes = List(25) { 0 }.toMutableList().also {
            it[5] = 3   // Person 1 + Person 2 auf Zelle 5
            it[6] = 2   // Person 2 auf Zelle 6
        }
        val result = MurdokuRules.clearNote(notes, 5, 2, 25)
        assertEquals(1, result[5]) // Person 1 bleibt, Person 2 entfernt
        assertEquals(2, result[6]) // andere Zelle unberührt
    }
}
