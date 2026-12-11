package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * WP29: autoPlaceVictim (Referenz useGameSession.ts) – das Opfer wird
 * automatisch gesetzt, sobald genau eine begehbare, freie, nicht gekreuzte
 * Zelle übrig ist.
 */
class MurdokuAutoVictimTest {

    private val size = 4
    private val cells = size * size
    private val allWalkable = (0 until cells).toSet()

    @Test
    fun `genau eine freie begehbare Zelle - Opfer landet dort`() {
        // p1..p3 platziert, p4 (Opfer) nicht: freie Zellen = 4,8,12 minus eine
        val values = MutableList(cells) { 0 }.also {
            it[0] = 1; it[5] = 2; it[10] = 3
        }
        // alle freien Zellen ausser 12 gekreuzt -> einzige freie Zelle ist 12
        var marks = List(cells) { 0 }
        for (c in (0 until cells) - setOf(0, 5, 10, 12)) marks = MurdokuRules.toggleCross(marks, c, size, cells)
        assertEquals(12, MurdokuRules.autoVictimCell(values, marks, size, allWalkable, victimPerson = 4))
    }

    @Test
    fun `mehrere freie Zellen - noch kein Auto-Platzieren`() {
        val values = MutableList(cells) { 0 }.also { it[0] = 1 }
        assertEquals(-1, MurdokuRules.autoVictimCell(values, List(cells) { 0 }, size, allWalkable, victimPerson = 4))
    }

    @Test
    fun `Opfer schon platziert - kein Auto-Platzieren`() {
        val values = MutableList(cells) { 0 }.also { it[15] = 4 }
        assertEquals(-1, MurdokuRules.autoVictimCell(values, List(cells) { 0 }, size, allWalkable, victimPerson = 4))
    }

    @Test
    fun `letzte freie Zelle ist nicht begehbar - kein Auto-Platzieren`() {
        // walkable ohne Zelle 15: freie begehbare Zellen existieren -> -1
        val values = MutableList(cells) { 0 }.also { it[0] = 1; it[5] = 2; it[10] = 3 }
        val walkable = allWalkable - 15
        assertEquals(-1, MurdokuRules.autoVictimCell(values, List(cells) { 0 }, size, walkable, victimPerson = 4))
    }

    @Test
    fun `freie Zelle ist gekreuzt - zaehlt nicht als frei`() {
        val values = MutableList(cells) { 0 }.also { it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 0 }
        var marks = List(cells) { 0 }
        // alle freien Zellen (4,8,12) gekreuzt -> keine freie mehr -> -1
        for (c in listOf(4, 8, 12)) marks = MurdokuRules.toggleCross(marks, c, size, cells)
        assertEquals(-1, MurdokuRules.autoVictimCell(values, marks, size, allWalkable, victimPerson = 4))
    }

    @Test
    fun `kein Opfer im Level (victimPerson 0) - deaktiviert`() {
        assertEquals(-1, MurdokuRules.autoVictimCell(List(cells) { 0 }, List(cells) { 0 }, size, allWalkable, victimPerson = 0))
    }
}
