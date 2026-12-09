package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.difficulty.DifficultyAnalyzer
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.logic.murdoku.toState
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.walkableCellsOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests des Generators nach dem Umbau auf Referenz-Parität (Tighten → Eindeutigkeit
 * → Loosen → Anker/Caps, Best-of-N mit Ideal-Stop und Soft-Deadline, ehrliche
 * Rang-Labels). Lange Best-of-N-Läufe bewusst klein und mit engem Budget.
 */
class MurdokuGeneratorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun assertUnique(level: GeneratedMurdokuLevel) {
        val size = level.size
        val regions = level.regions.toIntArray()
        // Wie die Eindeutigkeits-Verifikation im Generator: bewegliches Opfer,
        // Merkmale und Brett-Features muessen mitgegeben werden, sonst sind
        // Trait-/Fenster-/Auen-Clues im Solver unbewertbar.
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = level.victimCell,
            givens = IntArray(size * size),
            clues = level.clues,
            objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet(),
            victimPerson = level.victimPerson,
            attributes = level.attributes.toIntArray(),
            features = de.example.sudoku.model.MurdokuBoardFeatures(
                windows = level.windows.toBooleanArray(),
                outsideRegions = level.outsideRegions.toBooleanArray()
            )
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

    /** Start-Domain eines Verdächtigen unter NUR seinen eigenen Clues (Anker-Definition). */
    private fun ownDomain(level: GeneratedMurdokuLevel, suspect: Int): Int {
        val size = level.size
        val regions = level.regions.toIntArray()
        val objects = level.objects.toIntArray()
        val own = level.clues.filter { it.suspect == suspect }
        val walkable = walkableCellsOf(level.objects).toSet()
        val values = IntArray(size * size)
        val personCell = IntArray(size + 1) { -1 }
        var n = 0
        for (cell in 0 until size * size) {
            val obj = objects[cell]
            if (obj != 0 && cell !in walkable) continue
            values[cell] = suspect
            personCell[suspect] = cell
            if (own.none {
                    MurdokuClueEval.violated(
                        it, values, size, regions, level.victimCell, objects, personCell, level.victimPerson
                    )
                }
            ) n++
            values[cell] = 0
            personCell[suspect] = -1
        }
        return n
    }

    // --- reine Funktionen ----------------------------------------------------

    @Test
    fun `scoreLevel ist 0 für sauberes Level und bestraft Duplikate`() {
        val clean = levelWithClues(
            MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 2),
            MurdokuClue(2, MurdokuClueType.NEXT_TO_OBJECT, other = 3)
        )
        assertEquals(0, MurdokuGenerator.scoreLevel(clean))
        assertTrue(MurdokuGenerator.isStructurallyClean(clean))
        // Duplikat (+30 Malus) -> nicht mehr sauber
        val dirty = levelWithClues(
            MurdokuClue(1, MurdokuClueType.NOT_IN_AREA, other = 2),
            MurdokuClue(2, MurdokuClueType.NOT_IN_AREA, other = 2)
        )
        assertEquals(30, MurdokuGenerator.scoreLevel(dirty))
        assertTrue(!MurdokuGenerator.isStructurallyClean(dirty))
    }

    @Test
    fun `wantHardClues ist die 60-Prozent-Mehrheit der Verdächtigen`() {
        assertEquals(2, MurdokuGenerator.wantHardClues((1..3).map { MurdokuClue(it, MurdokuClueType.IN_AREA, other = 0) }))
        assertEquals(4, MurdokuGenerator.wantHardClues((1..6).map { MurdokuClue(it, MurdokuClueType.IN_AREA, other = 0) }))
    }

    @Test
    fun `softDeadlineMs ist die Hälfte des Budgets, mindestens 5s (nur vom Budget gedeckelt)`() {
        assertEquals(30_000L, MurdokuGenerator.softDeadlineMs(60_000L))
        assertEquals(3_000L, MurdokuGenerator.softDeadlineMs(3_000L))
        assertEquals(5_000L, MurdokuGenerator.softDeadlineMs(8_000L))
        assertEquals(60_000L, MurdokuGenerator.softDeadlineMs(120_000L))
    }

    private fun levelWithClues(vararg clues: MurdokuClue): GeneratedMurdokuLevel =
        GeneratedMurdokuLevel(
            title = "test", size = 5, seed = 0L, difficulty = "easy",
            regions = List(25) { 0 }, objects = List(25) { 0 }, carpetCells = List(25) { false },
            givens = List(25) { 0 }, solution = List(25) { 0 },
            victimCell = 23, victimPerson = 5,
            clues = clues.toList(), names = List(5) { 0 }, regionNames = emptyList()
        )

    // --- Generierung ---------------------------------------------------------

    @Test
    fun `gleicher Seed erzeugt gleiches Level`() {
        val a = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 8_000)
        val b = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 42L, budgetMs = 8_000)
        assertEquals(a, b)
    }

    @Test
    fun `generiertes Level ist eindeutig lösbar mit Täter`() {
        val combos = buildList {
            add(7 to Difficulty.EASY)
            add(6 to Difficulty.MEDIUM)
            add(5 to Difficulty.HARD)
        }
        for ((size, difficulty) in combos) {
            val level = MurdokuGenerator.generate(size = size, difficulty = difficulty, seed = 1000L + size, budgetMs = 12_000)
            assertEquals(size * size, level.solution.size)
            assertUnique(level)
        }
    }

    @Test
    fun `alle Clues sind in der Lösung wahr und Struktur-Regeln gelten`() {
        for (seed in listOf(101L, 202L)) {
            val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.HARD, seed = seed, budgetMs = 12_000)
            val solution = level.solution.toIntArray()
            val regions = level.regions.toIntArray()
            for (clue in level.clues) {
                assertTrue(
                    "Clue $clue muss in der Lösung gelten",
                    MurdokuClueEval.holds(clue, solution, level.size, regions, level.victimCell, level.objects.toIntArray())
                )
            }
            // pro Verdächtigem max. 1 exakter Achsen-Clue
            for (s in level.clues.map { it.suspect }.distinct()) {
                val exact = level.clues.count { it.suspect == s && it.type in MurdokuClueGen.EXACT_AXIS_TYPES }
                assertTrue("Verdächtiger $s hat $exact exakte Achsen-Clues", exact <= 1)
            }
            // max. 1 Line-Clue-Verdächtiger pro Level
            val lineSuspects = level.clues.map { it.suspect }.distinct()
                .count { s -> level.clues.any { it.suspect == s && it.type in MurdokuClueGen.LINE_TYPES } }
            assertTrue("zu viele Line-Clues: $lineSuspects", lineSuspects <= 1)
            // keine doppelten Hinweis-Texte
            val sigs = level.clues.map { MurdokuGenerator.clueSignature(it) }
            val dupSigs = sigs.groupBy { it }.filterValues { it.size > 1 }.keys
            assertTrue("doppelte Clues im Level: $dupSigs", dupSigs.isEmpty())
            // Family-Caps hart eingehalten (Cap-Reparatur im Loosen)
            val suspectCount = level.clues.map { it.suspect }.distinct().size
            val cap = MurdokuClueGen.familyCapFor(suspectCount)
            for ((family, count) in MurdokuClueGen.familyCounts(level.clues)) {
                assertTrue("Familie $family ${count}x überschreitet Cap=$cap", count <= cap)
            }
            assertUnique(level)
        }
    }

    @Test
    fun `EASY erfüllt die Easy-Regeln der Referenz`() {
        // Rang <= 2, Opfer wird zuletzt platziert, höchstens 1 Anker.
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.EASY, seed = 11L, budgetMs = 8_000)
        assertEquals("ehrliches Label für Easy", "easy", level.difficulty)
        val outcome = HumanSolver.solve(
            size = level.size, regions = level.regions.toIntArray(), victimCell = -1,
            victimPerson = level.victimPerson, givens = IntArray(level.size * level.size),
            clues = level.clues, objects = level.objects.toIntArray(),
            walkable = walkableCellsOf(level.objects).toSet(), stepLimit = 250,
            features = de.example.sudoku.model.MurdokuBoardFeatures(
                windows = level.windows.toBooleanArray(),
                outsideRegions = level.outsideRegions.toBooleanArray()
            )
        )
        assertEquals(HumanSolveResult.FULLY_SOLVABLE, outcome.result)
        assertTrue(
            "Easy darf höchstens Rang 2 brauchen",
            DifficultyAnalyzer.techniqueRank(outcome.metrics) <= 2
        )
        // Opfer zuletzt: letzte PLACE-Schritte – Opfer nach allen Verdächtigen
        val victimPerson = level.victimPerson
        val places = outcome.steps.withIndex().filter { it.value.kind == DeductionKind.PLACE }
        val lastSuspectAt = places.lastOrNull { it.value.affectedPerson != victimPerson }?.index ?: -1
        val victimAt = places.lastOrNull { it.value.affectedPerson == victimPerson }?.index ?: Int.MAX_VALUE
        assertTrue("Opfer muss zuletzt platziert werden (victimAt=$victimAt, lastSuspectAt=$lastSuspectAt)", victimAt > lastSuspectAt)
        // Anker: höchstens 1 Verdächtiger mit Start-Domain 1
        val suspects = level.clues.map { it.suspect }.distinct()
        val anchors = suspects.count { ownDomain(level, it) == 1 }
        assertTrue("zu viele Anker im Easy-Level: $anchors", anchors <= 1)
    }

    @Test
    fun `ehrliches Schwierigkeits-Label folgt dem tatsächlichen Rang`() {
        // Der Schwierigkeits-Tag muss der ehrlichen Klasse des Lösungswegs entsprechen
        // (honestTierOf) – Hard-Ziele dürfen zusätzlich über die Komposition erfüllt werden.
        for (difficulty in listOf(Difficulty.EASY, Difficulty.MEDIUM)) {
            val level = MurdokuGenerator.generate(size = 5, difficulty = difficulty, seed = 77L, budgetMs = 8_000)
            val outcome = HumanSolver.solve(
                size = level.size, regions = level.regions.toIntArray(), victimCell = -1,
                victimPerson = level.victimPerson, givens = IntArray(level.size * level.size),
                clues = level.clues, objects = level.objects.toIntArray(),
                walkable = walkableCellsOf(level.objects).toSet(), stepLimit = 250,
                features = de.example.sudoku.model.MurdokuBoardFeatures(
                    windows = level.windows.toBooleanArray(),
                    outsideRegions = level.outsideRegions.toBooleanArray()
                )
            )
            val honest = MurdokuGenerator.honestTierOf(difficulty, outcome.metrics, level.clues)
            assertEquals(
                "Tag muss der ehrlichen Klasse folgen",
                honest,
                when (level.difficulty) {
                    "easy" -> Difficulty.EASY
                    "medium" -> Difficulty.MEDIUM
                    "hard" -> Difficulty.HARD
                    else -> Difficulty.VERY_HARD
                }
            )
        }
    }

    @Test
    fun `Namensinitial passt zum Buchstabensymbol und Opfer hat Clue`() {
        val level = MurdokuGenerator.generate(size = 7, difficulty = Difficulty.MEDIUM, seed = 33L, budgetMs = 12_000)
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
    fun `generiertes Level startet mit unpositioniertem Opfer`() {
        val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 11L, budgetMs = 8_000)
        val state = level.toBundled().toState()
        assertTrue("generiertes Level als eigenes markiert", level.toBundled().generated)
        assertEquals("Opfer-Person ist bekannt", level.victimPerson, state.victimPerson)
        assertEquals("Opfer startet unpositioniert", -1, state.victimCell)
    }

    @Test
    fun `Gebiete sind lückenlos und groß genug`() {
        val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.EASY, seed = 3L, budgetMs = 8_000)
        val regions = level.regions
        assertEquals(level.size * level.size, regions.size)
        assertEquals((0..regions.max()).toList(), regions.distinct().sorted())
        for ((_, count) in regions.groupingBy { it }.eachCount()) {
            assertTrue("Gebiet zu klein: $count Zellen", count >= 3)
        }
    }

    @Test
    fun `JSON-Roundtrip bleibt gleich`() {
        val level = MurdokuGenerator.generate(size = 5, difficulty = Difficulty.MEDIUM, seed = 5L, budgetMs = 8_000)
        val text = json.encodeToString(GeneratedMurdokuLevel.serializer(), level)
        val parsed = json.decodeFromString<GeneratedMurdokuLevel>(text)
        assertEquals(level, parsed)
    }

    @Test
    fun `Theme-spezifische Objekte vorhanden`() {
        // Bauernhof sollte Tiere haben (Pig/Bear/Horse/Cat), sofern ein Stall-Raum
        // gezogen wurde – Best-of-N wählt den Versuch, nicht das Theme-Kit. Über
        // mehrere Seeds (deterministisch) muss ein Tier-Level dabei sein; EASY
        // stoppt früh und ist schnell.
        val animalTypes = setOf(
            de.example.sudoku.model.MurdokuObject.PIG, de.example.sudoku.model.MurdokuObject.BEAR,
            de.example.sudoku.model.MurdokuObject.HORSE, de.example.sudoku.model.MurdokuObject.CAT
        )
        var found = false
        for (seed in 5L..12L) {
            val farm = try {
                MurdokuGenerator.generate(size = 7, difficulty = Difficulty.EASY, seed = seed, budgetMs = 8_000, themeId = "bauernhof")
            } catch (e: MurdokuGenerator.GenerationException) {
                // Nicht jeder Seed liefert im Budget ein eindeutiges Level
                // (RNG-Drift) – wie beim Aufrufer ueber einen neuen Seed neu starten.
                continue
            }
            val farmObjs = farm.objects.mapNotNull { if (it > 0) de.example.sudoku.model.MurdokuObject.entries.getOrElse(it - 1) { null } else null }.toSet()
            if (farmObjs.any { it in animalTypes }) {
                found = true
                break
            }
        }
        assertTrue("kein Bauernhof-Level mit Tieren dabei", found)
    }

    @Test
    fun `Brett-Clues fuer Hard sind wahr und das Prune haelt nur Benoetigte`() {
        // Referenz: trueBoardClues/offerHardBoardClues/pruneClues – Hard-Leveln wird
        // vorab ein Angebot wahrer Brett-Clues mitgegeben; das Prune wirft jeden,
        // den das Raetsel nicht braucht. Die uebrig bleibenden muessen in der
        // Loesung gelten (alle sind per trueBoardClues wahr) und das Level bleibt
        // eindeutig und vollstaendig logisch loesbar.
        val level = MurdokuGenerator.generate(size = 6, difficulty = Difficulty.HARD, seed = 1234L, budgetMs = 15_000)
        val solution = level.solution.toIntArray()
        val regions = level.regions.toIntArray()
        val objects = level.objects.toIntArray()
        val boardClues = level.clues.filter { it.isBoardClue }
        for (clue in boardClues) {
            assertTrue(
                "Brett-Clue $clue muss in der Loesung gelten",
                MurdokuClueEval.holds(clue, solution, level.size, regions, level.victimCell, objects)
            )
        }
        // Nur die beiden bekannten Brett-Clue-Typen sind zulaessig
        assertTrue(
            boardClues.all {
                it.type == MurdokuClueType.PERSONS_ON_OBJECT || it.type == MurdokuClueType.EMPTY_AREAS
            }
        )
        assertUnique(level)
    }

    @Test
    fun `keine Anker- oder Koordinaten-Clues in generierten Leveln`() {
        // Referenz (Generator.ts candidatesFor): Objekt-Clues sind ausschliesslich
        // TYBASIERT (onObject/nearObject/sameLineAsObject/directionFromObject/...);
        // Koordinaten-Anker („neben dem Regal bei Zeile 4, Spalte 5“) werden
        // ausdruecklich abgelehnt. Entsprechend duerfen diese Typen NIE generiert
        // werden (die Praedikate bleiben fuer gebuendelte Alt-Level im Modell).
        val banned = setOf(
            MurdokuClueType.NEXT_TO_OBJECT,
            MurdokuClueType.NEXT_TO_OBJECT_AT,
            MurdokuClueType.NEXT_TO_EVERY_OBJECT,
            MurdokuClueType.COUNT_OBJECT_IN_AREA
        )
        for ((size, difficulty) in listOf(6 to Difficulty.MEDIUM, 7 to Difficulty.HARD)) {
            val level = MurdokuGenerator.generate(size = size, difficulty = difficulty, seed = 606L + size, budgetMs = 12_000)
            val offenders = level.clues.filter { it.type in banned }
            assertTrue("verbotene Anker-Clues in $difficulty: $offenders", offenders.isEmpty())
        }
    }

    @Test
    fun `keine Opfer-relative Clues und Merkmale sind gesetzt`() {
        // Referenz: Es gibt KEINE opfer-relativen Clue-Arten (das Opfer ist eine
        // sichtbare feste Groesse). Die Praedikate bleiben fuer gebuendelte
        // Alt-Level im Modell, generiert werden sie nie. Zusaetzlich traegt jede
        // Person Merkmale (Referenz: attributes) – Grundlage der Trait-Clues.
        val banned = setOf(
            MurdokuClueType.NEXT_TO_VICTIM,
            MurdokuClueType.NOT_NEXT_TO_VICTIM,
            MurdokuClueType.NOT_AREA_OF_VICTIM
        )
        for ((size, difficulty) in listOf(6 to Difficulty.MEDIUM, 7 to Difficulty.HARD)) {
            val level = MurdokuGenerator.generate(size = size, difficulty = difficulty, seed = 404L + size, budgetMs = 12_000)
            val offenders = level.clues.filter { it.type in banned }
            assertTrue("verbotene Opfer-Clues in $difficulty: $offenders", offenders.isEmpty())
            assertEquals("Merkmale pro Person fehlen", size, level.attributes.size)
        }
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
        val attempts = events.map { it.attempt }
        assertEquals(attempts, attempts.sorted())
    }

    @Test
    fun `Abbruch-Check stoppt die Generierung sofort ohne Level`() {
        try {
            MurdokuGenerator.generate(
                size = 5, difficulty = Difficulty.EASY, seed = 1L, budgetMs = 60_000,
                cancelled = { true }
            )
            throw AssertionError("Abbruch muss CancellationException werfen")
        } catch (e: kotlinx.coroutines.CancellationException) {
            // erwartet
        }
    }
}
