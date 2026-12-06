package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel

/**
 * Generator für Murdoku-Level (Lösung zuerst, Clues danach):
 *
 *  1. Gebiete partitionieren und eine gültige Lösung platzieren (genau ein
 *     Verdächtiger im Opfer-Gebiet ⇒ eindeutiger Täter), siehe [MurdokuBoardGen].
 *  2. Pro Verdächtigem einen wahren Clue wählen (Schwierigkeit steuert die
 *     erlaubten Clue-Typen), siehe [MurdokuClueGen].
 *  3. Verifizieren: Der [MurdokuSolver] muss genau eine Lösung finden und der
 *     Täter muss eindeutig sein; danach werden redundante Clues entfernt
 *     (Pruning), solange die Eindeutigkeit erhalten bleibt.
 *
 *  Best-of-N (inspiriert vom Referenzprojekt murdoku): Es werden mehrere Versuche
 *  mit abgeleiteten Seeds innerhalb eines Zeitbudgets gestartet; nicht das erste,
 *  sondern das BESTE eindeutige Level gewinnt – bewertet per [scoreLevel] nach
 *  strukturellen Clue-Eigenschaften (wenig Pins, wenig Line-Clues, keine Duplikate,
 *  Family-Caps eingehalten). Kein Deduction-Rank/Lösbarkeits-Rating.
 *
 *  Reine Logik ohne Android-Bezug – im Unit-Test direkt prüfbar.
 */
internal object MurdokuGenerator {

    /** Standard-Brettgröße (wie die mitgelieferten Level). */
    const val DEFAULT_SIZE = 7

    /** Default-Zeitbudget pro Generierung in Millisekunden (darf länger dauern). */
    const val DEFAULT_BUDGET_MS = 60_000L

    /** Maximale Versuche pro Generierung (harte Grenze ist das Zeitbudget). */
    const val MAX_ATTEMPTS = 200

    /** Deckel für die Kandidaten-Menge pro Versuch (Pruning testet jeden Clue per Solver). */
    private const val MAX_CANDIDATES = 400

    /** Indizes in R.array.murdoku_area_names. */
    private const val AREA_NAME_COUNT = 22

    /** Raumnamen passend zu R.array.murdoku_area_names (für Ressourcen-Kompatibilität). */
    private val AREA_NAMES_LIST = listOf(
        "Küche", "Schlafzimmer", "Wohnzimmer", "Arbeitszimmer", "Esszimmer", "Bad", "Flur",
        "Balkon", "Terrasse", "Garten", "Keller", "Garage", "Dachboden", "Bibliothek",
        "Musikzimmer", "Abstellraum", "Porch", "Front Yard", "Kitchen", "Dining Room", "Bedroom", ""
    )

    /** Namen in exakt der Reihenfolge von R.array.murdoku_names (Index = names-Eintrag). */
    private val NAMES = listOf(
        "Anna", "Ben", "Carla", "David", "Emma", "Felix", "Greta", "Hannah", "Ida", "Jonas",
        "Klara", "Leon", "Lina", "Moritz", "Nele", "Otto", "Paula", "Quirin", "Rosa", "Sam",
        "Tara", "Ulli", "Vincent", "Wiebke", "Alexander", "Bella", "Carol", "Dalia", "Evangeline", "Viraj"
    )

    /** Das Opfer ist die letzte Person; die Verdächtigen sind 1..size-1. */
    private fun victimOf(size: Int): Int = size

    /** Schwierigkeits-Tag wie die Asset-Unterordner (very-easy…expert). */
    private fun difficultyTag(difficulty: Difficulty): String = when (difficulty) {
        Difficulty.EASY -> "easy"
        Difficulty.MEDIUM -> "medium"
        Difficulty.HARD -> "hard"
        Difficulty.VERY_HARD -> "expert"
    }

    /**
     * Generiert ein eindeutiges Murdoku-Level. [seed] = null ⇒ zufälliger Seed.
     * Best-of-N: aus bis zu [MAX_ATTEMPTS] Versuchen wird das beste eindeutige Level
     * per [scoreLevel] gewählt. Wirft [GenerationException], wenn keines gefunden wurde.
     */
    fun generate(
        size: Int = DEFAULT_SIZE,
        difficulty: Difficulty = Difficulty.EASY,
        seed: Long? = null,
        budgetMs: Long = DEFAULT_BUDGET_MS,
        colorSchemeIndex: Int = 0,
        themeId: String? = null
    ): GeneratedMurdokuLevel {
        require(size in 4..16) { "size muss in 4..16 liegen, war $size" }
        val baseSeed = seed ?: MurdokuRng((System.nanoTime() xor System.currentTimeMillis())).nextLong()
        val deadline = System.currentTimeMillis() + budgetMs

        var best: GeneratedMurdokuLevel? = null
        var bestScore = Int.MAX_VALUE
        for (attempt in 0 until MAX_ATTEMPTS) {
            if (System.currentTimeMillis() > deadline) break
            val rng = MurdokuRng(baseSeed + attempt * 0x9E3779B9L)
            val level = tryGenerate(size, difficulty, baseSeed, attempt, rng, colorSchemeIndex, themeId, deadline) ?: continue
            val score = scoreLevel(level)
            if (score < bestScore) {
                best = level
                bestScore = score
            }
            // Early-Stop: ein nahezu ideales Level reicht
            if (score <= IDEAL_SCORE_THRESHOLD) break
        }
        return best ?: throw GenerationException(
            "Kein eindeutiges ${size}x$size-Level für $difficulty (Seed $baseSeed, Budget ${budgetMs}ms)"
        )
    }

    /** Score-Schwelle, ab der ein Level als gut genug gilt und die Suche frühzeitig stoppt. */
    private const val IDEAL_SCORE_THRESHOLD = 0

    /**
     * Bewertet ein fertiges Level anhand struktureller Clue-Eigenschaften.
     * Niedrigerer Score = besser. Kein Deduction-Rank – nur Vielfalt und Sauberkeit:
     *  - Pins (inRow+inCol beim selben Suspect): stark bestraft
     *  - Line-Clues: bestraft (koordinatenhaft, langweilig)
     *  - Doppelte Clues: bestraft
     *  - Family-Cap-Verletzungen: bestraft
     *  - Gesamtzahl Clues: leicht bestraft (prägnantere Level bevorzugt)
     */
    internal fun scoreLevel(level: GeneratedMurdokuLevel): Int {
        val clues = level.clues
        var score = 0
        // Pins: pro Suspect max 1 exact-axis, jeder weitere +100
        for (s in clues.map { it.suspect }.distinct()) {
            val exact = clues.count { it.suspect == s && it.type in MurdokuClueGen.EXACT_AXIS_TYPES }
            if (exact > 1) score += (exact - 1) * 100
        }
        // Line-Clues: jeder über dem ersten +50
        val lineCount = clues.map { it.suspect }.distinct()
            .count { s -> clues.any { it.suspect == s && it.type in MurdokuClueGen.LINE_TYPES } }
        if (lineCount > 1) score += (lineCount - 1) * 50
        // Doppelte Clues: +30 pro Duplikat
        val sigs = clues.map { "${it.type}|${it.other}|${it.value}|${it.value2}" }
        score += sigs.groupingBy { it }.eachCount().values.sumOf { c -> if (c > 1) (c - 1) * 30 else 0 }
        // Family-Cap: +20 pro Verletzung
        val suspectCount = clues.map { it.suspect }.distinct().size
        val cap = MurdokuClueGen.familyCapFor(suspectCount)
        val famCounts = MurdokuClueGen.familyCounts(clues)
        for ((_, count) in famCounts) {
            if (count > cap) score += (count - cap) * 20
        }
        // Clue-Anzahl: +2 pro Clue (prägnant bevorzugt)
        score += clues.size * 2
        return score
    }

    /** Ein Generierungsversuch; null, wenn das Ergebnis nicht eindeutig/eindeutig lösbar ist. */
    private fun tryGenerate(
        size: Int,
        difficulty: Difficulty,
        baseSeed: Long,
        attempt: Int,
        rng: MurdokuRng,
        colorSchemeIndex: Int,
        themeId: String?,
        deadlineMs: Long
    ): GeneratedMurdokuLevel? {
        val victimPerson = victimOf(size)
        val suspects = (1 until size).toList()

        // Theme wählen (explizit oder zufällig) und Raumnamen daraus ableiten
        val theme = MurdokuThemes.byId(themeId)
        val shuffledRooms = rng.shuffled(theme.rooms)
        val outdoorSet = theme.outdoor.map { it.lowercase() }.toSet()

        // 1. Layout + Lösung (mindestens 4 Gebiete, jedes mindestens 3 Zellen, siehe MurdokuBoardGen)
        val roomCount = kotlin.math.max(4, kotlin.math.round(suspects.size * 0.7).toInt())
            .coerceAtMost(size * size / 3)
        val regions = MurdokuBoardGen.generateRegions(size, roomCount, rng)
        val regionCount = regions.max() + 1
        // Raumnamen aus dem Theme (Index pro Gebiet), plus regionNames für Ressourcen-Kompatibilität
        val roomNames = List(regionCount) { i -> shuffledRooms[i % shuffledRooms.size] }
        val regionNames = List(regionCount) { i ->
            // Passenden Index in murdoku_area_names finden, sonst 0
            val idx = AREA_NAMES_LIST.indexOfFirst { it.equals(roomNames[i], ignoreCase = true) }
            if (idx >= 0) idx else 0
        }
        val solution = MurdokuBoardGen.placeSolution(size, regions, victimPerson, rng) ?: return null
        val victimCell = solution.indexOf(victimPerson)
        val solutionCells = solution.filter { it != 0 }.map { solution.indexOf(it) }.toSet()

        // 2. Semantische Möblierung: Theme-Kit als erlaubte Objekte, Archetyp-Rezepte pro Raum
        val allow = MurdokuFurnishingRecipes.kitFor(theme.rooms, theme.outdoor)
            .ifEmpty { setOf(de.example.sudoku.model.MurdokuObject.CHAIR, de.example.sudoku.model.MurdokuObject.TABLE, de.example.sudoku.model.MurdokuObject.PLANT, de.example.sudoku.model.MurdokuObject.CARPET, de.example.sudoku.model.MurdokuObject.SHELF, de.example.sudoku.model.MurdokuObject.BOX) }
        val furnishResult = MurdokuFurnishing.furnish(
            width = size, height = size, regions = regions,
            roomNames = roomNames, outdoorRooms = outdoorSet,
            solutionCells = solutionCells, allow = allow, rng = rng
        )
        val objects = furnishResult.objects

        // 3. Clues: alle in der Lösung wahren Kandidaten (sehr restriktiv ⇒ eindeutig),
        //    dann per Pruning auf ein Minimum reduzieren (schwierigkeits-abhängige Reihenfolge)
        var all = suspects.flatMap {
            MurdokuClueGen.candidatesFor(it, solution, size, regions, victimPerson, objects, rng)
        }
        if (all.isEmpty()) return null
        // Kandidaten deckeln: das Pruning testet jeden Clue einzeln per Solver
        if (all.size > MAX_CANDIDATES) all = rng.shuffled(all).take(MAX_CANDIDATES)
        val pruned = pruneToUnique(size, regions, victimCell, objects, all, difficulty, rng, deadlineMs) ?: return null
        val culprit = MurdokuRules.culprit(solution, size, regions, victimCell)
        if (culprit < 0) return null

        return GeneratedMurdokuLevel(
            title = "Generiert ${baseSeed + attempt}",
            size = size,
            seed = baseSeed + attempt,
            difficulty = difficultyTag(difficulty),
            regions = regions.toList(),
            objects = objects.toList(),
            carpetCells = furnishResult.carpetCells.toList(),
            givens = List(size * size) { 0 },
            solution = solution.toList(),
            victimCell = victimCell,
            victimPerson = victimPerson,
            clues = pruned,
            names = namesByInitial(size, victimPerson, rng),
            regionNames = regionNames,
            roomNames = roomNames,
            themeId = theme.id,
            colorSchemeIndex = colorSchemeIndex.coerceIn(MurdokuColorSchemes.ALL.indices)
        )
    }

    /**
     * Namen so wählen, dass der Anfangsbuchstabe zum Buchstabensymbol der Person passt
     * (A, B, C … bzw. „V“ fürs Opfer). Ergebnis: Index pro Person in R.array.murdoku_names.
     */
    private fun namesByInitial(size: Int, victimPerson: Int, rng: MurdokuRng): List<Int> {
        val used = mutableSetOf<Int>()
        return List(size) { p ->
            val label = personLabel(p + 1, victimPerson)
            val candidates = NAMES.withIndex()
                .filter { (idx, name) -> name.first().uppercase() == label && idx !in used }
            val (idx, _) = rng.pick(candidates)
            used += idx
            idx
        }
    }

    /**
     * Pruning: entfernt aus [clues] schrittweise jeden Clue, solange das Level dadurch
     * nicht seine Eindeutigkeit verliert. Die Reihenfolge hängt von [difficulty] ab:
     * EASY entfernt komplexe Clues zuerst (behält einfache/absolute), VERY_HARD umgekehrt.
     * null, wenn schon die volle Menge nicht eindeutig lösbar ist.
     */
    private fun pruneToUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        difficulty: Difficulty,
        rng: MurdokuRng,
        deadlineMs: Long
    ): List<MurdokuClue>? {
        if (!isUnique(size, regions, victimCell, objects, clues)) return null
        // Entfernungs-Reihenfolge: Rang höher = wird zuerst entfernt.
        val rank = MurdokuClueGen.removalRank(difficulty)
        val order = rng.shuffled(clues).sortedByDescending { rank[it.type] ?: 0 }
        var current = clues
        for (clue in order) {
            if (System.currentTimeMillis() > deadlineMs) return null // Budget erschöpft
            // Jeder Verdächtige braucht mindestens einen Clue – den letzten nie entfernen.
            val remainingForSuspect = current.count { it.suspect == clue.suspect }
            if (remainingForSuspect <= 1) continue
            val candidate = current - clue
            if (isUnique(size, regions, victimCell, objects, candidate)) current = candidate
        }
        return enforceClueConstraints(size, regions, victimCell, objects, current, deadlineMs)
    }

    /**
     * Logik-Regeln fürs finale Clue-Set:
     *  a) doppelte Clues (gleiche Typ+Parameter) nach Möglichkeit entfernen (best-effort),
     *  b) pro Verdächtigem höchstens EIN exakter Achsen-Clue (sonst ist die Zelle gepinnt) – hart,
     *  c) höchstens EIN Verdächtiger mit fester Zeile/Spalte („Line-Clue“) pro Level – hart,
     *  d) Family-Caps: keine Clue-Familie öfter als [MurdokuClueGen.familyCapFor] – best-effort
     *     (inspiriert vom Referenzprojekt; sorgt für Abwechslung der Clue-Typen).
     * Hart = lässt sich eine Regel nicht erzwingen, ohne Eindeutigkeit oder Mindest-Clue
     * zu verlieren, ist der ganze Versuch ungültig (null → nächster Seed).
     */
    private fun enforceClueConstraints(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        deadlineMs: Long
    ): List<MurdokuClue>? {
        var current = clues
        fun canRemove(clue: MurdokuClue): Boolean {
            if (System.currentTimeMillis() > deadlineMs) return false
            // Jeder Verdächtige behält mindestens einen Clue.
            if (current.count { it.suspect == clue.suspect } <= 1) return false
            return isUnique(size, regions, victimCell, objects, current - clue)
        }
        fun remove(clue: MurdokuClue) { current = current - clue }
        // a) doppelte Clues best-effort entfernen
        val seen = mutableMapOf<String, MurdokuClue>()
        for (clue in current.toList()) {
            val sig = "${clue.type}|${clue.other}|${clue.value}|${clue.value2}"
            val first = seen[sig]
            if (first == null) {
                seen[sig] = clue
            } else if (canRemove(clue)) {
                remove(clue)
            } else if (canRemove(first)) {
                remove(first)
                seen[sig] = clue
            }
        }
        // b) pro Verdächtigem max. 1 exakter Achsen-Clue (hart)
        for (suspect in current.map { it.suspect }.distinct()) {
            val exact = current.filter { it.suspect == suspect && it.type in MurdokuClueGen.EXACT_AXIS_TYPES }
            for (clue in exact.drop(1)) {
                if (!canRemove(clue)) return null
                remove(clue)
            }
        }
        // c) max. 1 Line-Clue pro Level (hart)
        val lineSuspects = current.map { it.suspect }.distinct()
            .filter { s -> current.any { it.suspect == s && it.type in MurdokuClueGen.LINE_TYPES } }
        for (suspect in lineSuspects.drop(1)) {
            val lines = current.filter { it.suspect == suspect && it.type in MurdokuClueGen.LINE_TYPES }
            // mindestens ein anderer Clue des Verdächtigen muss bleiben
            for (clue in lines) {
                if (!canRemove(clue)) return null
                remove(clue)
            }
        }
        // d) Family-Caps (best-effort, nicht hart): keine Familie öfter als familyCapFor(suspects).
        //    Wird nur soweit durchgesetzt, wie es die Eindeutigkeit erlaubt –
        //    ein Verstoß wird stattdessen per scoreLevel bestraft (Best-of-N wählt saubereres Level).
        val suspectCount = current.map { it.suspect }.distinct().size
        val cap = MurdokuClueGen.familyCapFor(suspectCount)
        for (guard in 0 until 200) {
            if (MurdokuClueGen.familyCapOk(current, suspectCount)) break
            val overFamily = MurdokuClueGen.familyCounts(current)
                .filter { it.value > cap }
                .maxByOrNull { it.value }?.key ?: break
            var fixed = false
            for (clue in current.filter { MurdokuClueGen.familyOf(it.type) == overFamily }) {
                if (canRemove(clue)) {
                    remove(clue)
                    fixed = true
                    break
                }
            }
            if (!fixed) break // best-effort: Verstoß bleibt, wird per Score bestraft
        }
        return current
    }

    /** true, wenn es zu [clues] genau eine Lösung gibt und der Täter eindeutig feststeht. */
    private fun isUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>
    ): Boolean {
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = victimCell,
            givens = IntArray(size * size),
            clues = clues,
            objects = objects
        )
        solver.nodeLimit = when {
            size <= 7 -> 5_000_000L
            size <= 10 -> 20_000_000L
            size <= 13 -> 60_000_000L
            else -> 150_000_000L
        }
        val solutions = solver.findSolutions(2)
        if (solver.aborted || solutions.size != 1) return false
        return MurdokuRules.culprit(solutions[0], size, regions, victimCell) >= 0
    }

    class GenerationException(message: String) : Exception(message)
}
