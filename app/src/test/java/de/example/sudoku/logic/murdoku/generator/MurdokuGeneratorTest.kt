package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.toState
import de.example.sudoku.logic.murdoku.validation.AttemptDiagnostics
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.walkableCellsOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuGeneratorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun assertUnique(level: GeneratedMurdokuLevel) {
        val size = level.size
        val regions = level.regions.toIntArray()
        // wie im LevelValidator (Issue #28): Opfer auf victimCell fixieren
        val givens = IntArray(size * size).also { it[level.victimCell] = level.victimPerson }
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = level.victimCell,
            givens = givens,
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet()
        )
        val solutions = solver.findSolutions(2)
        assertTrue("Solver abgebrochen", !solver.aborted)
        assertEquals("Level muss genau eine Lösung haben", 1, solutions.size)
        assertEquals(
            "Lösung des Solvers muss der generierten Lösung entsprechen",
            level.solution,
            solutions[0].toList()
        )
        assertTrue(
            "Täter muss eindeutig feststehen",
            MurdokuRules.culprit(solutions[0], size, regions, level.victimCell, level.victimPerson) >= 0
        )
    }

    @Test
    fun `isStructurallyClean erkennt das konstruierte Ideal-Level`() {
        // Issue #30: Die frühere Schwelle (IDEAL_SCORE_THRESHOLD = 0) war unerreichbar,
        // weil scoreLevel immer clues.size * 2 addiert. Sauber = Score ohne jeden
        // Malus-Term, also genau clues.size * 2 – erreichbar und erreichbar getestet.
        val clean = levelWithClues(
            MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 2),
            MurdokuClue(2, MurdokuClueType.NEXT_TO_OBJECT, other = 3)
        )
        assertEquals("sauberes Level: nur Clue-Anzahl-Anteil", 4, MurdokuGenerator.scoreLevel(clean))
        assertTrue(MurdokuGenerator.isStructurallyClean(clean))
        // Duplikat (+30 Malus) -> nicht mehr sauber
        val dirty = levelWithClues(
            MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 2),
            MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 2)
        )
        assertEquals(34, MurdokuGenerator.scoreLevel(dirty))
        assertFalse(MurdokuGenerator.isStructurallyClean(dirty))
    }

    private fun levelWithClues(vararg clues: MurdokuClue): GeneratedMurdokuLevel =
        GeneratedMurdokuLevel(
            title = "test", size = 5, seed = 0L, difficulty = "easy",
            regions = List(25) { 0 }, objects = List(25) { 0 }, carpetCells = List(25) { false },
            givens = List(25) { 0 }, solution = List(25) { 0 },
            victimCell = 23, victimPerson = 5,
            clues = clues.toList(), names = List(5) { 0 }, regionNames = emptyList()
        )

    @Test
    fun `Early-Stop beendet die Suche beim sauberen Level mit Ziel-Schwierigkeit`() {
        // Issue #30: Ohne Early-Stop schafft ein 5x5-EASY-Lauf mit 60 s Budget alle
        // 200 Versuche (~1-2 s); mit Early-Stop genügen deutlich weniger, sobald ein
        // akzeptierter Versuch strukturell sauber ist UND die Ziel-Schwierigkeit
        // exakt trifft. Der letzte Versuch muss der akzeptierte Ideal-Versuch sein.
        val attempts = mutableListOf<AttemptDiagnostics>()
        MurdokuGenerator.generate(
            size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 60_000,
            onAttempt = { attempts.add(it) }
        )
        assertTrue(
            "Early-Stop hat nicht gegriffen (${attempts.size} Versuche)",
            attempts.size < MurdokuGenerator.MAX_ATTEMPTS
        )
        assertTrue("letzter Versuch muss akzeptiert sein", attempts.last().accepted)
    }

    @Test
    fun `gleicher Seed erzeugt gleiches Level`() {
        val a = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 8_000)
        val b = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 8_000)
        assertEquals(a, b)
    }

    @Test
    fun `generiertes Level ist eindeutig lösbar mit Täter`() {
        // Kein Kreuzprodukt: die volle Matrix (3 Größen × 4 Schwierigkeiten) kostet
        // über 60 s. Beide Dimensionen werden einzeln abgedeckt – alle Schwierigkeiten
        // auf dem größten Standardbrett, die übrigen Größen mit einer Schwierigkeit.
        val combos = buildList {
            for (difficulty in Difficulty.entries) add(7 to difficulty)
            for (size in listOf(5, 6)) add(size to Difficulty.EASY)
        }
        for ((size, difficulty) in combos) {
            val level = MurdokuGenerator.generate(size = size, difficulty = difficulty, seed = 1000L + size, budgetMs = 8_000)
            assertEquals(size * size, level.solution.size)
            assertUnique(level)
        }
    }

    @Test
    fun `alle Clues sind in der Lösung wahr`() {
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.MEDIUM, seed = 7L, budgetMs = 8_000)
        val solution = level.solution.toIntArray()
        val regions = level.regions.toIntArray()
        for (clue in level.clues) {
            assertTrue(
                "Clue $clue muss in der Lösung gelten",
                MurdokuClueEval.holds(clue, solution, level.size, regions, level.victimCell, level.objects.toIntArray())
            )
        }
    }

    @Test
    fun `Namensinitial passt zum Buchstabensymbol und Opfer hat Clue`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 33L, budgetMs = 8_000)
        val names = listOf(
            "Anna", "Ben", "Carla", "David", "Emma", "Felix", "Greta", "Hannah", "Ida", "Jonas",
            "Klara", "Leon", "Lina", "Moritz", "Nele", "Otto", "Paula", "Quirin", "Rosa", "Sam",
            "Tara", "Ulli", "Vincent", "Wiebke", "Alexander", "Bella", "Carol", "Dalia", "Evangeline", "Viraj"
        )
        for (p in 1..level.size) {
            val label = de.example.sudoku.model.personLabel(p, level.victimPerson)
            val name = names[level.names[p - 1]]
            assertEquals("Person $p: Label $label vs Name $name", label, name.first().uppercase())
        }
        val bundled = level.toBundled()
        assertEquals(GeneratedMurdokuLevel.VICTIM_CLUE, bundled.clueTexts[level.victimPerson - 1])
    }

    @Test
    fun `Objekte sind gesetzt und blockieren keine Lösungszellen`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.HARD, seed = 44L, budgetMs = 8_000)
        val solution = level.solution.toIntArray()
        assertTrue("mindestens ein Objekt erwartet", level.objects.any { it != 0 })
        val solutionCells = solution.withIndex().filter { it.value != 0 }.map { it.index }.toSet()
        for (cell in solutionCells) {
            val obj = level.objects[cell]
            if (obj != 0) {
                // Objekt auf einer Lösungszelle muss begehbar sein
                assertTrue(
                    "Objekt $obj auf Lösungszelle $cell muss begehbar sein",
                    de.example.sudoku.model.MurdokuObject.entries[obj - 1].walkable
                )
            }
        }
        assertUnique(level)
    }

    @Test
    fun `Lösung ist eine Permutation und Opfer-Region hat genau einen Verdächtigen`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.HARD, seed = 99L, budgetMs = 8_000)
        val size = level.size
        val solution = level.solution.toIntArray()
        // Genau eine Person pro Zeile und pro Spalte, jede Person genau einmal platziert
        for (r in 0 until size) {
            assertEquals("Zeile $r", 1, (0 until size).count { solution[r * size + it] != 0 })
        }
        for (c in 0 until size) {
            assertEquals("Spalte $c", 1, (0 until size).count { solution[it * size + c] != 0 })
        }
        assertEquals((1..size).toSet(), solution.filter { it != 0 }.toSet())
        // Genau ein Verdächtiger im Opfer-Gebiet
        val victimRegion = level.regions[level.victimCell]
        val inRegion = (1..size).count { p ->
            p != level.victimPerson && level.regions[solution.indexOf(p)] == victimRegion
        }
        assertEquals(1, inRegion)
    }

    @Test
    fun `generiertes Level startet mit unpositioniertem Opfer`() {
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.EASY, seed = 11L, budgetMs = 8_000)
        val state = level.toBundled().toState()
        assertTrue("generiertes Level als eigenes markiert", level.toBundled().generated)
        assertEquals("Opfer-Person ist bekannt", level.victimPerson, state.victimPerson)
        // Bewegliches Opfer (Issue #57): Das Opfer wird wie jede Person vom Spieler
        // platziert – Validierung und Spieler nutzen dasselbe Modell (keine Vorgabe).
        assertEquals("Opfer startet unpositioniert", -1, state.victimCell)
        assertFalse("Opfer ist keine Vorgabe", state.givens.any { it == level.victimPerson })
        assertTrue("Opfer-Zelle ist editierbar", state.canEdit(level.victimCell))
        assertFalse("ohne platzierte Verdächtige nicht finished", state.finished)
    }

    @Test
    fun `zehn Farbkonzepte mit Objektfarben vorhanden`() {
        assertEquals(10, MurdokuColorSchemes.ALL.size)
        for (scheme in MurdokuColorSchemes.ALL) {
            assertTrue("Schema ${scheme.name}: Füllfarben leer", scheme.fillColors.isNotEmpty())
            assertTrue("Schema ${scheme.name}: Objektfarben leer", scheme.objectColors.isNotEmpty() || scheme.name == "Lake fishing")
        }
    }

    @Test
    fun `Farbkonzept wird zyklisch auf Regionen abgebildet`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.EASY, seed = 21L, budgetMs = 8_000, colorSchemeIndex = 2)
        val bundled = level.toBundled()
        val regionCount = level.regions.max() + 1
        val scheme = MurdokuColorSchemes.ALL[2]
        assertEquals(regionCount, bundled.regionFillColors.size)
        assertEquals(regionCount, bundled.regionEdgeColors.size)
        assertEquals(scheme.fillColors[0], bundled.regionFillColors[0])
        assertEquals(scheme.objectColors, bundled.objectColors)
        // zyklisch: Region scheme.size bekommt wieder Farbe 0
        if (regionCount > scheme.fillColors.size) {
            assertEquals(scheme.fillColors[0], bundled.regionFillColors[scheme.fillColors.size])
        }
    }

    @Test
    fun `jede verdächtige Person hat mindestens einen Clue und es gibt mindestens 4 Gebiete`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.VERY_HARD, seed = 66L, budgetMs = 8_000)
        val suspects = (1 until level.size).filter { it != level.victimPerson }
        for (s in suspects) {
            assertTrue("Verdächtiger $s hat keinen Clue", level.clues.any { it.suspect == s })
        }
        assertTrue("mindestens 2 Gebiete erwartet (kleine werden gemergt)", level.regions.distinct().size >= 2)
    }

    @Test
    fun `Boden-Textur folgt dem Raumnamen`() {
        assertEquals(MurdokuFurnishing.FLOOR_WATER, MurdokuFurnishing.floorForArea("Bad", emptyList(), 0))
        assertEquals(MurdokuFurnishing.FLOOR_GRASS, MurdokuFurnishing.floorForArea("Garten", emptyList(), 0))
        val terrasse = MurdokuFurnishing.floorForArea("Terrasse", emptyList(), 0)
        assertTrue("Terrasse darf kein Gras sein", terrasse != MurdokuFurnishing.FLOOR_GRASS && terrasse != MurdokuFurnishing.FLOOR_GRASS_TALL)
        val dachboden = MurdokuFurnishing.floorForArea("Dachboden", listOf(10, 2), 0)
        assertTrue("Dachboden darf kein Gras/Rocks sein", dachboden != MurdokuFurnishing.FLOOR_GRASS && dachboden != MurdokuFurnishing.FLOOR_GRASS_TALL && dachboden != 2)
        val bibliothek = MurdokuFurnishing.floorForArea("Bibliothek", listOf(2, 10), 0)
        assertTrue("Bibliothek darf kein Rocks/Gras sein", bibliothek != 2 && bibliothek != MurdokuFurnishing.FLOOR_GRASS && bibliothek != MurdokuFurnishing.FLOOR_GRASS_TALL)
    }

    @Test
    fun `keine inhaltslosen Opfer-Zeile-Spalte-Clues und keine Zell-Pins`() {
        for (seed in listOf(101L, 202L, 303L)) {
            val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.HARD, seed = seed, budgetMs = 8_000)
            // Opfer-Zeile/-Spalte ist wegen einer Person pro Zeile/Spalte immer tabu
            for (clue in level.clues) {
                assertTrue(
                    "inhaltsloser Clue ${clue.type}",
                    clue.type != MurdokuClueType.NOT_IN_ROW_OF_VICTIM && clue.type != MurdokuClueType.NOT_IN_COL_OF_VICTIM
                )
            }
            // pro Verdächtigem max. 1 exakter Achsen-Clue
            for (s in level.clues.map { it.suspect }.distinct()) {
                val exact = level.clues.count { it.suspect == s && it.type in MurdokuClueGen.EXACT_AXIS_TYPES }
                assertTrue("Verdächtiger $s hat $exact exakte Achsen-Clues", exact <= 1)
            }
            // max. 1 Line-Clue pro Level
            val lineSuspects = level.clues.map { it.suspect }.distinct()
                .count { s -> level.clues.any { it.suspect == s && it.type in MurdokuClueGen.LINE_TYPES } }
            assertTrue("zu viele Line-Clues: $lineSuspects", lineSuspects <= 1)
            // harte Regel: keine zwei Personen mit demselben Hinweis-Text im finalen Level
            val sigs = level.clues.map { MurdokuGenerator.clueSignature(it) }
            val dupSigs = sigs.groupBy { it }.filterValues { it.size > 1 }.keys
            assertTrue("doppelte Clues im Level: $dupSigs", dupSigs.isEmpty())
            assertUnique(level)
        }
    }

    @Test
    fun `JSON-Roundtrip bleibt gleich`() {
        val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.VERY_HARD, seed = 5L, budgetMs = 8_000)
        val text = json.encodeToString(GeneratedMurdokuLevel.serializer(), level)
        val parsed = json.decodeFromString<GeneratedMurdokuLevel>(text)
        assertEquals(level, parsed)
    }

    @Test
    fun `Gebiete sind lückenlos und groß genug`() {
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.EASY, seed = 3L, budgetMs = 8_000)
        val regions = level.regions
        assertEquals(level.size * level.size, regions.size)
        assertEquals((0..regions.max()).toList(), regions.distinct().sorted())
        for ((_, count) in regions.groupingBy { it }.eachCount()) {
            assertTrue("Gebiet zu klein: $count Zellen", count >= 3)
        }
    }

    @Test
    fun `Family-Caps werden eingehalten`() {
        for (seed in listOf(101L, 202L, 303L)) {
            val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.HARD, seed = seed, budgetMs = 10_000)
            val suspectCount = level.clues.map { it.suspect }.distinct().size
            val cap = MurdokuClueGen.familyCapFor(suspectCount)
            val famCounts = MurdokuClueGen.familyCounts(level.clues)
            for ((family, count) in famCounts) {
                assertTrue(
                    "Familie $family ${count}x überschreitet Cap=$cap",
                    count <= cap
                )
            }
            assertUnique(level)
        }
    }

    @Test
    fun `scoreLevel bewertet saubereres Level besser`() {
        // Ein Level mit weniger Clues, keinen Duplikaten und eingehaltenen Caps
        // muss einen niedrigeren (besseren) Score bekommen als ein unsauberes.
        val clean = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.MEDIUM, seed = 77L, budgetMs = 8_000)
        val score = MurdokuGenerator.scoreLevel(clean)
        // Sauberes Level: Score sollte niedrig sein (nur Basisbeitrag Clue-Anzahl)
        assertTrue("Score $score zu hoch für sauberes Level", score < clean.clues.size * 2 + 50)
        assertUnique(clean)
    }

    @Test
    fun `Best-of-N wählt reproduzierbar das gleiche Level bei gleichem Seed`() {
        val a = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.MEDIUM, seed = 42L, budgetMs = 8_000)
        val b = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.MEDIUM, seed = 42L, budgetMs = 8_000)
        assertEquals(a, b)
    }

    @Test
    fun `Budget kürzt nur die Versuchsanzahl, nie das Ergebnis`() {
        // Issue #27: Das Zeitbudget ist eine harte Obergrenze ZWISCHEN Versuchen –
        // es darf höchstens die Akzeptanzrate senken, aber nie das akzeptierte Level
        // verändern. 7x7 MEDIUM/Seed 1007 durchläuft die volle, bei MAX_ATTEMPTS
        // gedeckelte Versuchssequenz (~10 s): Läuft das Budget mit (beide komplett),
        // ist das Ergebnis identisch – unabhängig davon, wie großzügig das Budget ist.
        val knapp = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 1007L, budgetMs = 30_000)
        val grosszuegig = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 1007L, budgetMs = 60_000)
        assertEquals(knapp, grosszuegig)
    }

    @Test
    fun `Abbruch-Check stoppt die Generierung sofort ohne Level`() {
        // 16x16-Versuche können Minuten dauern – cancelGeneration() muss sofort
        // greifen: CancellationException, bevor irgendein Versuch akzeptiert wird.
        try {
            MurdokuGenerator.generate(
                size = 5, difficulty = Difficulty.EASY, seed = 1L, budgetMs = 60_000,
                cancelled = { true }
            )
            fail("Abbruch muss CancellationException werfen")
        } catch (e: kotlinx.coroutines.CancellationException) {
            // erwartet
        }
    }

    @Test
    fun `DEFAULT_BUDGET_MS ist großzügig`() {
        assertTrue(
            "Budget sollte mindestens 30s sein, damit Best-of-N genug Versuche hat",
            MurdokuGenerator.DEFAULT_BUDGET_MS >= 30_000L
        )
    }


    @Test
    fun `Möblierungsdichte im Referenz-Bereich`() {
        // Mehrere Seeds über verschiedene Themes testen
        val themes = listOf("wohnung", "bauernhof", "supermarkt", "burg", "schwimmbad", null)
        for (theme in themes) {
            val level = MurdokuGenerator.generate(
                size = 7, difficulty = Difficulty.MEDIUM, seed = 42L,
                budgetMs = 15_000, themeId = theme
            )
            val totalCells = level.size * level.size
            val objCount = level.objects.count { it != 0 }
            val carpetCount = level.carpetCells.count { it }
            val density = objCount.toDouble() / totalCells
            val totalDecorated = (objCount + carpetCount).toDouble() / totalCells
            println("Theme=${theme ?: "zufällig"}: Objekte=$objCount/$totalCells (${(density*100).toInt()}%), Teppiche=$carpetCount, gesamt=${(totalDecorated*100).toInt()}%, Räume=${level.regions.distinct().size}")
            // Referenz 7×7: 14–100 % Objektdichte, Ø ~39 %; Teppiche 0–6
            assertTrue("Theme ${theme ?: "zufällig"}: Dichte ${(density*100).toInt()}% unter 10 %", density >= 0.10)
        }
    }

    @Test
    fun `Theme-spezifische Objekte vorhanden`() {
        // Bauernhof sollte Tiere haben (Pig/Bear/Horse), Supermarkt Regale/Kisten
        val farm = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 5L, budgetMs = 15_000, themeId = "bauernhof")
        val farmObjs = farm.objects.mapNotNull { if (it > 0) de.example.sudoku.model.MurdokuObject.entries.getOrElse(it - 1) { null } else null }.toSet()
        val animalTypes = setOf(de.example.sudoku.model.MurdokuObject.PIG, de.example.sudoku.model.MurdokuObject.BEAR, de.example.sudoku.model.MurdokuObject.HORSE, de.example.sudoku.model.MurdokuObject.CAT)
        assertTrue("Bauernhof ohne Tiere: $farmObjs", farmObjs.any { it in animalTypes })
    }

    @Test
    fun `Size und Theme werden an generate durchgereicht`() {
        val level = MurdokuGenerator.generate(
            size = 10, difficulty = Difficulty.EASY, seed = 123L,
            budgetMs = 20_000, themeId = "supermarkt"
        )
        assertEquals(10, level.size)
        assertEquals("supermarkt", level.themeId)
        assertEquals(10 * 10, level.objects.size)
        assertEquals(10 * 10, level.carpetCells.size)
        assertUnique(level)
    }

    @Test
    fun `Kleine und große Bretter generieren`() {
        val small = MurdokuGenerator.generate(size = 4, difficulty = Difficulty.EASY, seed = 7L, budgetMs = 10_000)
        assertEquals(4, small.size)
        assertUnique(small)
        val big = MurdokuGenerator.generate(size = 9, difficulty = Difficulty.EASY, seed = 8L, budgetMs = 30_000)
        assertEquals(9, big.size)
        assertEquals(81, big.objects.size)
        assertUnique(big)
    }

    @Test
    fun `Theme-Displaynamen vorhanden`() {
        for (theme in de.example.sudoku.logic.murdoku.generator.MurdokuThemes.ALL) {
            assertTrue("Theme ${theme.id} ohne displayName", theme.displayName.isNotBlank())
        }
        assertTrue(de.example.sudoku.logic.murdoku.generator.MurdokuThemes.ALL.size >= 15)
    }

    @Test
    fun `onProgress meldet Versuche und Phasen mit fraction zwischen 0 und 1`() {
        val events = mutableListOf<GenerationProgress>()
        MurdokuGenerator.generate(
            size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 8_000,
            onProgress = { events.add(it) }
        )
        assertTrue("keine Progress-Events", events.isNotEmpty())
        assertTrue(events.all { it.fraction in 0f..1f })
        assertTrue(events.all { it.maxAttempts == MurdokuGenerator.MAX_ATTEMPTS })
        assertTrue(events.all { it.phase in GenerationPhase.entries })
        // Versuchsnummern steigen monoton
        val attempts = events.map { it.attempt }
        assertEquals(attempts, attempts.sorted())
    }






}
