package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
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
}
