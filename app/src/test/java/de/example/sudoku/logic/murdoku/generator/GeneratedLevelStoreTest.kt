package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.model.Difficulty
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratedLevelStoreTest {

    @Test
    fun `speichern laden löschen im Verzeichnis`() {
        val dir = createTempDir()
        try {
            val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 77L, budgetMs = 10_000)
            GeneratedLevelStore.saveTo(dir, level)
            var all = GeneratedLevelStore.loadAll(dir)
            assertEquals(1, all.size)
            assertEquals(level, all[0])

            val level2 = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.HARD, seed = 78L, budgetMs = 10_000)
            GeneratedLevelStore.saveTo(dir, level2)
            all = GeneratedLevelStore.loadAll(dir)
            assertEquals(2, all.size)
            // neueste zuerst (Seed absteigend)
            assertEquals(78L, all[0].seed)

            assertTrue(GeneratedLevelStore.delete(dir, 77L, 5))
            all = GeneratedLevelStore.loadAll(dir)
            assertEquals(1, all.size)
            assertEquals(78L, all[0].seed)
            assertFalse(GeneratedLevelStore.delete(dir, 77L, 5)) // schon weg
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `mehr Objekte pro Gebiet`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 55L, budgetMs = 10_000)
        val objCount = level.objects.count { it != 0 }
        assertTrue("Objektanzahl $objCount außerhalb 1..6 pro Gebiet", objCount >= 1)
        val perRegion = level.regions.groupingBy { it }.eachCount().keys.associateWith { r ->
            level.objects.withIndex().count { it.value != 0 && level.regions[it.index] == r }
        }
        for ((region, count) in perRegion) {
            assertTrue("Gebiet $region hat $count Objekte (max 6)", count in 1..6)
        }
    }
}
