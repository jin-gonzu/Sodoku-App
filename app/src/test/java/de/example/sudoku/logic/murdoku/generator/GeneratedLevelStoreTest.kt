package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.model.Difficulty
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
            // beide Level vorhanden (Reihenfolge egal, da Seeds von Best-of-N variieren)
            assertTrue(all.any { it.seed == level.seed })
            assertTrue(all.any { it.seed == level2.seed })

            assertTrue(GeneratedLevelStore.delete(dir, level.seed, 5))
            all = GeneratedLevelStore.loadAll(dir)
            assertEquals(1, all.size)
            assertEquals(level2.seed, all[0].seed)
            assertFalse(GeneratedLevelStore.delete(dir, level.seed, 5)) // schon weg
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `readJson liefert das gespeicherte Level-JSON zurueck`() {
        val dir = createTempDir()
        try {
            val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 79L, budgetMs = 10_000)
            GeneratedLevelStore.saveTo(dir, level)

            val json = GeneratedLevelStore.readJson(dir, level.seed, level.size)
            assertNotNull("readJson lieferte null für gespeichertes Level", json)
            // Roundtrip: Das exportierte JSON dekodiert wieder zum selben Level
            // (damit ist der Fehlerbericht-Export verlustfrei).
            val decoded = Json.decodeFromString<GeneratedMurdokuLevel>(json!!)
            assertEquals(level, decoded)

            assertNull("readJson darf für fehlende Seeds kein JSON liefern",
                GeneratedLevelStore.readJson(dir, 12345L, level.size))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `Möblierungsdichte wie Referenz-Level`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 55L, budgetMs = 10_000)
        val totalCells = level.size * level.size
        val objCount = level.objects.count { it != 0 }
        val carpetCount = level.carpetCells.count { it }
        // Referenz-Level (7×7): 7–49 Objekte, Ø ~19; Mindestens 20 % der Zellen möbliert
        val density = objCount.toDouble() / totalCells
        assertTrue("Objektdichte $density zu niedrig (mindestens 20 % erwartet, $objCount/$totalCells)", density >= 0.20)
        // Teppiche vorhanden (mindestens 1 Zelle)
        assertTrue("Keine Teppich-Zellen vorhanden", carpetCount >= 1)
        // Pro Gebiet mindestens 1 Objekt (kein nackter Raum)
        val perRegion = level.regions.distinct().associateWith { r ->
            level.objects.withIndex().count { it.value != 0 && level.regions[it.index] == r }
        }
        for ((region, count) in perRegion) {
            assertTrue("Gebiet $region hat $count Objekte (mindestens 1 erwartet)", count >= 1)
        }
    }

    @Test
    fun `Mehrzellen-Objekte und Theme-Felder gesetzt`() {
        val multiCellTypes = setOf(
            de.example.sudoku.model.MurdokuObject.BED.ordinal + 1,
            de.example.sudoku.model.MurdokuObject.BED_TOP.ordinal + 1,
            de.example.sudoku.model.MurdokuObject.CAR.ordinal + 1,
            de.example.sudoku.model.MurdokuObject.TABLE.ordinal + 1
        )
        // Die Moeblierung ist RNG-abhaengig: Nicht jeder Seed liefert Mehrzellen-
        // Objekte. Deterministisch ueber eine feste Seed-Reihe suchen statt einen
        // einzelnen Seed zu pinnen (RNG-Drift durch Generator-Paritaets-Aenderungen).
        val level = (55L..62L).asSequence()
            .map { seed ->
                MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = seed, budgetMs = 10_000, themeId = "wohnung")
            }
            .firstOrNull { lvl -> lvl.objects.any { it in multiCellTypes } }
        assertNotNull("Kein Level der Seeds 55-62 mit Mehrzellen-Objekten (Bett/Tisch/Auto)", level)
        assertEquals("wohnung", level!!.themeId)
        assertTrue("roomNames leer", level.roomNames.isNotEmpty())
        assertTrue("carpetCells leer", level.carpetCells.isNotEmpty())
    }
}
