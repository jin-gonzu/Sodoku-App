package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Absicherung des per JSON importierten Levels „24-Hour Delivery"
 * (1:1 von murdoku.com übernommen, liegt unter levels/ bzw. assets/levels/):
 * Es muss mit den mitgelieferten Clues und Vorgaben eindeutig lösbar sein, und die
 * gefundene Lösung muss exakt der von der Website entsprechen.
 */
class MurdokuLevelsTest {

    private val level = MurdokuLevelJson.parse(
        File("../levels/puzzle-24h-delivery-easy.json").readText()
    )

    @Test
    fun `Level ist konsistent aufgebaut`() {
        val cells = level.size * level.size
        assertEquals(6, level.size)
        assertEquals(cells, level.regions.size)
        assertEquals(cells, level.givens.size)
        assertEquals(cells, level.objects.size)
        assertEquals(cells, level.solution.size)
        // Die JSON führt 9 Charakter-Einträge, das Grid nutzt Personen 1..6
        assertTrue(level.personNames.size >= level.size)
        assertTrue(level.clueTexts.size >= level.size)
        // Nur das Opfer ist vorgegeben (Viraj, Person 6, auf R4 C6 = Feld 23)
        assertEquals(listOf(23), level.givens.mapIndexedNotNull { i, v -> if (v != 0) i else null })
        assertEquals(6, level.givens[23])
        assertEquals(6, level.victimPerson)
        assertEquals(23, level.victimCell)
        // begehbare Objekte = Stühle, Bett, Teppiche
        val walkableObjects = level.walkable.map { level.objects[it] }.distinct()
        assertTrue(walkableObjects.all { MurdokuObject.entries[it - 1].walkable })
        // blockierte Felder sind nie in walkable und nie begehbar
        level.objects.forEachIndexed { i, o ->
            if (o != 0 && !MurdokuObject.entries[o - 1].walkable) assertFalse(i in level.walkable)
        }
    }

    @Test
    fun `Level hat mit Vorgaben und Clues genau eine Loesung – die Website-Loesung`() {
        val solver = MurdokuSolver(
            size = level.size,
            regions = level.regions.toIntArray(),
            victimCell = level.victimCell,
            givens = level.givens.toIntArray(),
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = level.walkable.toSet()
        )
        val found = solver.findSolutions(2)
        assertFalse(solver.aborted)
        assertEquals(1, found.size)
        assertTrue(found[0].contentEquals(level.solution.toIntArray()))
    }

    @Test
    fun `Loesung erfuellt alle Clues und ist konfliktfrei`() {
        val values = level.solution.toIntArray()
        val objects = level.objects.toIntArray()
        val regions = level.regions.toIntArray()
        level.clues.forEach { clue ->
            assertTrue(
                "Clue verletzt: $clue",
                MurdokuClueEval.holds(clue, values, level.size, regions, level.victimCell, objects)
            )
        }
        assertTrue(MurdokuRules.conflicts(values, level.size).isEmpty())
    }

    @Test
    fun `Objekt-Farben aus der JSON werden geparst (BGR nach RGB)`() {
        val carpet = level.objectColors[MurdokuObject.CARPET.ordinal + 1]
        assertTrue("Teppich-Farben fehlen", carpet != null)
        // obj_color_0_5 = 10874621 (BGR) -> RGB 0xFDEEA5
        assertEquals(0xFDEEA5L, carpet!!.first)
    }

    @Test
    fun `Täter ist Carol (Person 3) – allein mit dem Opfer im Gebiet`() {
        val culprit = MurdokuRules.culprit(
            level.solution.toIntArray(),
            level.size,
            level.regions.toIntArray(),
            level.victimCell
        )
        assertEquals(3, culprit)
    }
}
