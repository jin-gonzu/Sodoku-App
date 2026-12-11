package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WP34: Level-Katalog (Referenz game/levels.ts) – Sortierung Schwierigkeit→Fläche→Titel,
 * Dedup nach levelId, Filter difficulty/size/status.
 */
class MurdokuLevelCatalogTest {

    private fun level(title: String, size: Int, difficulty: String, seed: Long = -1) = BundledMurdokuLevel(
        title = title, size = size, regions = listOf(0), regionNames = emptyList(),
        objects = emptyList(), names = emptyList(), clueTexts = emptyList(),
        difficulty = difficulty, generatedSeed = seed, generated = seed >= 0
    )

    private val levels = listOf(
        level("Hardes", 6, "hard"),
        level("Leichtes", 4, "easy"),
        level("Mittleres", 4, "medium"),
        level("Eigenes", 5, "easy", seed = 99),
        level("Leichtes", 4, "easy") // Duplikat-Titel, gleiche ID -> dedupliziert
    )

    @Test
    fun `Sortierung - Schwierigkeit, dann Fläche, dann Titel`() {
        val entries = MurdokuLevelCatalog.buildEntries(levels, emptySet(), emptyMap())
        assertEquals(
            listOf("Leichtes", "Eigenes", "Mittleres", "Hardes"),
            entries.map { it.level.title }
        )
    }

    @Test
    fun `Dedup nach levelId - gleiches bundled-Level nur einmal`() {
        val entries = MurdokuLevelCatalog.buildEntries(levels, emptySet(), emptyMap())
        assertEquals(4, entries.size)
        // generiertes Level trägt eigene ID
        assertEquals("gen:99:5", entries.first { it.level.generated }.levelId)
        assertEquals("bundled:Leichtes", entries.first { it.level.title == "Leichtes" }.levelId)
    }

    @Test
    fun `Filter - Schwierigkeit, Größe, Status`() {
        val entries = MurdokuLevelCatalog.buildEntries(
            levels,
            solved = setOf("bundled:Leichtes"),
            bestHints = mapOf("bundled:Leichtes" to 0)
        )
        // nur easy
        assertEquals(
            listOf("Leichtes", "Eigenes"),
            MurdokuLevelCatalog.filterEntries(entries, MurdokuLevelCatalog.Filter(difficulty = "easy")).map { it.level.title }
        )
        // nur 4x4 (Fläche 16)
        assertEquals(
            listOf("Leichtes", "Mittleres"),
            MurdokuLevelCatalog.filterEntries(entries, MurdokuLevelCatalog.Filter(size = 16)).map { it.level.title }
        )
        // nur gelöst
        val solvedOnly = MurdokuLevelCatalog.filterEntries(entries, MurdokuLevelCatalog.Filter(status = MurdokuLevelCatalog.Status.SOLVED))
        assertEquals(listOf("Leichtes"), solvedOnly.map { it.level.title })
        assertTrue(solvedOnly.first().solved)
        assertEquals(0, solvedOnly.first().bestHints) // Solo-Medaille bei 0
        // ungelöst
        assertEquals(
            3,
            MurdokuLevelCatalog.filterEntries(entries, MurdokuLevelCatalog.Filter(status = MurdokuLevelCatalog.Status.UNSOLVED)).size
        )
    }

    @Test
    fun `availableSizes und availableDifficulties blenden Leeres aus`() {
        val entries = MurdokuLevelCatalog.buildEntries(levels, emptySet(), emptyMap())
        assertEquals(listOf(16, 25, 36), MurdokuLevelCatalog.availableSizes(entries))
        assertEquals(listOf("easy", "medium", "hard"), MurdokuLevelCatalog.availableDifficulties(entries))
    }
}
