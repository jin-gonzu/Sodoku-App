package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.difficulty.DifficultyAnalyzer
import de.example.sudoku.logic.murdoku.difficulty.DifficultyMetrics
import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.solver.HumanSolveOutcome
import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.logic.murdoku.validation.AttemptDiagnostics
import de.example.sudoku.logic.murdoku.validation.AttemptRejectReason
import de.example.sudoku.logic.murdoku.validation.LevelValidator
import de.example.sudoku.logic.murdoku.validation.ValidationResult
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel
import kotlinx.coroutines.CancellationException
import de.example.sudoku.model.walkableCellsOf

/**
 * Generator für Murdoku-Level (Lösung zuerst, Clues danach):
 *
 *  1. Gebiete partitionieren und eine gültige Lösung platzieren (genau ein
 *     Verdächtiger im Opfer-Gebiet ⇒ eindeutiger Täter), siehe [MurdokuBoardGen].
 *  2. Pro Verdächtigem einen wahren Clue wählen (Schwierigkeit steuert die
 *     erlaubten Clue-Typen), siehe [MurdokuClueGen].
 *  3. Verifizieren: Der Constraint Solver ([LevelValidator]) muss genau eine Lösung
 *     finden und der Täter muss eindeutig sein; danach werden redundante Clues entfernt
 *     (Pruning), solange die Eindeutigkeit erhalten bleibt. Anschließend stellt der
 *     Human Solver ([HumanSolver]) die vollständige logische Lösbarkeit sicher.
 *
 *  Best-of-N (inspiriert vom Referenzprojekt murdoku): Es werden mehrere Versuche
 *  mit abgeleiteten Seeds gestartet; nicht das erste, sondern das BESTE Level gewinnt.
 *  Determinismus (Konzept §11.1, Issue #27): Der Ablauf eines Versuchs hängt
 *  ausschließlich vom Seed ab – das Zeitbudget wird NUR zwischen Versuchen als
 *  harte Obergrenze geprüft, niemals als Entscheidungskriterium innerhalb eines
 *  Versuchs (kein Pruning-Abbruch, kein canRemove-Notstopp, kein Human-Solver-Abbruch
 *  durch die Uhr). Harte Kriterien (Konzept §12.2): mathematische
 *  Eindeutigkeit ([LevelValidator]/Constraint Solver) UND vollständige logische
 *  Lösbarkeit ([HumanSolver] auf der Deduction Engine). Weiche Kriterien
 *  ([scoreLevel] + Schwierigkeits-Fit aus dem Lösungsweg via [DifficultyAnalyzer]):
 *  wenig Pins, wenig Line-Clues, keine Duplikate, Family-Caps, passender Schwierigkeitsgrad.
 *
 *  Reine Logik ohne Android-Bezug – im Unit-Test direkt prüfbar.
 */
/** Phasen eines Generierungsversuchs (für den Ladebalken in der UI). */
enum class GenerationPhase { PLACE_SOLUTION, FURNISH, COLLECT_CLUES, PRUNE, VERIFY }

/** Ein akzeptierter Kandidat inklusive der Metriken seines Lösungswegs. */
internal data class CandidateLevel(
    val level: GeneratedMurdokuLevel,
    val metrics: DifficultyMetrics
)

/** Ergebnis eines einzelnen Generierungsversuchs. */
private sealed interface AttemptOutcome {
    data class Accepted(val candidate: CandidateLevel) : AttemptOutcome
    data class Rejected(
        val reason: AttemptRejectReason,
        val validation: ValidationResult? = null,
        val humanResult: HumanSolveResult? = null
    ) : AttemptOutcome
}

/** Ergebnis der Human-Solvable-Reparatur: finales Clue-Set + der zugehörige Human-Solve-Lauf (Issue #31). */
private class RepairedClues(val clues: List<MurdokuClue>, val outcome: HumanSolveOutcome)

/** Ergebnis des Pruning: Ok mit entfernter Reihenfolge (für die Human-Solvable-Reparatur) oder Failed. */
private sealed interface PruneOutcome {
    data class Ok(val clues: List<MurdokuClue>, val removedOrder: List<MurdokuClue>) : PruneOutcome
    data class Failed(val reason: AttemptRejectReason, val validation: ValidationResult? = null) : PruneOutcome
}

/** Fortschritt der Generierung: Versuch [attempt] von [maxAttempts], Phase, verstrichene Zeit. */
data class GenerationProgress(
    val attempt: Int,
    val maxAttempts: Int,
    val phase: GenerationPhase,
    val elapsedMs: Long
) {
    /** 0..1 für LinearProgressIndicator. */
    val fraction: Float
        get() = ((attempt + (phase.ordinal + 1f) / GenerationPhase.entries.size) / maxAttempts)
            .coerceIn(0f, 1f)
}

internal object MurdokuGenerator {

    /** Standard-Brettgröße (wie die mitgelieferten Level). */
    const val DEFAULT_SIZE = 7

    /** Default-Zeitbudget pro Generierung in Millisekunden (harte Obergrenze, Issue #27). */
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
     * Generiert ein eindeutiges, vollständig logisch lösbares Murdoku-Level.
     * [seed] = null ⇒ zufälliger Seed; gleicher Seed ⇒ gleiches Level (Konzept §11.1).
     * [budgetMs] ist eine HARTE Obergrenze für die Gesamtlaufzeit und wird nur
     * zwischen Versuchen geprüft (Issue #27): Ein begonneneter Versuch läuft
     * immer komplett durch, sein Ergebnis hängt nie von der Wanduhr ab – das
     * Budget darf höchstens die Anzahl der Versuche (Akzeptanzrate) kürzen,
     * nie das Ergebnis eines akzeptierten Laufs.
     * Best-of-N: aus bis zu [MAX_ATTEMPTS] Versuchen wird das beste Level gewählt –
     * Score = strukturelle Clue-Qualität ([scoreLevel]) + Schwierigkeits-Fit aus dem
     * tatsächlichen Lösungsweg ([DifficultyAnalyzer]). Wirft [GenerationException],
     * wenn keines gefunden wurde. [onAttempt] liefert pro Versuch Diagnosen (§11.4).
     */
    fun generate(
        size: Int = DEFAULT_SIZE,
        difficulty: Difficulty = Difficulty.EASY,
        seed: Long? = null,
        budgetMs: Long = DEFAULT_BUDGET_MS,
        colorSchemeIndex: Int = 0,
        themeId: String? = null,
        onProgress: ((GenerationProgress) -> Unit)? = null,
        onAttempt: ((AttemptDiagnostics) -> Unit)? = null,
        /** Abbruch-Check (z. B. Nutzer drückt Abbrechen): wirft CancellationException.
         *  Wird an allen langen Schleifen geprüft – ein einzelner Versuch kann das
         *  Budget sonst deutlich überschreiten (Issue #27: Budget nur zwischen
         *  Versuchen). Ein abgebrochener Lauf akzeptiert nie ein Level. */
        cancelled: () -> Boolean = { false }
    ): GeneratedMurdokuLevel {
        require(size in 4..16) { "size muss in 4..16 liegen, war $size" }
        val baseSeed = seed ?: MurdokuRng((System.nanoTime() xor System.currentTimeMillis())).nextLong()
        val startMs = System.currentTimeMillis()
        val deadline = startMs + budgetMs

        var best: CandidateLevel? = null
        var bestScore = Int.MAX_VALUE
        for (attempt in 0 until MAX_ATTEMPTS) {
            // Budget nur als harte Obergrenze ZWISCHEN Versuchen (Issue #27): Es wird
            // schlicht kein neuer Versuch mehr gestartet. Innerhalb eines Versuchs
            // gibt es keine Zeitprüfung – sonst wäre das akzeptierte Level von der
            // Maschinengeschwindigkeit abhängig (gleicher Seed ≠ gleiches Level).
            if (System.currentTimeMillis() > deadline) break
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val attemptStart = System.currentTimeMillis()
            val rng = MurdokuRng(baseSeed + attempt * 0x9E3779B9L)
            when (val outcome = tryGenerate(
                size, difficulty, baseSeed, attempt, rng, colorSchemeIndex, themeId,
                onProgress, startMs, cancelled
            )) {
                is AttemptOutcome.Accepted -> {
                    onAttempt?.invoke(
                        AttemptDiagnostics(
                            attempt = attempt, accepted = true,
                            validation = ValidationResult.UNIQUE,
                            humanResult = HumanSolveResult.FULLY_SOLVABLE,
                            rejectReason = null,
                            elapsedMs = System.currentTimeMillis() - attemptStart
                        )
                    )
                    // Lösbarkeit und Schwierigkeits-Fit zählen stärker als reine Clue-Anzahl (§12.3)
                    val structural = scoreLevel(outcome.candidate.level)
                    val score = structural + DifficultyAnalyzer.fitPenalty(outcome.candidate.metrics, difficulty)
                    if (score < bestScore) {
                        best = outcome.candidate
                        bestScore = score
                    }
                    // Early-Stop (Issue #30): Ein strukturell sauberes Level (kein
                    // Malus-Term aus scoreLevel), das die Ziel-Schwierigkeit exakt
                    // trifft (score == structural ⇔ Fit-Penalty 0), lässt sich durch
                    // weitere Versuche prinzipiell nicht mehr verbessern. Die frühere
                    // Schwelle IDEAL_SCORE_THRESHOLD = 0 war unerreichbar
                    // (scoreLevel >= clues.size * 2 >= 2) und damit toter Code.
                    if (isStructurallyClean(outcome.candidate.level) && score == structural) break
                }
                is AttemptOutcome.Rejected -> {
                    onAttempt?.invoke(
                        AttemptDiagnostics(
                            attempt = attempt, accepted = false,
                            validation = outcome.validation,
                            humanResult = outcome.humanResult,
                            rejectReason = outcome.reason,
                            elapsedMs = System.currentTimeMillis() - attemptStart
                        )
                    )
                }
            }
        }
        return best?.level ?: throw GenerationException(
            "Kein eindeutiges ${size}x$size-Level für $difficulty (Seed $baseSeed, Budget ${budgetMs}ms)"
        )
    }

    /**
     * Early-Stop-Bedingung (Issue #30): true, wenn ein Level strukturell sauber ist –
     * ohne jeden Malus-Term aus [scoreLevel], Score == clues.size * 2. Solche Levels
     * sind erreichbar; die frühere Konstante IDEAL_SCORE_THRESHOLD = 0 war es nie
     * (scoreLevel addiert immer clues.size * 2).
     */
    internal fun isStructurallyClean(level: GeneratedMurdokuLevel): Boolean =
        scoreLevel(level) == level.clues.size * 2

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
        val sigs = clues.map { clueSignature(it) }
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

    /** Ein Generierungsversuch; Accepted nur bei Eindeutigkeit UND vollständiger logischer Lösbarkeit. */
    private fun tryGenerate(
        size: Int,
        difficulty: Difficulty,
        baseSeed: Long,
        attempt: Int,
        rng: MurdokuRng,
        colorSchemeIndex: Int,
        themeId: String?,
        onProgress: ((GenerationProgress) -> Unit)? = null,
        startMs: Long = 0L,
        cancelled: () -> Boolean = { false }
    ): AttemptOutcome {
        fun report(phase: GenerationPhase) {
            onProgress?.invoke(
                GenerationProgress(attempt, MAX_ATTEMPTS, phase, System.currentTimeMillis() - startMs)
            )
        }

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
        val solution = MurdokuBoardGen.placeSolution(size, regions, victimPerson, rng)
            ?: return AttemptOutcome.Rejected(AttemptRejectReason.PLACE_SOLUTION_FAILED)
        report(GenerationPhase.PLACE_SOLUTION)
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
        report(GenerationPhase.FURNISH)

        // 3. Clues: alle in der Lösung wahren Kandidaten (sehr restriktiv ⇒ eindeutig),
        //    dann per Pruning reduzieren (schwierigkeits-abhängige Reihenfolge)
        val all = capCandidates(
            suspects.flatMap {
                MurdokuClueGen.candidatesFor(it, solution, size, regions, victimPerson, objects, rng)
            }, rng
        )
        if (all.isEmpty()) return AttemptOutcome.Rejected(AttemptRejectReason.NO_CANDIDATES)
        report(GenerationPhase.COLLECT_CLUES)
        val pruned = when (val p = pruneToUnique(size, regions, victimCell, victimPerson, objects, all, difficulty, rng, cancelled)) {
            is PruneOutcome.Ok -> p
            is PruneOutcome.Failed -> return AttemptOutcome.Rejected(p.reason, p.validation)
        }
        report(GenerationPhase.PRUNE)

        // 4. Verifikation: harte Kriterien – mathematische Eindeutigkeit (Constraint Solver)
        //    UND vollständige logische Lösbarkeit (Human Solver auf der Deduction Engine, §12.2).
        //    Beim Pruning entfernte Clues werden dazu nötigenfalls zurückgeholt (Reparatur),
        //    damit das Level nicht nur eindeutig, sondern nachvollziehbar lösbar bleibt.
        val repaired = ensureHumanSolvable(
            size, regions, victimCell, victimPerson, objects, pruned.clues, pruned.removedOrder, all, cancelled
        ) ?: return AttemptOutcome.Rejected(
            AttemptRejectReason.NOT_HUMAN_SOLVABLE,
            validation = LevelValidator.validate(size, regions, victimCell, objects, pruned.clues, victimPerson = victimPerson),
            humanResult = humanOutcome(size, regions, victimCell, victimPerson, objects, pruned.clues).result
        )
        val finalClues = repaired.clues
        report(GenerationPhase.VERIFY)

        // finale Validierung mit vollem Node-Limit – harte Anforderung (§16.1)
        val finalValidation = LevelValidator.validate(size, regions, victimCell, objects, finalClues, victimPerson = victimPerson)
        if (finalValidation != ValidationResult.UNIQUE) {
            return AttemptOutcome.Rejected(rejectReasonFor(finalValidation), validation = finalValidation)
        }

        val culprit = MurdokuRules.culprit(solution, size, regions, victimCell, victimPerson)
        if (culprit < 0) return AttemptOutcome.Rejected(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)

        // Human-Solve-Lauf aus der Reparatur wiederverwenden (Issue #31) – der
        // letzte erfolgreiche Lauf lief exakt auf finalClues. RepairedClues ist
        // nur bei FULLY_SOLVABLE nicht-null, ein erneuter Check wäre toter Code.
        val human = repaired.outcome

        val level = GeneratedMurdokuLevel(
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
            clues = finalClues,
            names = namesByInitial(size, victimPerson, rng),
            regionNames = regionNames,
            roomNames = roomNames,
            themeId = theme.id,
            colorSchemeIndex = colorSchemeIndex.coerceIn(MurdokuColorSchemes.ALL.indices)
        )
        return AttemptOutcome.Accepted(CandidateLevel(level, human.metrics))
    }

    /**
     * Kandidaten-Deckelung nach Konzept §11.3: pro Verdächtigem und pro Clue-Familie
     * begrenzen, dabei repräsentativ bleiben (Round-Robin über die Familien je Verdächtigem,
     * damit wichtige Clue-Typen nicht allein durch Zufall ausgeschlossen werden).
     */
    /**
     * Deckel für die Kandidaten-Menge (Pruning testet jeden Clue einzeln per Solver).
     * Zufällige Auswahl: zwei stratifizierte Varianten (pro Verdächtigem/Familie bzw.
     * absolute Clues zuerst, Konzept §11.3) wurden gemessen und verworfen – das Abschneiden
     * vor dem Pruning entfernt Ersetzungskandidaten, die enforceClueConstraints braucht,
     * und senkt die Akzeptanzrate drastisch (0 bzw. 6 akzeptierte Versuche bei Seed 55/7x7
     * statt zuverlässig akzeptierter Level mit Zufallsauswahl).
     */
    internal fun capCandidates(all: List<MurdokuClue>, rng: MurdokuRng): List<MurdokuClue> {
        if (all.size <= MAX_CANDIDATES) return all
        return rng.shuffled(all).take(MAX_CANDIDATES)
    }

    /** Human-Solver-Lauf auf dem Clue-Set (nur Deduction Rules, nie die gespeicherte Lösung).
     *  Ohne Zeitprüfung (Issue #27): Das deterministische stepLimit begrenzt den Lauf,
     *  ein Abbruch durch die Wanduhr würde das Ergebnis maschinenabhängig machen. */
    private fun humanOutcome(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        clues: List<MurdokuClue>
    ) = HumanSolver.solve(
        size = size,
        regions = regions,
        victimCell = victimCell,
        victimPerson = victimPerson,
        givens = IntArray(size * size),
        clues = clues,
        objects = objects,
        walkable = walkableCellsOf(objects.toList()).toSet(),
        // harte Obergrenze: ein lösbares Level braucht deutlich weniger Schritte
        // (Multi-Eliminationsregel), damit die Reparatur im Generator nicht ausufert
        stepLimit = 250
    )

    /**
     * Stellt sicher, dass das finale Clue-Set vollständig logisch lösbar ist (harte
     * Anforderung, Konzept §12.2/§16.2): wird beim Pruning entfernte Information
     * gebraucht, werden entfernte Clues in umgekehrter Entfernungsreihenfolge
     * zurückgeholt, bis der Human Solver FULLY_SOLVABLE meldet. Rückholt nur Clues,
     * die die harten Clue-Regeln (keine Pins, max. 1 Line-Suspect, keine Duplikate)
     * nicht verletzen und die Eindeutigkeit bewahren. null = nicht lösbar ⇒ Versuch
     * wird verworfen. Ohne Zeitprüfung (Issue #27): Ein Versuch läuft immer komplett.
     * Gibt den erfolgreichen Human-Solve-Lauf mit zurück, damit tryGenerate ihn
     * nicht erneut starten muss (Issue #31).
     */
    private fun ensureHumanSolvable(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        removedOrder: List<MurdokuClue>,
        all: List<MurdokuClue>,
        cancelled: () -> Boolean
    ): RepairedClues? {
        var current = clues
        humanOutcome(size, regions, victimCell, victimPerson, objects, current).let {
            if (it.result == HumanSolveResult.FULLY_SOLVABLE) return RepairedClues(current, it)
        }
        val removedSet = (all - current).toSet()
        // zuletzt entfernte Clues zuerst zurückholen (die haben den Bruch verursacht)
        val removed = removedOrder.asReversed().filter { it in removedSet } + (removedSet - removedOrder.toSet())
        // Reparatur-Schritte: cada Clue wieder hinzufügen ist billig (nur Human-Solve,
        // ~ms) – wahre Clues können die Eindeutigkeit nicht zerstören (sie war vorher
        // UNIQUE), die finale Voll-Validierung mit vollem Node-Limit erfolgt später.
        for ((i, clue) in removed.withIndex()) {
            if (i >= 150) return null
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            if (!keepsHardClueRules(current, clue)) continue
            current = current + clue
            humanOutcome(size, regions, victimCell, victimPerson, objects, current).let {
                if (it.result == HumanSolveResult.FULLY_SOLVABLE) return RepairedClues(current, it)
            }
        }
        return null
    }

    /** Prüft, ob das Hinzufügen von [clue] die harten Clue-Regeln nicht verletzt. */
    private fun keepsHardClueRules(current: List<MurdokuClue>, clue: MurdokuClue): Boolean {
        // keine doppelten Signaturen
        if (current.any { clueSignature(it) == clueSignature(clue) }) return false
        // pro Verdächtigem max. 1 exakter Achsen-Clue (kein Pin)
        if (clue.type in ClueFamilies.EXACT_AXIS_TYPES) {
            val exact = current.count { it.suspect == clue.suspect && it.type in ClueFamilies.EXACT_AXIS_TYPES }
            if (exact + 1 > 1) return false
        }
        // max. 1 Verdächtiger mit Line-Clue pro Level
        if (clue.type in ClueFamilies.LINE_TYPES) {
            val otherLineSuspect = current.any { it.suspect != clue.suspect && it.type in ClueFamilies.LINE_TYPES }
            if (otherLineSuspect) return false
        }
        return true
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
     * Pro Verdächtigem bleiben mindestens zwei Clues stehen (Duplikat-Auflösung in
     * enforceClueConstraints braucht einen Puffer). null, wenn schon die volle Menge
     * nicht eindeutig lösbar ist. Ohne Zeitprüfung (Issue #27): Das Pruning läuft
     * immer komplett – sein Ergebnis hängt nur vom Seed ab.
     */
    private fun pruneToUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        difficulty: Difficulty,
        rng: MurdokuRng,
        cancelled: () -> Boolean
    ): PruneOutcome {
        val initial = LevelValidator.validate(size, regions, victimCell, objects, clues, victimPerson = victimPerson)
        if (initial != ValidationResult.UNIQUE) return PruneOutcome.Failed(rejectReasonFor(initial), initial)
        // Entfernungs-Reihenfolge: Rang höher = wird zuerst entfernt.
        // Duplikate (gleicher Hinweis-Text bei mehreren Personen) kommen ganz nach vorn,
        // solange der Verdächtige noch mehr als zwei Clues hat.
        val rank = MurdokuClueGen.removalRank(difficulty)
        val sigCounts = clues.groupingBy { clueSignature(it) }.eachCount()
        val order = rng.shuffled(clues).sortedWith(
            compareByDescending<MurdokuClue> { (sigCounts[clueSignature(it)] ?: 1) > 1 }
                .thenByDescending { rank[it.type] ?: 0 }
        )
        val pruneLimit = pruneNodeLimitFor(size)
        var current = clues
        val removed = mutableListOf<MurdokuClue>()
        var sinceCheck = 0
        for (clue in order) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            // Jeder Verdächtige behält mindestens zwei Clues (wenn vorhanden), damit
            // enforceClueConstraints identische Hinweise noch durch Entfernen auflösen kann.
            val remainingForSuspect = current.count { it.suspect == clue.suspect }
            if (remainingForSuspect <= 2) continue
            val candidate = current - clue
            if (isUnique(size, regions, victimCell, victimPerson, objects, candidate, pruneLimit)) {
                current = candidate
                removed += clue
                // Lösbarkeits-Checkpoint (harte Anforderung §16.2): alle 25 Entfernungen
                // prüfen, ob der Human Solver das Level noch vollständig löst. Beim Bruch
                // stoppen – die Reparatur (ensureHumanSolvable) fügt nur die wenigen
                // betroffenen Clues wieder hinzu.
                if (++sinceCheck >= 25) {
                    sinceCheck = 0
                    if (humanOutcome(size, regions, victimCell, victimPerson, objects, current).result != HumanSolveResult.FULLY_SOLVABLE) {
                        break
                    }
                }
            }
        }
        val enforced = enforceClueConstraints(size, regions, victimCell, victimPerson, objects, current, clues, cancelled)
            ?: return PruneOutcome.Failed(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)
        return PruneOutcome.Ok(enforced, removed)
    }

    /**
     * Eindeutige Signatur eines Clues (Typ + Parameter + Alternativen) für Duplikat-Vergleiche.
     * Zwei Clues mit gleicher Signatur ergeben denselben Hinweis-Text.
     */
    internal fun clueSignature(clue: MurdokuClue): String = buildString {
        append(clue.type).append('|').append(clue.other).append('|')
        append(clue.value).append('|').append(clue.value2)
        if (clue.alternatives.isNotEmpty()) {
            append('|').append(clue.alternatives.joinToString(",") { clueSignature(it) })
        }
    }

    /**
     * Logik-Regeln fürs finale Clue-Set:
     *  a) doppelte Clues (gleicher Hinweis-Text) auflösen – entfernen oder durch anderen
     *     wahren Kandidaten ersetzen; klappt das nicht, ist der Versuch ungültig – hart,
     *  b) pro Verdächtigem höchstens EIN exakter Achsen-Clue (sonst ist die Zelle gepinnt) – hart,
     *  c) höchstens EIN Verdächtiger mit fester Zeile/Spalte („Line-Clue“) pro Level – hart,
     *  d) Family-Caps: keine Clue-Familie öfter als [MurdokuClueGen.familyCapFor] – best-effort
     *     (inspiriert vom Referenzprojekt; sorgt für Abwechslung der Clue-Typen).
     * Hart = lässt sich eine Regel nicht erzwingen, ohne Eindeutigkeit oder Mindest-Clue
     * zu verlieren, ist der ganze Versuch ungültig (null → nächster Seed).
     * Ohne Zeitprüfung (Issue #27): canRemove entscheidet nur über Eindeutigkeit,
     * nie über die Wanduhr – sonst bliebe ein Clue je nach Maschinengeschwindigkeit stehen.
     */
    private fun enforceClueConstraints(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        candidates: List<MurdokuClue>,
        cancelled: () -> Boolean
    ): List<MurdokuClue>? {
        var current = clues
        val pruneLimit = pruneNodeLimitFor(size)
        fun canRemove(clue: MurdokuClue): Boolean {
            // Jeder Verdächtige behält mindestens einen Clue.
            if (current.count { it.suspect == clue.suspect } <= 1) return false
            return isUnique(size, regions, victimCell, victimPerson, objects, current - clue, pruneLimit)
        }
        fun remove(clue: MurdokuClue) { current = current - clue }
        // a) doppelte Clues auflösen: erst entfernen; zerstört das die Eindeutigkeit, durch
        //    einen anderen wahren Kandidaten des Verdächtigen ersetzen (andere Signatur).
        //    Klappt beides nicht -> harte Regel: Versuch ungültig (null).
        var guard = 0
        while (guard++ < 100) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val dup = current.groupBy { clueSignature(it) }.entries.firstOrNull { it.value.size > 1 } ?: break
            var resolved = false
            for (clue in dup.value) {
                if (canRemove(clue)) {
                    remove(clue)
                    resolved = true
                    break
                }
                val replacement = candidates.firstOrNull { c ->
                    c.suspect == clue.suspect &&
                        clueSignature(c) != dup.key &&
                        current.none { clueSignature(it) == clueSignature(c) } &&
                        isUnique(size, regions, victimCell, victimPerson, objects, (current - clue) + c, pruneLimit)
                }
                if (replacement != null) {
                    remove(clue)
                    current = current + replacement
                    resolved = true
                    break
                }
            }
            if (!resolved) return null // harte Regel: gleicher Hinweis-Text bei 2 Personen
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
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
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

    /**
     * Reduziertes Node-Limit für Prune-Checks (Issue #31): Prune-Kandidaten sind
     * Teilmengen eines bereits als eindeutig validierten Sets – die Lösungszahl ist
     * klein, das volle Limit (bis 150 Mio. Knoten bei 16x16) braucht es hier nicht.
     * ABORTED wirkt konservativ: Der Clue bleibt stehen.
     */
    internal fun pruneNodeLimitFor(size: Int): Long = LevelValidator.nodeLimitFor(size) / 10

    /** true, wenn es zu [clues] genau eine Lösung gibt und der Täter eindeutig feststeht. */
    private fun isUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        nodeLimit: Long = LevelValidator.nodeLimitFor(size)
    ): Boolean = LevelValidator.validate(size, regions, victimCell, objects, clues, nodeLimit, victimPerson) ==
        ValidationResult.UNIQUE

    /**
     * Passender Reject-Reason für eine fehlgeschlagene Validierung (Issue #29):
     * NO_CULPRIT (eindeutige Lösung, aber kein eindeutiger Täter) ist kein
     * Eindeutigkeitsproblem und bekommt deshalb einen eigenen Grund.
     */
    private fun rejectReasonFor(validation: ValidationResult): AttemptRejectReason =
        if (validation == ValidationResult.NO_CULPRIT) AttemptRejectReason.NO_CULPRIT
        else AttemptRejectReason.NOT_UNIQUE

    class GenerationException(message: String) : Exception(message)
}
