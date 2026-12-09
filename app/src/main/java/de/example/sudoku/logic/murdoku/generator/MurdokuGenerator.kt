package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.difficulty.DifficultyAnalyzer
import de.example.sudoku.logic.murdoku.difficulty.DifficultyMetrics
import de.example.sudoku.logic.murdoku.rules.CandidateSets
import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.solver.DeductionEngine
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.HumanSolveOutcome
import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.logic.murdoku.validation.AttemptDiagnostics
import de.example.sudoku.logic.murdoku.validation.AttemptRejectReason
import de.example.sudoku.logic.murdoku.validation.LevelValidator
import de.example.sudoku.logic.murdoku.validation.ValidationResult
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.personLabel
import kotlinx.coroutines.CancellationException
import de.example.sudoku.model.walkableCellsOf

/**
 * Generator für Murdoku-Level (Lösung zuerst, Clues danach) – gleiche Phasen wie
 * das Referenzprojekt murdoku (src/engine/generator/Generator.ts):
 *
 *  1. Gebiete partitionieren und eine gültige Lösung platzieren (genau ein
 *     Verdächtiger im Opfer-Gebiet ⇒ eindeutiger Täter), siehe [MurdokuBoardGen].
 *  2. Semantische Möblierung nach Archetyp-Rezepten, siehe [MurdokuFurnishing].
 *  2b. Brett-Clues (Referenz: boardClues): HARD startet mit einem Angebot wahrer
 *      Brett-Clues („genau N Personen auf Objekt T“ / „genau N Gebiete sind leer“),
 *      auf dem die Konstruktion lehnt; MEDIUM zieht sich 35 % einen Bonus, und das
 *      Prune behaelt nur die benoetigten (Referenz: offerHardBoardClues,
 *      bonusBoardClue, pruneClues). EASY bleibt sauber.
 *  3. Clues KONSTRUKTIV aufbauen mit dem Human Solver als Orakel im Loop
 *     (Referenz: constructLogicClues):
 *       a. TIGHTEN – pro Verdächtigem ein Start-Clue (meist engster, ~1/3–1/2
 *          bewusst breit), dann AND-Teile ergänzen, bis der Human Solver das
 *          Level vollständig vorwärts löst.
 *       b. Eindeutigkeit – bei Mehrdeutigkeit gezielt unterscheidende wahre
 *          Clues nachschärfen (max. [MAX_UNIQUENESS_RETRIES] Solver-Läufe).
 *       c. LOOSEN – überflüssige AND-Teile entfernen und Einzel-Clues durch
 *          breitere Kandidaten ersetzen, bis die Ziel-Schwierigkeit (Technik-
 *          Rang aus [DifficultyAnalyzer]) erreicht ist, ohne sie zu über-
 *          schreiten. Lockerere Clues ⇒ härteres, offeneres Level.
 *       d. HARD: möglichst viele Verdächtige auf breite harte Clues umstellen
 *          (Kompositionsziel, Referenz: 2a-hard) und im Score belohnen.
 *       e. EASY: kurze Ketten statt Direkt-Pins (Start-Domain 2–4 Zellen),
 *          Opfer wird zuletzt platziert, Rang ≤ 2.
 *     Harte Clue-Regeln gelten per Konstruktion ([canAdd]/[swapOk]): keine
 *     Duplikate, max. 1 exakter Achsen-Clue pro Person, max. 1 Line-Clue pro
 *     Level, Family-Caps.
 *  4. Anker-Regel (Referenz: countAnchors): Ab MEDIUM darf KEIN Verdächtiger
 *     direkt aus seinem eigenen Start-Clue platzierbar sein (Easy: max. 1).
 *  5. Verifizieren EINMAL am Ende (checkLevel-Äquivalent): Constraint Solver
 *     ([LevelValidator]) muss genau eine Lösung finden, der Human Solver wurde
 *     in der Konstruktion bereits als Orakel benutzt; danach wird das Level
 *     nicht mehr verändert (assertShippable-Disziplin).
 *
 *  Best-of-N (Referenz: pickBestLevel): Mehrere Versuche mit abgeleiteten Seeds;
 *  das BESTE Level gewinnt (Score = strukturelle Clue-Qualität + Rang-Fit +
 *  Hard-Komposition), mit Early-Stop beim Ideal-Kandidaten (Referenz: isIdeal)
 *  und Soft-Deadline: Sobald ein Kandidat existiert, wird nur noch bis zur
 *  halben Budget-Zeit nach Besserem gesucht.
 *
 *  Determinismus (Konzept §11.1, Issue #27): Der Ablauf eines Versuchs hängt
 *  ausschließlich vom Seed ab – Zeitbudget wird NUR zwischen Versuchen geprüft
 *  (auch die Soft-Deadline entscheidet nur zwischen Versuchen), niemals als
 *  Entscheidungskriterium innerhalb eines Versuchs.
 */
/** Phasen eines Generierungsversuchs (für den Ladebalken in der UI). */
enum class GenerationPhase { PLACE_SOLUTION, FURNISH, COLLECT_CLUES, TIGHTEN, LOOSEN, VERIFY }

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
 * Ergebnis der konstruktiven Clue-Auswahl: fertiges Clue-Set inklusive des
 * erfolgreichen Human-Solve-Laufs, oder der Ablehnungsgrund des Versuchs.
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

    /** Deckel für die Kandidaten-Menge pro Versuch (Loosen testet jeden Kandidaten per Solver). */
    private const val MAX_CANDIDATES = 400

    /**
     * Wahrscheinlichkeit für einen breiten (statt restriktiven) Start-Clue pro
     * Verdächtigem (Referenz: broadStartChance 0.35 normal, 0.5 für Hard). MEDIUM
     * liegt höher als die Referenz, weil unser engstes Clue-Vokabular deutlich
     * enger pinnt (Einzell-Domains) – breite Starts zwingen den Tighten-Pass zu
     * AND-Teilen und damit zu moderaten Verbund-Domains (Referenz-Niveau).
     */
    private const val BROAD_START_PROBABILITY = 0.35
    private const val BROAD_START_PROBABILITY_MEDIUM = 0.6
    private const val BROAD_START_PROBABILITY_HARD = 0.5

    /** Wie viele der losemöglichen Kandidaten der Widen-Pass proliest (Referenz: WIDEN_SCAN). */
    private const val WIDEN_SCAN = 8

    /** Easy: Start-Domain-Größe für kurze Eliminationsketten (Referenz: SHORT_CHAIN_CELLS). */
    private const val SHORT_CHAIN_CELLS = 4

    /** Guard für den Tighten-Loop (AND-Teile pro Versuch). */
    private const val MAX_TIGHTEN_PARTS = 60

    /** Guard für die Anker-Reparatur. */
    private const val MAX_ANCHOR_REPAIRS = 200

    /** Guard für die Family-Cap-Reparatur. */
    private const val MAX_CAP_REPAIRS = 100

    /** Max. Solver-Läufe der Eindeutigkeitsprüfung mit Nachschärfen pro Versuch (Issue #59). */
    private const val MAX_UNIQUENESS_RETRIES = 12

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

    private fun isHardTarget(difficulty: Difficulty): Boolean =
        difficulty == Difficulty.HARD || difficulty == Difficulty.VERY_HARD

    /**
     * Generiert ein eindeutiges, vollständig logisch lösbares Murdoku-Level.
     * [seed] = null ⇒ zufälliger Seed; gleicher Seed ⇒ gleiches Level (Konzept §11.1).
     * [budgetMs] ist eine HARTE Obergrenze für die Gesamtlaufzeit und wird nur
     * zwischen Versuchen geprüft (Issue #27) – wie die Soft-Deadline: Sobald ein
     * Kandidat existiert, wird nur noch bis [softDeadlineMs] nach Besserem gesucht
     * (Referenz: pickBestLevel soft budget), ein Ideal-Kandidat stoppt sofort.
     * Best-of-N: aus bis zu [MAX_ATTEMPTS] Versuchen wird das beste Level gewählt –
     * Score = strukturelle Clue-Qualität ([scoreLevel]) + Rang-Fit
     * ([DifficultyAnalyzer.fitPenalty]) + Hard-Komposition. Wirft
     * [GenerationException], wenn keines gefunden wurde.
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
        /** Abbruch-Check (z. B. Nutzer drückt Abbrechen): wirft CancellationException. */
        cancelled: () -> Boolean = { false }
    ): GeneratedMurdokuLevel {
        require(size in 4..16) { "size muss in 4..16 liegen, war $size" }
        val baseSeed = seed ?: MurdokuRng((System.nanoTime() xor System.currentTimeMillis())).nextLong()
        val startMs = System.currentTimeMillis()
        val deadline = startMs + budgetMs
        val softDeadline = startMs + softDeadlineMs(budgetMs)

        var best: CandidateLevel? = null
        var bestScore = Int.MAX_VALUE
        for (attempt in 0 until MAX_ATTEMPTS) {
            // Budget und Soft-Deadline nur als harte Grenzen ZWISCHEN Versuchen
            // (Issue #27): Ein begonneneter Versuch läuft immer komplett durch.
            if (System.currentTimeMillis() > deadline) break
            if (System.currentTimeMillis() > softDeadline && best != null) break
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
                            elapsedMs = System.currentTimeMillis() - attemptStart,
                            maxRank = DifficultyAnalyzer.techniqueRank(outcome.candidate.metrics)
                        )
                    )
                    // Lösbarkeit und Schwierigkeits-Fit zählen stärker als reine Clue-Anzahl (§12.3)
                    val structural = scoreLevel(outcome.candidate.level)
                    val fit = DifficultyAnalyzer.fitPenalty(outcome.candidate.metrics, difficulty)
                    val composition = hardScoreAdjustment(outcome.candidate.level, outcome.candidate.metrics, difficulty)
                    val score = structural + fit + composition
                    if (score < bestScore) {
                        best = outcome.candidate
                        bestScore = score
                    }
                    if (isIdeal(outcome.candidate.level, outcome.candidate.metrics, difficulty)) break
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
     * Soft-Deadline (Referenz: pickBestLevel soft budget): Sobald ein Kandidat
     * existiert, wird nur noch bis zu dieser Zeit nach Besserem gesucht – aber
     * nie kürzer als 5 s (kleine Budgets) und nie länger als das Budget selbst.
     */
    internal fun softDeadlineMs(budgetMs: Long): Long =
        maxOf(budgetMs / 2, minOf(budgetMs, 5_000L))

    /**
     * Early-Stop-Bedingung (Referenz: isIdeal): strukturell sauberes Level, dessen
     * tatsächliche Klasse EXAKT dem Ziel entspricht – für Hard genügt das
     * Kompositionsziel mit Rang-Floor (Referenz: maxRank >= medium-Rang &&
     * hardClueCount >= want). Solche Kandidaten lassen sich durch weitere
     * Versuche prinzipiell nicht verbessern.
     */
    internal fun isIdeal(level: GeneratedMurdokuLevel, metrics: DifficultyMetrics, difficulty: Difficulty): Boolean {
        // Referenz: pins === 0 && countLineClues === 0 – Pin-Paare sind per Konstruktion
        // ausgeschlossen, Line-Clues duerfen im Ideal-Level gar nicht vorkommen.
        if (level.clues.any { !it.isBoardClue && it.type in MurdokuClueGen.LINE_TYPES }) return false
        if (!isStructurallyClean(level)) return false
        if (isHardTarget(difficulty)) {
            return DifficultyAnalyzer.classify(metrics).ordinal >= Difficulty.MEDIUM.ordinal &&
                ClueFamilies.hardClueSuspects(level.clues) >= wantHardClues(level.clues)
        }
        return DifficultyAnalyzer.classify(metrics) == difficulty
    }

    /** Hard-Kompositionsziel: Mehrheit der Verdächtigen trägt einen harten Clue (Referenz: 0.6). */
    internal fun wantHardClues(clues: List<MurdokuClue>): Int =
        maxOf(1, kotlin.math.round(clues.map { it.suspect }.distinct().size * 0.6).toInt())

    /**
     * Score-Zuschlag für Hard-Ziele (Referenz: scoreLevel target === 'hard'):
     * viele harte Clues, offenes Brett (Start-Breadth) und Ketten-Techniken im
     * Lösungsweg werden belohnt (negativ = besser).
     */
    private fun hardScoreAdjustment(
        level: GeneratedMurdokuLevel,
        metrics: DifficultyMetrics,
        difficulty: Difficulty
    ): Int {
        if (!isHardTarget(difficulty)) {
            // Referenz breadthPenalty (startCoverage): Easy/Medium bevorzugen ein
            // engeres Start-Brett (mehr Zellen durch Clues abgedeckt) – offene
            // Kandidaten erhoehen den Score proportional zur Durchschnitts-Domain.
            return kotlin.math.round(startBreadth(level) * 4).toInt()
        }
        return -ClueFamilies.hardClueSuspects(level.clues) * 200 -
            metrics.chainSteps * 150 -
            kotlin.math.round(startBreadth(level) * 3).toInt()
    }

    /**
     * Start-Breadth (Referenz: startCoverage/avgBreadth): durchschnittliche
     * Start-Domain-Größe über alle Verdächtigen – nur mit den eigenen Clues und
     * ohne andere Personen. Ein hoher Wert bedeutet ein offenes Brett.
     */
    internal fun startBreadth(level: GeneratedMurdokuLevel): Double {
        val size = level.size
        val cellCount = size * size
        val regions = level.regions.toIntArray()
        val objects = level.objects.toIntArray()
        val walkable = walkableCellsOf(level.objects).toSet()
        val blocked = CandidateSets.blockedCells(objects, cellCount, walkable)
        val suspects = level.clues.map { it.suspect }.distinct()
        if (suspects.isEmpty()) return 0.0
        val values = IntArray(cellCount)
        val personCell = IntArray(size + 1) { -1 }
        var sum = 0
        for (s in suspects) {
            val own = level.clues.filter { it.suspect == s }
            for (cell in 0 until cellCount) {
                if (blocked[cell]) continue
                values[cell] = s
                personCell[s] = cell
                if (own.none {
                        MurdokuClueEval.violated(
                            it, values, size, regions, level.victimCell, objects, personCell, level.victimPerson,
                            features = MurdokuBoardFeatures(
                                windows = level.windows.toBooleanArray(),
                                outsideRegions = level.outsideRegions.toBooleanArray()
                            )
                        )
                    }
                ) sum++
                values[cell] = 0
                personCell[s] = -1
            }
        }
        return sum.toDouble() / suspects.size
    }

    /**
     * Early-Stop-Hilfsbedingung: true, wenn ein Level strukturell sauber ist –
     * ohne jeden Malus-Term aus [scoreLevel] (wie isIdeal im Referenzprojekt:
     * keine Pins, keine überzähligen Line-Clues, keine Duplikate, Caps ok).
     */
    internal fun isStructurallyClean(level: GeneratedMurdokuLevel): Boolean =
        scoreLevel(level) == 0

    /**
     * Bewertet ein fertiges Level anhand struktureller Clue-Eigenschaften
     * (Referenz: scoreLevel – KEIN Clue-Anzahl-Term, der würde triviale
     * Pin-Level bevorzugen). Niedrigerer Score = besser:
     *  - Pins (zwei exakte Achsen-Clues beim selben Verdächtigen): stark bestraft
     *  - Line-Clues: bestraft (koordinatenhaft, langweilig)
     *  - Doppelte Clues: bestraft
     *  - Family-Cap-Verletzungen: bestraft
     */
    internal fun scoreLevel(level: GeneratedMurdokuLevel): Int {
        // Brett-Clues (suspect = 0) sind keine Verdächtigen-Clues – Pins, Line-Clues,
        // Duplikate und Family-Caps werten nur die Hinweise der Verdächtigen.
        val clues = level.clues.filter { !it.isBoardClue }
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
        // Family-Cap (Referenz: feine Familien, line/direction Cap 1, sonst 2):
        // +20 pro Verletzung
        for ((fam, count) in MurdokuClueGen.fineFamilyCounts(clues)) {
            val cap = MurdokuClueGen.familyCapOf(fam)
            if (count > cap) score += (count - cap) * 20
        }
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
        // Merkmale pro Person (Referenz: attributes – zufällige Looks, deterministisch
        // ueber den Seed). Das Opfer bekommt ebenfalls Merkmale (fuer die Auswertung),
        // sie werden in der UI aber nie angezeigt.
        val attributes = IntArray(size + 1).also { arr ->
            for (p in 1..size) {
                arr[p] = MurdokuTraits.pack(
                    male = rng.nextLong() and 1L != 0L,
                    beard = rng.nextLong() and 1L != 0L,
                    glasses = rng.nextLong() and 1L != 0L,
                    bald = rng.nextLong() and 1L != 0L,
                    hair = (rng.nextInt(MurdokuTraits.HAIR_COUNT) + 1)
                )
            }
        }
        // 1a. Brett-Features (Referenz: placeWindows / Room.outside):
        //     Fenster mit 50 % Chance, dann 2..6 am Brettrand (die Zelle besitzt
        //     das Fenster an einer ihrer Rand-Seiten); Außenbereiche über das Theme.
        val windows = BooleanArray(size * size)
        if (rng.chance(0.5)) {
            val border = (0 until size * size).filter { c ->
                val r = c / size
                val cc = c % size
                r == 0 || r == size - 1 || cc == 0 || cc == size - 1
            }
            val count = minOf(border.size, 2 + rng.nextInt(5))
            for (c in rng.shuffled(border.toMutableList()).take(count)) windows[c] = true
        }
        val outsideRegions = BooleanArray(regionCount) { i -> roomNames[i].lowercase() in outdoorSet }
        val features = MurdokuBoardFeatures(windows = windows, outsideRegions = outsideRegions)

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

        // 3. Clues konstruktiv aufbauen: Tighten → Eindeutigkeit → Loosen
        //    (Human Solver als Orakel, Referenz: constructLogicClues)
        val raw = suspects.flatMap {
            MurdokuClueGen.candidatesFor(it, solution, size, regions, victimPerson, objects, rng, attributes, features)
        }
        if (raw.isEmpty()) return AttemptOutcome.Rejected(AttemptRejectReason.NO_CANDIDATES)
        val all = capCandidates(raw, rng)
        report(GenerationPhase.COLLECT_CLUES)
        report(GenerationPhase.TIGHTEN)
        // Brett-Clues (Referenz: trueBoardClues): für HARD wird dem Aufbau vorab ein
        // Angebot wahrer Brett-Clues mitgegeben, auf dem die Konstruktion lehnt
        // (Referenz: offerHardBoardClues); MEDIUM zieht sich seinen Bonus (35 %)
        // im Aufbau selbst, EASY bleibt sauber.
        val trueBoard = trueBoardClues(size, regions, objects, solution)
        val offeredBoard = when {
            difficulty == Difficulty.HARD || difficulty == Difficulty.VERY_HARD ->
                rng.shuffled(trueBoard).take(offerBoardClueCap(trueBoard.size, suspects.size))
            else -> emptyList()
        }
        val constructed = constructClues(size, regions, victimCell, victimPerson, objects, all, difficulty, rng, offeredBoard, trueBoard, cancelled, attributes, features)
        val ok = when (constructed) {
            is ConstructOutcome.Ok -> constructed
            is ConstructOutcome.Failed ->
                return AttemptOutcome.Rejected(constructed.reason, constructed.validation, constructed.humanResult)
        }
        report(GenerationPhase.LOOSEN)

        // 4. Verifizieren EINMAL am Ende (checkLevel-Äquivalent, §12.2): mathematische
        //    Eindeutigkeit (Constraint Solver, volles Node-Limit). Die vollständige
        //    logische Lösbarkeit hat der Human Solver als Konstruktions-Orakel gezeigt
        //    (ConstructOutcome.Ok nur bei FULLY_SOLVABLE). Danach wird das gelieferte
        //    Level nicht mehr verändert (assertShippable).
        val finalClues = ok.clues
        report(GenerationPhase.VERIFY)

        // finale Validierung mit vollem Node-Limit – harte Anforderung (§16.1)
        val finalValidation = LevelValidator.validate(size, regions, victimCell, objects, finalClues, victimPerson = victimPerson, attributes = attributes, features = features)
        if (finalValidation != ValidationResult.UNIQUE) {
            return AttemptOutcome.Rejected(rejectReasonFor(finalValidation), validation = finalValidation)
        }

        val culprit = MurdokuRules.culprit(solution, size, regions, victimCell, victimPerson)
        if (culprit < 0) return AttemptOutcome.Rejected(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)

        val human = ok.human

        // Ehrliches Schwierigkeits-Label (Referenz: tierFor/rankToTier): Das Level
        // wird nach dem Rang benannt, den sein Lösungsweg tatsächlich braucht – ein
        // Hard-Ziel bleibt hard, wenn es das Kompositionsziel erfüllt oder den
        // härtesten Rang braucht; sonst heißt es so, wie es wirklich ist.
        val honestTier = honestTierOf(difficulty, human.metrics, finalClues)

        val level = GeneratedMurdokuLevel(
            title = "Generiert ${baseSeed + attempt}",
            size = size,
            seed = baseSeed + attempt,
            difficulty = difficultyTag(honestTier),
            regions = regions.toList(),
            objects = objects.toList(),
            carpetCells = furnishResult.carpetCells.toList(),
            givens = List(size * size) { 0 },
            solution = solution.toList(),
            victimCell = victimCell,
            victimPerson = victimPerson,
            clues = finalClues,
            names = namesByInitial(size, victimPerson, rng),
            attributes = attributes.drop(1).toList(),
            regionNames = regionNames,
            roomNames = roomNames,
            themeId = theme.id,
            colorSchemeIndex = colorSchemeIndex.coerceIn(MurdokuColorSchemes.ALL.indices),
            windows = windows.toList(),
            outsideRegions = outsideRegions.toList()
        )
        return AttemptOutcome.Accepted(CandidateLevel(level, human.metrics))
    }

    /**
     * Kandidaten-Deckelung (Konzept §11.3, Issue #59): zufällige Auswahl auf
     * [MAX_CANDIDATES] – zwei stratifizierte Varianten wurden gemessen und verworfen.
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
        clues: List<MurdokuClue>,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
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
        // (Multi-Eliminationsregel), damit die Loosen-/Tighten-Loops nicht ausufern
        stepLimit = 250,
        attributes = attributes,
        features = features,
        // Generator-Annahme (Referenz noCaseSplit): ohne CaseSplit, Forcing
        // nur mit ~2 offensichtlichen Schritten – ein Level, das eine echte
        // Fallunterscheidung braucht, ist nicht als menschlich lösbar akzeptiert.
        engine = DeductionEngine(DeductionEngine.generatorRules())
    )

    /**
     * Konstruktiver Clue-Aufbau (Referenz: constructLogicClues/constructEasyClues):
     *
     *  1. Start-Clue pro Verdächtigem: engster Kandidat (~2/3) oder bewusst breiter
     *     (~1/3; Hard ~1/2, bevorzugt aus den harten Familien).
     *  2. TIGHTEN (Orakel = Human Solver): AND-Teile ergänzen, bis das Level
     *     vollständig vorwärts lösbar ist – die Billig-Metric [domainOf] sortiert
     *     nur, welcher Teil am meisten bringt (größte offene Domain zuerst).
     *  3. Eindeutigkeit: bei Mehrdeutigkeit gezielt unterscheidende wahre Clues
     *     nachschärfen (max. [MAX_UNIQUENESS_RETRIES] Solver-Läufe).
     *  4. LOOSEN (Orakel = Human Solver): überflüssige AND-Teile entfernen, dann
     *     Einzel-Clues durch breitere Kandidaten ersetzen, bis der Ziel-Rang
     *     erreicht ist (nie darüber hinaus). Hard: Verdächtige bevorzugt auf
     *     breite harte Clues umstellen. Easy: kurze Ketten (2–4 Zellen) und
     *     Opfer-zuletzt-Regel.
     *  5. Anker-Regel: ab Medium darf kein Verdächtiger aus dem Start-Clue direkt
     *     platzierbar sein (Easy: max. 1); Anker werden nach Möglichkeit durch
     *     breitere Clues repariert, sonst wird der Versuch verworfen.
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
        offeredBoardClues: List<MurdokuClue>,
        trueBoardClues: List<MurdokuClue>,
        cancelled: () -> Boolean,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ): ConstructOutcome {
        val cellCount = size * size
        val walkable = walkableCellsOf(objects.toList()).toSet()
        val blocked = CandidateSets.blockedCells(objects, cellCount, walkable)
        // Easy-Palette (Referenz: EASY_ALLOWED_TYPES): nur einfache Clue-Typen.
        val pool = if (difficulty == Difficulty.EASY) {
            candidates.filter { it.type in MurdokuClueGen.EASY_ALLOWED_TYPES }
        } else candidates
        if (pool.isEmpty()) return ConstructOutcome.Failed(AttemptRejectReason.NO_CANDIDATES)
        val suspects = pool.map { it.suspect }.distinct()
        val preferHardClues = isHardTarget(difficulty)
        // Präferenz-Reihenfolge pro Verdächtigem: EASY/MEDIUM behalten absolute/einfache
        // Clues, HARD/VERY_HARD bevorzugen komplexe – Zufall innerhalb gleicher Ränge.
        val rank = MurdokuClueGen.removalRank(difficulty)
        val bySuspect = pool.groupBy { it.suspect }.mapValues { (_, list) ->
            val sign = if (preferHardClues) -1 else 1
            rng.shuffled(list.toMutableList()).sortedBy { sign * (rank[it.type] ?: 0) }
        }
        val current = mutableListOf<MurdokuClue>()

        // Brett-Clues (Referenz: offerHardBoardClues/bonusBoardClue): Hard startet
        // mit dem Angebot im Set, damit der Aufbau darauf lehnt; Medium zieht sich
        // nach den Start-Clues einen Bonus (35 %), Easy bleibt sauber.
        current.addAll(offeredBoardClues)
        if (difficulty == Difficulty.MEDIUM && trueBoardClues.isNotEmpty() && rng.chance(0.35)) {
            current.add(rng.pick(trueBoardClues))
        }

        /** Harte Clue-Regeln (Konzept §12.2) – per Konstruktion erzwungen. */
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
            // Family-Caps (Referenz: feine Familien ueber die Blatt-Typen,
            // line/direction Cap 1, sonst 2) – bevorzugt, notfalls relaxiert
            if (!relaxCaps) {
                val used = MurdokuClueGen.fineFamilyCounts(current)
                for (t in MurdokuClueGen.leafTypes(clue)) {
                    val fam = MurdokuClueGen.cappedFamilyOf(t)
                    if ((used[fam] ?: 0) >= MurdokuClueGen.familyCapOf(fam)) return false
                }
            }
            return true
        }

        /**
         * Harte Clue-Regeln für einen TAUSCH (Referenz: widen/switch): der Kandidat
         * darf kein Duplikat eines ANDEREN Verdächtigen sein, die Family-Caps und
         * Achsen-/Line-Deckel gelten ohne den ersetzten Clue.
         */
        fun swapOk(cur: MurdokuClue, cand: MurdokuClue, relaxCaps: Boolean): Boolean {
            if (clueSignature(cand) == clueSignature(cur)) return false
            if (current.any { it !== cur && clueSignature(it) == clueSignature(cand) }) return false
            if (cand.type in ClueFamilies.EXACT_AXIS_TYPES &&
                current.any { it !== cur && it.suspect == cand.suspect && it.type in ClueFamilies.EXACT_AXIS_TYPES }) return false
            if (cand.type in ClueFamilies.LINE_TYPES &&
                current.any { it !== cur && it.type in ClueFamilies.LINE_TYPES }) return false
            if (!relaxCaps) {
                val used = MurdokuClueGen.fineFamilyCounts(current.filter { it !== cur && !it.isBoardClue })
                for (t in MurdokuClueGen.leafTypes(cand)) {
                    val fam = MurdokuClueGen.cappedFamilyOf(t)
                    if ((used[fam] ?: 0) >= MurdokuClueGen.familyCapOf(fam)) return false
                }
            }
            return true
        }

        /**
         * Kandidatenplätze von [suspect] unter [clues]: Zellen, auf denen eine
         * Trial-Belegung keinen Clue definitiv verletzt. Billig-Metric ohne Solver.
         */
        fun domainOf(suspect: Int, clues: List<MurdokuClue>): List<Int> {
            val values = IntArray(cellCount)
            val personCell = IntArray(size + 1) { -1 }
            val out = mutableListOf<Int>()
            for (cell in 0 until cellCount) {
                if (blocked[cell]) continue
                values[cell] = suspect
                personCell[suspect] = cell
                if (clues.none { MurdokuClueEval.violated(it, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features) }) {
                    out.add(cell)
                }
                values[cell] = 0
                personCell[suspect] = -1
            }
            return out
        }

        fun domainSizeOf(clue: MurdokuClue): Int = domainOf(clue.suspect, listOf(clue)).size

        /** Orakel: Human-Solve-Lauf auf dem aktuellen Set (Human Solver, nie Wanduhr). */
        fun rate(): HumanSolveOutcome = humanOutcome(size, regions, victimCell, victimPerson, objects, current, attributes, features)

        /** true, wenn der Lösungsweg die Ziel-Klasse höchstens erreicht (nie überschreitet). */
        fun withinTarget(h: HumanSolveOutcome): Boolean =
            DifficultyAnalyzer.classify(h.metrics).ordinal <= difficulty.ordinal

        /**
         * Breitester informativer Kandidat (Referenz: broadestIdx): lockerster
         * Nicht-Line-Clue, der noch etwas sagt (1 < Domain < begehbare Zellen).
         */
        fun broadestOf(list: List<MurdokuClue>): MurdokuClue? =
            list.asSequence()
                .filter { it.type !in ClueFamilies.LINE_TYPES }
                .map { it to domainSizeOf(it) }
                .filter { (_, d) -> d in 2 until walkable.size }
                .maxByOrNull { (_, d) -> d }?.first

        // 1. Start-Clue pro Verdächtigem
        val broadChance = when {
            preferHardClues -> BROAD_START_PROBABILITY_HARD
            difficulty == Difficulty.MEDIUM -> BROAD_START_PROBABILITY_MEDIUM
            else -> BROAD_START_PROBABILITY
        }
        for (s in suspects) {
            val addable = bySuspect[s].orEmpty().filter { canAdd(it, relaxCaps = true) }
            if (addable.isEmpty()) {
                return ConstructOutcome.Failed(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)
            }
            val clue = if (rng.chance(broadChance)) {
                // Hard: bevorzugt ein breiter Clue aus den harten Familien (Referenz 2a-hard)
                val hardPool = if (preferHardClues) addable.filter { ClueFamilies.isHardClue(it) } else emptyList()
                broadestOf(hardPool) ?: broadestOf(addable)
                    ?: addable.minByOrNull { domainSizeOf(it) }
            } else {
                addable.minByOrNull { domainSizeOf(it) }
            } ?: return ConstructOutcome.Failed(AttemptRejectReason.CONSTRAINTS_UNSATISFIABLE)
            current.add(clue)
        }

        // 2. TIGHTEN bis vollständig vorwärts lösbar (Orakel = Human Solver).
        //    AND-Teile am Verdächtigen mit der größten offenen Domain ergänzen.
        var human = rate()
        var tightenGuard = 0
        while (human.result != HumanSolveResult.FULLY_SOLVABLE && tightenGuard++ < MAX_TIGHTEN_PARTS) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val order = rng.shuffled(suspects)
                .sortedWith(compareBy({ s -> current.count { it.suspect == s } }, { s -> -domainOf(s, current).size }))
            var added = false
            for (s in order) {
                val domain = domainOf(s, current)
                if (domain.size <= 1) continue
                val addable = bySuspect[s].orEmpty().filter { it !in current && canAdd(it) }
                val best = addable.minByOrNull { domainOf(s, current + it).size }
                if (best != null && domainOf(s, current + best).size < domain.size) {
                    current.add(best)
                    added = true
                    break
                }
                // Notfall: jeder addbare Teil – Zeilen/Spalten-Konflikte zwischen
                // Personen sieht die Billig-Metric nicht, der Orakel-Lauf schon.
                val anyPart = addable.firstOrNull()
                if (anyPart != null) {
                    current.add(anyPart)
                    added = true
                    break
                }
            }
            if (!added) return ConstructOutcome.Failed(AttemptRejectReason.NOT_HUMAN_SOLVABLE, null, human.result)
            human = rate()
        }
        if (human.result != HumanSolveResult.FULLY_SOLVABLE) {
            return ConstructOutcome.Failed(AttemptRejectReason.NOT_HUMAN_SOLVABLE, null, human.result)
        }

        // 3. Eindeutigkeit: bei Mehrdeutigkeit gezielt unterscheidende wahre Clues
        //    nachschärfen (max. MAX_UNIQUENESS_RETRIES).
        val pruneLimit = pruneNodeLimitFor(size)
        var validation = LevelValidator.validate(size, regions, victimCell, objects, current, pruneLimit, victimPerson, features = features)
        var retries = 0
        while (validation == ValidationResult.MULTIPLE && retries < MAX_UNIQUENESS_RETRIES) {
            retries++
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            // Bewegliches Opfer (Issue #57): Opfer nicht fixieren, Täter-Bedingung
            // gilt in der Lösungssuche des Solvers.
            val solver = MurdokuSolver(
                size, regions, victimCell, IntArray(cellCount), current, objects, walkable, victimPerson, attributes, features
            )
            solver.nodeLimit = pruneLimit
            val solutions = solver.findSolutions(2)
            if (solutions.size < 2) break
            // Ein Clue, der in der zweiten Lösung NICHT gilt, unterscheidet sicher.
            val differing = suspects.filter { solutions[0].indexOf(it) != solutions[1].indexOf(it) }
            fun pickDistinguishing(s: Int, relaxed: Boolean) =
                bySuspect[s].orEmpty().firstOrNull { c ->
                    c !in current && canAdd(c, relaxed) &&
                        !MurdokuClueEval.holds(c, solutions[1], size, regions, victimCell, objects, personCell = null, victimPerson = victimPerson, attributes = attributes, features = features)
                }
            val sharpened = differing.firstNotNullOfOrNull { s ->
                pickDistinguishing(s, false) ?: pickDistinguishing(s, true)
            }
            if (sharpened == null) return ConstructOutcome.Failed(AttemptRejectReason.NOT_UNIQUE, validation)
            current.add(sharpened)
            human = rate() // kann durch den neuen Clue nicht schlechter werden, Rang neu messen
            validation = LevelValidator.validate(size, regions, victimCell, objects, current, pruneLimit, victimPerson, features = features)
        }
        if (validation != ValidationResult.UNIQUE) {
            return ConstructOutcome.Failed(rejectReasonFor(validation), validation)
        }

        // 4a. HARD: möglichst viele Verdächtige auf breite harte Clues umstellen
        //     (Referenz: 2a-hard) – nur solange lösbar und ohne Ziel zu überschreiten.
        if (preferHardClues) {
            for (s in rng.shuffled(suspects)) {
                if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
                if (current.count { it.suspect == s } != 1) continue
                if (current.any { it.suspect == s && ClueFamilies.isHardClue(it) }) continue
                val cur = current.first { it.suspect == s }
                val hardIdx = bySuspect[s].orEmpty()
                    .filter { ClueFamilies.isHardClue(it) && swapOk(cur, it, relaxCaps = true) }
                    .sortedByDescending { domainSizeOf(it) }
                    .take(WIDEN_SCAN)
                for (cand in hardIdx) {
                    val curIdx = current.indexOf(cur)
                    current[curIdx] = cand
                    val h = rate()
                    if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                        human = h
                        break
                    }
                    current[curIdx] = cur
                }
            }
        }

        // 4b. LOOSEN Teil 1: überflüssige AND-Teile entfernen (Referenz: 2a) –
        //     minimal Clues = härtester Vorwärtsweg. Ein Teil bleibt nur, solange
        //     das Level lösbar bleibt und die Ziel-Klasse nicht unterschritten
        //     werden MUSS (Unterschreitung ist erlaubt, der Widen-Pass hebt nach).
        for (s in suspects) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val mine = current.withIndex().filter { it.value.suspect == s }.map { it.index }
            for (i in mine.reversed()) {
                if (current.count { it.suspect == s } <= 1) break
                val removed = current.removeAt(i)
                val h = rate()
                if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                    human = h
                } else {
                    current.add(i, removed)
                }
            }
        }

        // 4c. LOOSEN Teil 2: Einzel-Clues verbreitern, bis der Ziel-Rang erreicht ist
        //     (Referenz: 2b) – lockerere Clues ⇒ härteres Level. Früh stoppen, sobald
        //     das Ziel erreicht ist; nie über das Ziel hinausschießen. Probiert werden
        //     die [WIDEN_SCAN] breitesten Kandidaten (Referenz) und zusätzlich moderate
        //     Lockerungen (Domain +1..+8) – die treten am ehesten solvable-bleibend auf.
        if (DifficultyAnalyzer.classify(human.metrics).ordinal < difficulty.ordinal) {
            for (s in rng.shuffled(suspects)) {
                if (DifficultyAnalyzer.classify(human.metrics).ordinal >= difficulty.ordinal) break
                if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
                if (current.count { it.suspect == s } != 1) continue
                val cur = current.first { it.suspect == s }
                val curDomain = domainSizeOf(cur)
                val wider = bySuspect[s].orEmpty()
                    .filter { swapOk(cur, it, relaxCaps = true) && domainSizeOf(it) > curDomain }
                val ordered = wider.sortedByDescending { domainSizeOf(it) }.take(WIDEN_SCAN) +
                    wider.filter { domainSizeOf(it) <= curDomain + 8 }.sortedBy { domainSizeOf(it) }
                // Alle Kandidaten testen und den lösbaren mit dem HÖCHSTEN Rang behalten
                // (schwierigkeits-maximierend, ohne das Ziel zu überschreiten).
                var bestCand: MurdokuClue? = null
                var bestRank = -1
                for (cand in ordered) {
                    val curIdx = current.indexOf(cur)
                    current[curIdx] = cand
                    val h = rate()
                    if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                        val rank = DifficultyAnalyzer.techniqueRank(h.metrics)
                        if (rank > bestRank) {
                            bestRank = rank
                            bestCand = cand
                            human = h
                        }
                    }
                    current[curIdx] = cur
                }
                if (bestCand != null) {
                    current[current.indexOf(cur)] = bestCand
                }
            }
        }

        // 4d. EASY: kurze Eliminationsketten statt Direkt-Pins (Referenz: Easy-
        //     Konstruktion, SHORT_CHAIN_CELLS) – der komplette Clue-Satz eines
        //     Verdächtigen wird durch EINEN Clue ersetzt, der 2–4 Zellen offen
        //     lässt; lösen muss sich per kurzer Kreuz-Referenz. Line-Clues meiden.
        if (difficulty == Difficulty.EASY) {
            for (s in rng.shuffled(suspects)) {
                if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
                val own = current.filter { it.suspect == s }
                if (own.size == 1 && domainSizeOf(own.first()) in 2..SHORT_CHAIN_CELLS) continue
                val opts = bySuspect[s].orEmpty()
                    .filter { cand ->
                        cand.type !in ClueFamilies.LINE_TYPES &&
                            current.none { it.suspect != s && clueSignature(it) == clueSignature(cand) }
                    }
                    .map { it to domainSizeOf(it) }
                    .filter { (_, d) -> d in 2..SHORT_CHAIN_CELLS }
                    .sortedByDescending { (_, d) -> d }
                for ((cand, _) in opts) {
                    val backup = own.toList()
                    current.removeAll { it.suspect == s }
                    current.add(cand)
                    val h = rate()
                    if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                        human = h
                        break
                    }
                    current.remove(cand)
                    current.addAll(backup)
                }
            }
            // Easy-Regel aus dem Referenzprojekt: Das Opfer wird ZULETZT platziert –
            // erst alle Verdächtigen, dann bleibt als letzte freie Zelle das Opfer.
            if (!victimPlacedLast(human)) {
                return ConstructOutcome.Failed(AttemptRejectReason.VICTIM_NOT_LAST, null, human.result)
            }
        }

        // 5. Anker-Regel (Referenz: countAnchors, NUR im Easy-Pfad der freien
        //    Generierung): Bei Easy darf höchstens EIN Verdächtiger direkt aus
        //    seinem eigenen Clue platzierbar sein – der Rest braucht zuerst eine
        //    Kreuz-Referenz (Medium/Hard prüft keine Anker, Pins bestraft der
        //    Score). Anker werden repariert (breiterer Clue mit gleichem
        //    Lösbarkeitsergebnis), sonst wird der Versuch verworfen.
        if (difficulty == Difficulty.EASY) {
            val maxAnchors = 1
            var anchorGuard = 0
            while (anchorGuard++ < MAX_ANCHOR_REPAIRS) {
                if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
                val anchored = suspects.filter { s -> domainOf(s, current.filter { it.suspect == s }).size == 1 }
                val over = anchored.drop(maxAnchors)
                if (over.isEmpty()) break
                var repaired = false
                for (s in rng.shuffled(over)) {
                    val mine = current.withIndex().filter { it.value.suspect == s }
                    // Reparatur 1: EINEN der eigenen Clues breiter tauschen.
                    var fixed = false
                    for ((idx, cur) in rng.shuffled(mine.map { it.index to it.value })) {
                        val wider = bySuspect[s].orEmpty()
                            .filter { swapOk(cur, it, relaxCaps = true) && domainSizeOf(it) > domainSizeOf(cur) }
                            .sortedByDescending { domainSizeOf(it) }
                        for (cand in wider) {
                            current[idx] = cand
                            val h = rate()
                            if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                                human = h
                                fixed = true
                                break
                            }
                            current[idx] = cur
                        }
                        if (fixed) break
                    }
                    // Reparatur 2: kompletten Clue-Satz durch EINEN breiteren Clue ersetzen
                    //     (mächtigster Hebel – wie der Easy-Kurzketten-Tausch).
                    if (!fixed) {
                        val backup = mine.map { it.value }
                        val singles = bySuspect[s].orEmpty()
                            .filter { cand ->
                                current.none { it.suspect != s && clueSignature(it) == clueSignature(cand) } &&
                                    domainSizeOf(cand) > 1
                            }
                            .sortedByDescending { domainSizeOf(it) }
                        for (cand in singles) {
                            current.removeAll { it.suspect == s }
                            current.add(cand)
                            val h = rate()
                            if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                                human = h
                                fixed = true
                                break
                            }
                            current.remove(cand)
                            current.addAll(backup)
                        }
                    }
                    if (fixed) repaired = true
                }
                if (!repaired) return ConstructOutcome.Failed(AttemptRejectReason.TOO_MANY_ANCHORS)
            }
        }

        // 6. Family-Cap-Reparatur (Referenz: variety cap repair): Caps sind HART –
        //    ein Verstoß wird durch Tausch auf eine andere Familie behoben, sonst
        //    wird der Versuch verworfen.
        var capGuard = 0
        while (capGuard++ < MAX_CAP_REPAIRS) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val fineCounts = MurdokuClueGen.fineFamilyCounts(current.filter { !it.isBoardClue })
            val over = fineCounts.entries.firstOrNull { it.value > MurdokuClueGen.familyCapOf(it.key) } ?: break
            var fixed = false
            for (s in rng.shuffled(suspects)) {
                val mine = current.withIndex()
                    .filter { it.value.suspect == s && MurdokuClueGen.leafTypes(it.value).any { t -> MurdokuClueGen.cappedFamilyOf(t) == over.key } }
                    .map { it.index to it.value }
                for ((idx, cur) in rng.shuffled(mine)) {
                    val alt = bySuspect[s].orEmpty().firstOrNull {
                        MurdokuClueGen.leafTypes(it).none { t -> MurdokuClueGen.cappedFamilyOf(t) == over.key } && swapOk(cur, it, relaxCaps = true)
                    } ?: continue
                    current[idx] = alt
                    val h = rate()
                    if (h.result == HumanSolveResult.FULLY_SOLVABLE && withinTarget(h)) {
                        human = h
                        fixed = true
                        break
                    }
                    current[idx] = cur
                }
                if (fixed) break
            }
            if (!fixed) return ConstructOutcome.Failed(AttemptRejectReason.FAMILY_CAP)
        }

        // 7. Brett-Clue-Prune (Referenz: pruneClues Schritt 1): jeder Brett-Clue,
        //    den das Rätsel nicht braucht, fliegt – solange Eindeutigkeit, volle
        //    logische Lösbarkeit und die ehrliche Klasse erhalten bleiben.
        val tierBefore = honestTierOf(difficulty, human.metrics, current.filter { !it.isBoardClue })
        val boardIdx = current.withIndex().filter { it.value.isBoardClue }.map { it.index }
        for (i in boardIdx.reversed()) {
            if (cancelled()) throw CancellationException("Murdoku-Generierung abgebrochen")
            val removed = current.removeAt(i)
            val h = rate()
            val stillUnique =
                LevelValidator.validate(size, regions, victimCell, objects, current, pruneLimit, victimPerson, features = features) == ValidationResult.UNIQUE
            val tierNow = honestTierOf(difficulty, h.metrics, current.filter { !it.isBoardClue })
            if (h.result == HumanSolveResult.FULLY_SOLVABLE && stillUnique && tierNow == tierBefore) {
                human = h
            } else {
                current.add(i, removed)
            }
        }

        return ConstructOutcome.Ok(current.toList(), human)
    }

    /**
     * Alle für die Lösung WAHREN Brett-Clues (Referenz: trueBoardClues):
     * „genau N Personen stehen auf Objekt T“ je begehbarem Objekttyp mit N > 0
     * und „genau N Gebiete sind leer“, falls N > 0.
     */
    private fun trueBoardClues(
        size: Int,
        regions: IntArray,
        objects: IntArray,
        solution: IntArray
    ): List<MurdokuClue> {
        val out = mutableListOf<MurdokuClue>()
        val cellCount = size * size
        if (objects.size != cellCount) return out
        // Nur begehbare Objekttypen (Personen stehen nur auf ihnen, Referenz: OCCUPIABLE)
        val walkableTypes = de.example.sudoku.model.MurdokuObject.entries
            .filter { it.walkable }.map { it.ordinal + 1 }.toSet()
        val types = objects.filter { it != 0 && it in walkableTypes }.distinct()
        for (t in types) {
            var n = 0
            for (p in 1..size) {
                val cell = solution.indexOf(p)
                if (cell >= 0 && objects[cell] == t) n++
            }
            if (n > 0) out.add(MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = t, value = n, value2 = n))
        }
        val occupied = (1..size).mapNotNull { p -> solution.indexOf(p).takeIf { it >= 0 }?.let { regions[it] } }.toSet()
        val empty = regions.distinct().count { it !in occupied }
        if (empty > 0) out.add(MurdokuClue(0, MurdokuClueType.EMPTY_AREAS, value = empty, value2 = empty))
        return out
    }

    /** Angebot-Deckel für Hard (Referenz: 3 + suspects/3, mindestens alles Vorhandene). */
    private fun offerBoardClueCap(available: Int, suspects: Int): Int =
        minOf(available, 3 + suspects / 3)

    /**
     * Ehrliche Schwierigkeits-Klasse (Referenz: tierFor): Ein Hard-Ziel gilt als
     * erfüllt, wenn das Level den Ziel-Rang braucht ODER das Kompositionsziel
     * (Mehrheit harter Clues) trifft; alle anderen Level werden rein rang-basiert
     * klassifiziert ([DifficultyAnalyzer.classify]).
     */
    internal fun honestTierOf(difficulty: Difficulty, metrics: DifficultyMetrics, clues: List<MurdokuClue>): Difficulty {
        if (isHardTarget(difficulty) &&
            (DifficultyAnalyzer.techniqueRank(metrics) >= DifficultyAnalyzer.targetRankOf(difficulty) ||
                ClueFamilies.hardClueSuspects(clues) >= wantHardClues(clues))
        ) return difficulty
        return DifficultyAnalyzer.classify(metrics)
    }

    /**
     * Easy-Regel (Referenz: victimPlacedLast): Das Opfer wird im Lösungsweg erst
     * platziert, nachdem ALLE Verdächtigen stehen – nicht zwischendurch per
     * „diese eine Zelle kann nur das Opfer sein ⇒ alles Weitere folgt daraus“.
     */
    private fun victimPlacedLast(h: HumanSolveOutcome): Boolean {
        val victimPerson = h.finalState.victimPerson
        val places = h.steps.withIndex().filter { it.value.kind == DeductionKind.PLACE }
        val lastSuspectAt = places.lastOrNull { it.value.affectedPerson != victimPerson }?.index ?: -1
        val victimAt = places.lastOrNull { it.value.affectedPerson == victimPerson }?.index ?: Int.MAX_VALUE
        return victimAt > lastSuspectAt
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
     * Reduziertes Node-Limit für Loosen-/Sharpen-Checks (Issue #31): Die Kandidaten
     * sind Teilmengen eines bereits als eindeutig validierten Sets – die Lösungszahl
     * ist klein, das volle Limit (bis 150 Mio. Knoten bei 16x16) braucht es hier nicht.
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
