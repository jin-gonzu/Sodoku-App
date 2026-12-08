package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.difficulty.DifficultyAnalyzer
import de.example.sudoku.logic.murdoku.difficulty.DifficultyMetrics
import de.example.sudoku.logic.murdoku.rules.CandidateSets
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
 *  2. Clues konstruktiv auswählen (Issue #59): Pro Verdächtigem genau ein Start-Clue
 *     (meist restriktiv, mit ~1/3 bewusst breit), dann AND-Zuspitzung am jeweils
 *     offensten Verdächtigen (Kandidatenzahl als Billig-Metric, ohne Solver-Aufruf),
 *     bis jede Person-Domain auf eine Zelle geschrumpft ist. Harte Clue-Regeln
 *     (keine Duplikate, max. 1 Pin pro Person, max. 1 Line-Clue pro Level,
 *     Family-Caps) gelten per Konstruktion – kein Pruning, keine Reparatur.
 *  3. Verifizieren EINMAL am Ende (checkLevel-Äquivalent): Der Constraint Solver
 *     ([LevelValidator]) muss genau eine Lösung finden, der Human Solver
 *     ([HumanSolver]) vollständige logische Lösbarkeit; danach wird das Level
 *     nicht mehr verändert (assertShippable-Disziplin).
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

/**
 * Ergebnis der konstruktiven Clue-Auswahl (Issue #59): fertiges Clue-Set inklusive
 * des erfolgreichen Human-Solve-Laufs, oder der Ablehnungsgrund des Versuchs.
 */
private sealed interface ConstructOutcome {
    data class Ok(val clues: List<MurdokuClue>, val human: HumanSolveOutcome) : ConstructOutcome
    data class Failed(
        val reason: AttemptRejectReason,
        val validation: ValidationResult? = null,
        val humanResult: HumanSolveResult? = null
    ) : ConstructOutcome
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

    /**
     * Wahrscheinlichkeit für einen restriktiven (statt breiten) Start-Clue pro
     * Verdächtigem in der konstruktiven Auswahl (Issue #59, Referenz: ~2/3).
     */
    private const val RESTRICTIVE_START_PROBABILITY = 2.0 / 3.0

    /** Max. Solver-Läufe der Eindeutigkeitsprüfung mit Nachschärfen pro Versuch (Issue #59). */
    private const val MAX_UNIQUENESS_RETRIES = 12

    /** Max. Ergänzungen für die logische Lösbarkeit pro Versuch (Issue #59). */
    private const val MAX_HUMAN_REPAIRS = 40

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

        // 3. Clues konstruktiv auswählen (Issue #59): Start-Clue pro Verdächtigem,
        //    AND-Zuspitzung am offensten Verdächtigen (Kandidatenzahl als Billig-Metric,
        //    kein Solver pro Schritt), harte Clue-Regeln per Konstruktion.
        val raw = suspects.flatMap {
            MurdokuClueGen.candidatesFor(it, solution, size, regions, victimPerson, objects, rng)
        }
        if (raw.isEmpty()) return AttemptOutcome.Rejected(AttemptRejectReason.NO_CANDIDATES)
        val all = capCandidates(raw, rng)
        report(GenerationPhase.COLLECT_CLUES)
        report(GenerationPhase.PRUNE)
        val constructed = constructClues(size, regions, victimCell, victimPerson, objects, all, difficulty, rng, cancelled)
        val ok = when (constructed) {
            is ConstructOutcome.Ok -> constructed
            is ConstructOutcome.Failed ->
                return AttemptOutcome.Rejected(constructed.reason, constructed.validation, constructed.humanResult)
        }

        // 4. Verifizieren EINMAL am Ende (checkLevel-Äquivalent, §12.2): mathematische
        //    Eindeutigkeit (Constraint Solver, volles Node-Limit) UND vollständige
        //    logische Lösbarkeit (Human Solver aus der Konstruktion, Issue #31).
        //    Danach wird das gelieferte Level nicht mehr verändert (assertShippable).
        val finalClues = ok.clues
        report(GenerationPhase.VERIFY)

        // finale Validierung mit vollem Node-Limit – harte Anforderung (§16.1)
        val finalValidation = LevelValidator.validate(size, regions, victimCell, objects, finalClues, victimPerson = victimPerson)
        if (finalValidation != ValidationResult.UNIQUE) {
            return AttemptOutcome.Rejected(rejectReasonFor(finalValidation), validation = finalValidation)
        }

        val culprit = MurdokuRules.culprit(solution, size, regions, victimCell, victimPerson)
        if (culprit < 0) return AttemptOutcome.Rejected(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)

        // Human-Solve-Lauf aus der Konstruktion wiederverwenden (Issue #31) – der
        // letzte erfolgreiche Lauf lief exakt auf finalClues. ConstructOutcome.Ok
        // ist nur bei FULLY_SOLVABLE möglich, ein erneuter Check wäre toter Code.
        val human = ok.human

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
     * Deckel für die Kandidaten-Menge: begrenzt die Kandidaten der konstruktiven
     * Auswahl (Issue #59) auf eine handhabbare Größe. Zufällige Auswahl – zwei
     * stratifizierte Varianten (pro Verdächtigem/Familie bzw. absolute Clues zuerst,
     * Konzept §11.3) wurden gemessen und verworfen (0 bzw. 6 akzeptierte Versuche
     * bei Seed 55/7x7 statt zuverlässig akzeptierter Level mit Zufallsauswahl).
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
        // Bewegliches Opfer (Issue #57): Der menschliche Löser kennt den Tatort nicht
        // – das Opfer wird per Elimination platziert wie jede Person ohne Clues.
        victimCell = -1,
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
     * Konstruktive Clue-Auswahl (Issue #59) – ersetzt Pruning + Reparatur:
     *  1. Pro Verdächtigem genau ein Start-Clue: mit ~2/3 der restriktivste Kandidat
     *     (kleinste Domain), mit ~1/3 ein zufälliger breiter (Abwechslung).
     *  2. AND-Zuspitzung: Am jeweils offensten Verdächtigen (meiste Kandidatenplätze,
     *     Billig-Metric über [MurdokuClueEval.violated], KEIN Solver-Aufruf pro
     *     Schritt) wird ein weiterer wahrer Clue ergänzt, bis jede Domain eine
     *     Zelle umfasst. Harte Regeln gelten per Konstruktion ([canAdd]): keine
     *     doppelten Signaturen, max. 1 exakter Achsen-Clue pro Person, max. 1
     *     Line-Clue-Verdächtiger pro Level, Family-Caps.
     *  3. checkLevel EINMAL am Ende: Eindeutigkeit (Constraint Solver) und
     *     vollständige logische Lösbarkeit (Human Solver). Bei Mehrdeutigkeit wird
     *     gezielt ein unterscheidender wahrer Clue nachgeschärft (max.
     *     [MAX_UNIQUENESS_RETRIES] Solver-Läufe); fehlt dem Human Solver
     *     Information, werden weitere wahre Clues ergänzt (max. [MAX_HUMAN_REPAIRS]).
     *     Danach wird das Set nicht mehr verändert (assertShippable-Disziplin).
     */
    private fun constructClues(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        victimPerson: Int,
        objects: IntArray,
        candidates: List<MurdokuClue>,
        difficulty: Difficulty,
        rng: MurdokuRng,
        cancelled: () -> Boolean
    ): ConstructOutcome {
        val cellCount = size * size
        val walkable = walkableCellsOf(objects.toList()).toSet()
        val blocked = CandidateSets.blockedCells(objects, cellCount, walkable)
        val suspects = candidates.map { it.suspect }.distinct()
        val cap = MurdokuClueGen.familyCapFor(suspects.size)
        val rank = MurdokuClueGen.removalRank(difficulty)
        val preferHardClues = difficulty == Difficulty.HARD || difficulty == Difficulty.VERY_HARD
        // Präferenz-Reihenfolge pro Verdächtigem: EASY/MEDIUM behalten absolute/einfache
        // Clues, HARD/VERY_HARD bevorzugen komplexe – Zufall innerhalb gleicher Ränge.
        val bySuspect = candidates.groupBy { it.suspect }.mapValues { (_, list) ->
            val sign = if (preferHardClues) -1 else 1
            rng.shuffled(list.toMutableList()).sortedBy { sign * (rank[it.type] ?: 0) }
        }
        val current = mutableListOf<MurdokuClue>()

        /** Harte Clue-Regeln (Konzept §12.2) – per Konstruktion erzwungen.
         *  [relaxCaps] lässt Family-Caps zu, wenn sonst kein wahrer Clue addierbar ist
         *  (Caps sind ein weiches Vielfaltsziel, keine Ablehnungsursache). */
        fun canAdd(clue: MurdokuClue, relaxCaps: Boolean = false): Boolean {
            // keine doppelten Signaturen (gleicher Hinweis-Text)
            val sig = clueSignature(clue)
            if (current.any { clueSignature(it) == sig }) return false
            // pro Verdächtigem max. 1 exakter Achsen-Clue (kein Pin)
            if (clue.type in ClueFamilies.EXACT_AXIS_TYPES &&
                current.any { it.suspect == clue.suspect && it.type in ClueFamilies.EXACT_AXIS_TYPES }) return false
            // max. 1 Verdächtiger mit Line-Clue pro Level
            if (clue.type in ClueFamilies.LINE_TYPES &&
                current.any { it.suspect != clue.suspect && it.type in ClueFamilies.LINE_TYPES }) return false
            // Family-Caps (Abwechslung der Clue-Familien) – bevorzugt, notfalls relaxiert
            if (!relaxCaps) {
                val family = MurdokuClueGen.familyOf(clue.type)
                if (current.count { MurdokuClueGen.familyOf(it.type) == family } >= cap) return false
            }
            return true
        }

        /**
         * Kandidatenplätze von [suspect] unter [clues]: Zellen, auf denen eine
         * Trial-Belegung keinen Clue definitiv verletzt. Billig-Metric für die
         * Zuspitzung – bewusst KEIN Constraint-Solver.
         */
        fun domainOf(suspect: Int, clues: List<MurdokuClue>): List<Int> {
            val values = IntArray(cellCount)
            val personCell = IntArray(size + 1) { -1 }
            val out = mutableListOf<Int>()
            for (cell in 0 until cellCount) {
                if (blocked[cell]) continue
                values[cell] = suspect
                personCell[suspect] = cell
                if (clues.none { MurdokuClueEval.violated(it, values, size, regions, victimCell, objects, personCell, victimPerson) }) {
                    out.add(cell)
                }
                values[cell] = 0
                personCell[suspect] = -1
            }
            return out
        }

        // 1. Start-Clue pro Verdächtigem (restriktiv ~2/3, breit ~1/3)
        for (s in suspects) {
            val addable = bySuspect[s].orEmpty().filter { canAdd(it, relaxCaps = true) }
            if (addable.isEmpty()) {
                return ConstructOutcome.Failed(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)
            }
            val clue = if (rng.chance(RESTRICTIVE_START_PROBABILITY)) {
                addable.minByOrNull { domainOf(s, listOf(it)).size } ?: return ConstructOutcome.Failed(
                    AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE
                )
            } else {
                rng.pick(addable)
            }
            current.add(clue)
        }

        // 2. AND-Zuspitzung am offensten Verdächtigen, bis jede Domain eine Zelle
        //    umfasst. Nur Clues, die die Domain tatsächlich verkleinern, werden
        //    ergänzt – sonst Plateau: die Domain-Metric sieht Zeilen/Spalten-Konflikte
        //    zwischen Personen nicht, die letzte Unterscheidung macht checkLevel (3.).
        var sharpenBudget = suspects.size * 3 + 20
        while (sharpenBudget-- > 0) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val open = suspects.map { it to domainOf(it, current) }
                .filter { it.second.size > 1 }
                .sortedByDescending { it.second.size }
            if (open.isEmpty()) break
            var added = false
            for ((s, domain) in open) {
                val addable = bySuspect[s].orEmpty().filter { it !in current && canAdd(it) }
                val best = addable.minByOrNull { domainOf(s, current + it).size }
                if (best != null && domainOf(s, current + best).size < domain.size) {
                    current.add(best)
                    added = true
                    break
                }
            }
            if (!added) break // Plateau der Billig-Metric -> checkLevel entscheidet
        }

        // 3. Eindeutigkeit EINMAL am Ende prüfen; bei Mehrdeutigkeit gezielt
        //    unterscheidende wahre Clues nachschärfen (max. MAX_UNIQUENESS_RETRIES).
        val pruneLimit = pruneNodeLimitFor(size)
        var validation = LevelValidator.validate(size, regions, victimCell, objects, current, pruneLimit, victimPerson)
        var retries = 0
        while (validation == ValidationResult.MULTIPLE && retries < MAX_UNIQUENESS_RETRIES) {
            retries++
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            // Bewegliches Opfer (Issue #57): Opfer nicht fixieren, Täter-Bedingung
            // gilt in der Lösungssuche des Solvers.
            val solver = MurdokuSolver(
                size, regions, victimCell, IntArray(cellCount), current, objects, walkable, victimPerson
            )
            solver.nodeLimit = pruneLimit
            val solutions = solver.findSolutions(2)
            if (solutions.size < 2) break
            // Alle Kandidaten sind in der Lösung wahr; ein Clue, der in der zweiten
            // Lösung NICHT holds, unterscheidet die Lösungen sicher (eliminiert sie).
            val differing = suspects.filter { solutions[0].indexOf(it) != solutions[1].indexOf(it) }
            fun pickDistinguishing(s: Int, relaxed: Boolean) =
                bySuspect[s].orEmpty().firstOrNull { c ->
                    c !in current && canAdd(c, relaxed) &&
                        !MurdokuClueEval.holds(c, solutions[1], size, regions, victimCell, objects)
                }
            val sharpened = differing.firstNotNullOfOrNull { s ->
                pickDistinguishing(s, false) ?: pickDistinguishing(s, true)
            }
            if (sharpened == null) return ConstructOutcome.Failed(AttemptRejectReason.NOT_UNIQUE, validation)
            current.add(sharpened)
            validation = LevelValidator.validate(size, regions, victimCell, objects, current, pruneLimit, victimPerson)
        }
        if (validation != ValidationResult.UNIQUE) {
            return ConstructOutcome.Failed(rejectReasonFor(validation), validation)
        }

        // 4. Vollständige logische Lösbarkeit EINMAL prüfen; fehlende Information
        //    durch weitere wahre Clues ergänzen (AND-Zuspitzung statt Rückhol-Reparatur).
        //    Gezielt: Bevorzugt Clues der Verdächtigen, an deren Restkandidaten der
        //    Human Solver hängen geblieben ist (finalState.candidates).
        var human = humanOutcome(size, regions, victimCell, victimPerson, objects, current)
        var repairs = 0
        while (human.result != HumanSolveResult.FULLY_SOLVABLE && repairs < MAX_HUMAN_REPAIRS) {
            repairs++
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val focus = suspects.filter { (human.finalState.candidates.getOrNull(it)?.size ?: 0) > 1 }
            val order = if (focus.isNotEmpty()) focus + (suspects - focus.toSet()) else suspects
            // ergänzenswerten Clue suchen: zuerst mit Family-Caps, notfalls relaxiert
            fun pickNext(persons: List<Int>, relaxed: Boolean) = persons
                .flatMap { s -> bySuspect[s].orEmpty().map { s to it } }
                .filter { it.second !in current && canAdd(it.second, relaxed) }
                .minByOrNull { (_, c) -> domainOf(c.suspect, current + c).size }
            val next = pickNext(order, false) ?: pickNext(order, true)
            if (next == null) {
                return ConstructOutcome.Failed(AttemptRejectReason.NOT_HUMAN_SOLVABLE, null, human.result)
            }
            current.add(next.second)
            human = humanOutcome(size, regions, victimCell, victimPerson, objects, current)
        }
        if (human.result != HumanSolveResult.FULLY_SOLVABLE) {
            return ConstructOutcome.Failed(AttemptRejectReason.NOT_HUMAN_SOLVABLE, null, human.result)
        }
        return ConstructOutcome.Ok(current.toList(), human)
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
     * Reduziertes Node-Limit für Prune-Checks (Issue #31): Prune-Kandidaten sind
     * Teilmengen eines bereits als eindeutig validierten Sets – die Lösungszahl ist
     * klein, das volle Limit (bis 150 Mio. Knoten bei 16x16) braucht es hier nicht.
     * ABORTED wirkt konservativ: Der Clue bleibt stehen.
     */
    internal fun pruneNodeLimitFor(size: Int): Long = LevelValidator.nodeLimitFor(size) / 10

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
