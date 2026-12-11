package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.clues.CluePredicates
import de.example.sudoku.logic.murdoku.clues.EvalContext
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import kotlinx.serialization.Serializable

/** Schrittarten des Tutorials (Referenz useTutorialFlow.ts: Kind). */
enum class TutorialStepKind { INFO, SELECT, NOTE, PLACE, TOOL, CROSS, DIALOG }

/**
 * Ein Tutorial-Schritt (Referenz useTutorialFlow.ts: Step).
 * [cells] sind Zellindizes (zeilen-major) – Zielzellen eines CROSS- bzw. INFO-Schritts.
 * [target] ist die Spotlight-Marke für die Coach-Karte („board“, „clues", „tools“, …).
 */
data class TutorialStep(
    val kind: TutorialStepKind,
    val id: String,
    /** Fokus-Person (1..size), 0 = keine. */
    val who: Int = 0,
    val cells: List<Int> = emptyList(),
    val target: String = "none"
) {
    companion object {
        /** Ziel-Marke der Coach-Karte. */
        const val T_NONE = "none"
        const val T_BOARD = "board"
        const val T_CLUES = "clues"
        const val T_TOOLS = "tools"
        const val T_X_TOOL = "xTool"
        const val T_HINT_BTN = "hintBtn"
        const val T_HINT_BAR = "hintBar"
        const val T_SETTINGS_BTN = "settingsBtn"
        const val T_SETTINGS = "settings"
        const val T_DIALOG = "dialog"

        /** Spotlight-Marke der Karte des Verdächtigen [person]. */
        fun suspectTarget(person: Int) = "suspect:$person"
    }
}

/** Gezielte Fehlermeldungen der Coach-Karte (Referenz tutorial.err.*; UI löst Texte auf). */
enum class TutorialError {
    WRONG_SELECT, SELECT_FIRST, STAY_WITH, NOT_CANDIDATE,
    HOLD_TO_PLACE, TAP_FOR_NOTE, WRONG_CELL, ARM_CROSS, CROSS_WRONG, MARK_ONLY
}

/** Persistierter Tutorial-Fortschritt (eigener Save-Slot, siehe GameRepository). */
@Serializable
data class SavedTutorialProgress(
    val phase: Int,
    val step: Int,
    val active: Boolean
)

/**
 * Reine Tutorial-Flow-Logik (Referenz: useTutorialFlow.ts). Der [Env] liefert den
 * aktuellen Brettzustand; die Aktions-Callbacks (onSelectPerson/onPlaceMark/…) werden
 * vom Host (ViewModel) verdrahtet und ändern das Spiel.
 *
 * Zweiphasig: Phase 1 = Demo 4×4, Phase 2 = „Tutorial Wohnung“ 6×6. Nach dem Sieg in
 * Phase 1 (Schritt „solve“) wechselt der Flow auf den Verdict-Schritt („verdict“);
 * dessen „Weiter“ ruft [onAdvancePhase] (lädt Phase 2).
 */
class TutorialFlow(
    val phase: Int,
    private val steps: List<TutorialStep>,
    startIndex: Int = 0,
    startActive: Boolean = true,
    private val env: Env
) {
    /** Vom Host bereitgestellter Brettzustand (Snapshot pro Aufruf). */
    interface Env {
        val size: Int
        val clues: List<MurdokuClue>
        val values: List<Int>
        val marks: List<Int>
        val notes: List<Int>
        val walkable: Set<Int>
        val victimPerson: Int
        val regions: List<Int>
        val objects: List<Int>
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
        val ground: List<Int>
        val features: MurdokuBoardFeatures
        /** true, sobald das Level gelöst ist (Referenz: won). */
        val finished: Boolean
        /** Lösungszelle der Person laut vorab berechnetem Lösungsschlüssel, -1 = unbekannt. */
        fun solutionCellOf(person: Int): Int
        /** Anzeigename der Person (für Fehlermeldungen). */
        fun nameOf(person: Int): String
    }

    // --- Aktions-Callbacks ins Spiel (vom Host gesetzt) ---
    var onSelectPerson: (Int) -> Unit = { _ -> }
    var doPlaceMark: (cell: Int, person: Int) -> Unit = { _, _ -> }
    var doCommit: (cell: Int, person: Int) -> Unit = { _, _ -> }
    var doSetCross: (cell: Int, value: Boolean) -> Unit = { _, _ -> }
    var doSetMark: (cell: Int, person: Int, on: Boolean) -> Unit = { _, _, _ -> }
    /** „Weiter“ auf dem Verdict-Schritt der Phase 1: lädt Phase 2. */
    var onAdvancePhase: () -> Unit = {}

    var index: Int = startIndex.coerceIn(0, steps.size - 1)
        private set
    var active: Boolean = startActive
        private set
    var error: TutorialError? = null
        private set

    val step: TutorialStep get() = steps[index]
    val stepCount: Int get() = steps.size
    /** Schritt-Zähler „n/total“ (1-basiert). */
    val stepLabel: String get() = "${index + 1}/$stepCount"

    // ---------------------------------------------------------------- Kandidaten

    /** Begehbare Zellen (leerer Boden oder begehbares Objekt, Referenz occupiableCells). */
    private fun occupiableCells(): Set<Int> {
        val n = env.size
        val out = HashSet<Int>()
        for (c in 0 until n * n) {
            val o = env.objects.getOrElse(c) { 0 }
            if (o == 0 || c in env.walkable || MurdokuObject.entries[o - 1].walkable) out.add(c)
        }
        return out
    }

    private fun evalCtx(values: IntArray): EvalContext =
        EvalContext(
            values = values, size = env.size, regions = env.regions.toIntArray(),
            victimCell = -1, objects = env.objects.toIntArray(), attributes = IntArray(0),
            ground = env.ground.toIntArray(),
            personCell = null, victimPerson = env.victimPerson, features = env.features
        )

    /**
     * Strukturelle Kandidatenmenge eines Clues ohne Belegung (Referenz
     * Clue.candidateCells(board)): rekursiv über UND/ODER/NICHT, Blätter über die
     * Trial-Implementierung (bei leerem Brett = statische Menge).
     */
    private fun structuralCandidates(clue: MurdokuClue, ctx: EvalContext): Set<Int>? {
        fun bound(c: MurdokuClue) = if (c.suspect == clue.suspect) c else c.copy(suspect = clue.suspect)
        return when (clue.type) {
            MurdokuClueType.AND_OF -> {
                val sets = clue.alternatives.mapNotNull { structuralCandidates(bound(it), ctx) }
                if (sets.isEmpty()) null else sets.reduce { a, b -> a intersect b }
            }
            MurdokuClueType.ANY_OF -> {
                val sets = clue.alternatives.mapNotNull { structuralCandidates(bound(it), ctx) }
                if (sets.isEmpty()) null else sets.reduce { a, b -> a union b }
            }
            MurdokuClueType.NOT_OF -> {
                val inner = clue.alternatives.firstOrNull()
                    ?.let { structuralCandidates(bound(it), ctx) } ?: return null
                (0 until ctx.cellCount).filterTo(HashSet()) { it !in inner }
            }
            else -> CluePredicates.of(clue.type).candidateCells(clue, ctx)
        }
    }

    /**
     * Zellen, auf denen [who] angesichts des aktuellen Bretts noch stehen kann
     * (Referenz liveCandidates): Schnittmenge der strukturellen Kandidatenmengen
     * aller Clues von [who] (brettweit, ohne Belegung), gefiltert um besetzte,
     * gekreuzte und Zeilen/Spalten anderer platzierter Personen.
     */
    fun liveCandidates(who: Int): Set<Int> {
        val n = env.size
        if (n <= 0) return emptySet()
        val empty = IntArray(n * n)
        val ctx = evalCtx(empty)
        var cand: Set<Int>? = null
        if (who != env.victimPerson) {
            for (clue in env.clues) {
                if (clue.suspect != who) continue
                val set = structuralCandidates(clue, ctx) ?: continue
                cand = if (cand == null) HashSet(set) else cand!! intersect set
            }
        }
        if (cand == null) cand = occupiableCells()
        val rows = HashSet<Int>()
        val cols = HashSet<Int>()
        val occupied = HashSet<Int>()
        for (i in env.values.indices) {
            val p = env.values[i]
            if (p == 0 || p == who) continue
            occupied.add(i)
            rows.add(i / n)
            cols.add(i % n)
        }
        val occ = occupiableCells()
        return cand.filterTo(HashSet()) { c ->
            c in occ && c !in occupied &&
                !MurdokuRules.isCrossedCell(env.marks, c, n) &&
                c / n !in rows && c % n !in cols
        }
    }

    // ---------------------------------------------------------------- Anzeige (Coach)

    private val crossCells: Set<Int> get() = step.cells.toSet()
    private val candidates: Set<Int> get() = if (step.who != 0) liveCandidates(step.who) else emptySet()

    /** Primär-Highlight: Zellen zum Ausxen (schwarz) bzw. Kandidaten bei note/place (blau). */
    val highlight: Set<Int>
        get() = if (!active) emptySet()
        else crossCells.ifEmpty { if (step.kind == TutorialStepKind.NOTE || step.kind == TutorialStepKind.PLACE) candidates else emptySet() }
    /** Sekundär-Highlight: Kandidaten (blau) UNTER den schwarzen Ausx-Zellen. */
    val highlight2: Set<Int>
        get() = if (!active || crossCells.isEmpty()) emptySet() else candidates
    /** true, wenn das Primär-Highlight schwarz (zum Ausxen) statt blau gezeichnet wird. */
    val highlightIsCross: Boolean get() = crossCells.isNotEmpty()

    /** X-Werkzeug ist während CROSS-Schritten fest aktiv (Referenz xTool). */
    val xToolArmed: Boolean get() = active && step.kind == TutorialStepKind.CROSS
    /** true während des „Tipp drücken“-Schritts (der Hinweis feuert tatsächlich). */
    val hintPhase: Boolean get() = active && step.id == "w_hintBtn"
    /** „button“ = wartet auf den Zahnrad-Tap, „open“ = Panel offen halten, sonst null. */
    val settingsPhase: String?
        get() = when {
            !active -> null
            step.id == "w_settingsBtn" -> "button"
            step.id == "w_settingsOpen" -> "open"
            else -> null
        }

    /** true, wenn die Coach-Karte „Weiter“ zeigt (INFO außer solve + DIALOG). */
    val showNext: Boolean
        get() = (step.kind == TutorialStepKind.INFO && step.id != "solve" && step.id != "w_solve") ||
            step.kind == TutorialStepKind.DIALOG

    /** Dimmt den Screen + Spotlight (Referenz coach.dim). */
    val dim: Boolean
        get() = (step.kind == TutorialStepKind.INFO && step.cells.isEmpty()) ||
            step.kind == TutorialStepKind.SELECT ||
            step.kind == TutorialStepKind.TOOL ||
            step.kind == TutorialStepKind.DIALOG

    /** Coach-Karte über dem Ergebnis-Dialog (Phase-1-Urteil). */
    val overDialog: Boolean get() = step.kind == TutorialStepKind.DIALOG
    /** Dialog-Schritte (Urteil/Einstellungen) bekommen eine breite, oben gepinnte Karte. */
    val dialogStep: Boolean get() = step.kind == TutorialStepKind.DIALOG || step.id == "w_settingsOpen"

    /** Seite der Karte bei hellen Schritten: weg von den hervorgehobenen Zellen. */
    val cardSide: String
        get() {
            val ref = highlight.ifEmpty { highlight2 }
            if (ref.isEmpty()) return "bottom"
            val n = env.size
            val avgRow = ref.sumOf { it / n }.toFloat() / ref.size
            return if (avgRow >= n / 2f) "top" else "bottom"
        }

    /** Spotlight-Ziel dieses Schritts. */
    val target: String
        get() = if (step.kind == TutorialStepKind.SELECT && step.who != 0) TutorialStep.suspectTarget(step.who)
        else step.target

    // ---------------------------------------------------------------- Aktionen

    fun next() {
        error = null
        index = (index + 1).coerceIn(0, steps.size - 1)
    }

    /** Stellt einen persistierten Fortschritt wieder her (eigener Tutorial-Save-Slot). */
    fun restore(stepIndex: Int, isActive: Boolean) {
        index = stepIndex.coerceIn(0, steps.size - 1)
        active = isActive
        error = null
    }

    /** Skip: Tutorial aus, das Level bleibt frei spielbar (Referenz onSkip). */
    fun skip() {
        error = null
        active = false
    }

    /** Tutorial beenden (z. B. Neustart am finalen Urteil – Referenz restart: tut.end()). */
    fun end() {
        active = false
    }

    /** Nächster Schritt nach externem Ereignis (Notiz-Schritt vollendet / Sieg). */
    private fun advance() {
        error = null
        index = (index + 1).coerceIn(0, steps.size - 1)
    }

    fun onSelect(id: Int) {
        if (!active) return
        when (step.kind) {
            TutorialStepKind.SELECT -> {
                if (id == step.who) {
                    onSelectPerson(id)
                    next()
                } else {
                    error = TutorialError.WRONG_SELECT
                }
            }
            TutorialStepKind.NOTE, TutorialStepKind.PLACE -> {
                if (id == step.who) onSelectPerson(id)
                else error = TutorialError.STAY_WITH
            }
            else -> Unit // info/tool/cross/dialog: Selektion ignorieren
        }
    }

    /** Kurzer Tap auf ein Feld (Referenz onPlaceMark): Notiz toggeln. */
    fun onPlaceMark(cell: Int, id: Int) {
        if (!active) return
        when {
            step.kind == TutorialStepKind.INFO && step.who != 0 -> {
                if (cell in liveCandidates(step.who)) {
                    error = null
                    doPlaceMark(cell, step.who)
                }
            }
            step.kind == TutorialStepKind.NOTE && step.who != 0 -> {
                if (cell !in liveCandidates(step.who)) {
                    error = TutorialError.NOT_CANDIDATE
                    return
                }
                error = null
                doPlaceMark(cell, step.who) // Vollendung advances über onStateChanged
            }
            step.kind == TutorialStepKind.PLACE -> error = TutorialError.HOLD_TO_PLACE
            step.kind == TutorialStepKind.CROSS -> error = TutorialError.ARM_CROSS
            step.kind == TutorialStepKind.SELECT -> error = TutorialError.SELECT_FIRST
            else -> Unit
        }
    }

    /** Long-Press auf ein Feld (Referenz onCommit): Figur setzen. */
    fun onCommit(cell: Int, id: Int) {
        if (!active) return
        when {
            step.kind == TutorialStepKind.PLACE && step.who != 0 -> {
                val correct = env.solutionCellOf(step.who)
                if (cell == correct) {
                    error = null
                    doCommit(cell, step.who)
                    next()
                } else {
                    error = TutorialError.WRONG_CELL
                }
            }
            step.kind == TutorialStepKind.NOTE -> error = TutorialError.TAP_FOR_NOTE
            step.kind == TutorialStepKind.INFO && step.who != 0 -> error = TutorialError.MARK_ONLY
            step.kind == TutorialStepKind.SELECT -> error = TutorialError.SELECT_FIRST
            else -> Unit
        }
    }

    /** X-Werkzeug-Tap/Drag (Referenz onSetCross): nur die vorgesehenen Zellen sind erlaubt. */
    fun onSetCross(cell: Int, value: Boolean) {
        if (!active || step.kind != TutorialStepKind.CROSS) return
        val want = crossCells
        if (value && cell !in want) {
            error = TutorialError.CROSS_WRONG
            return
        }
        error = null
        doSetCross(cell, value)
        // Referenz crosses = manuelle + automatische (Zeile/Spalte einer Platzierung).
        val n = env.size
        val crossed = HashSet<Int>()
        for (c in env.marks.indices) if (MurdokuRules.isCrossedCell(env.marks, c, n)) crossed.add(c)
        for (i in env.values.indices) {
            val p = env.values[i]
            if (p == 0) continue
            for (c in 0 until n * n) if (c / n == i / n || c % n == i % n) crossed.add(c)
        }
        val now = if (value) crossed + cell else crossed - cell
        if (want.all { it in now }) next()
    }

    /** Drag-Paint Notiz (Referenz onSetMark): nur Kandidaten der Fokus-Person. */
    fun onSetMark(cell: Int, id: Int, on: Boolean) {
        if (!active || step.who == 0 || id != step.who) return
        if (cell !in liveCandidates(step.who)) return
        error = null
        doSetMark(cell, id, on)
    }

    /** Tap auf das X-Werkzeug (Referenz onToggleX): ARM-Schritt weiter. */
    fun onToggleX() {
        if (active && step.id == "w_armX") {
            error = null
            next()
        }
    }

    /** Tap auf den Tipp-Knopf (Referenz onHint): feuert nur im hintPhase wirklich. */
    fun onHint() {
        if (active && step.id == "w_hintBtn") {
            error = null
            next()
        }
    }

    /** Tap auf das Zahnrad (Referenz onSettingsOpen). */
    fun onSettingsOpen() {
        if (active && step.id == "w_settingsBtn") {
            error = null
            next()
        }
    }

    /**
     * Wird vom Host nach jeder Zustandsänderung gerufen: Notiz-Schritt ist fertig,
     * sobald ALLE Kandidaten der Fokus-Person die Notiz tragen; Sieg in Phase 1
     * („solve“) schaltet auf den Verdict-Schritt.
     */
    fun onStateChanged() {
        if (!active) return
        if (step.kind == TutorialStepKind.NOTE && step.who != 0) {
            val cands = liveCandidates(step.who)
            if (cands.isNotEmpty() && cands.all { c -> MurdokuRules.isMarked(env.notes, c, step.who) }) {
                advance()
            }
        }
        if (env.finished && phase == PHASE_DEMO && step.id == "solve") {
            advance() // → verdict
        }
    }

    companion object {
        const val PHASE_DEMO = 1
        const val PHASE_WOHNUNG = 2

        /** Zellindex aus (zeile, spalte), 0-basiert. */
        private fun cell(size: Int, row: Int, col: Int) = row * size + col

        /** Schritte der Phase 1 – Demo 4×4 (Referenz DEMO_STEPS). */
        fun demoSteps(): List<TutorialStep> {
            val n = 4
            return listOf(
                TutorialStep(TutorialStepKind.INFO, "welcome"),
                TutorialStep(TutorialStepKind.INFO, "goal"),
                TutorialStep(TutorialStepKind.INFO, "rules"),
                TutorialStep(TutorialStepKind.INFO, "board", target = TutorialStep.T_BOARD),
                TutorialStep(TutorialStepKind.INFO, "suspects", target = TutorialStep.T_CLUES),
                TutorialStep(TutorialStepKind.INFO, "terms", target = TutorialStep.T_CLUES),
                TutorialStep(TutorialStepKind.SELECT, "selectA", who = 1),
                TutorialStep(TutorialStepKind.NOTE, "noteA", who = 1),
                TutorialStep(TutorialStepKind.SELECT, "selectB", who = 2),
                TutorialStep(TutorialStepKind.NOTE, "noteB", who = 2),
                TutorialStep(TutorialStepKind.SELECT, "selectC", who = 3),
                TutorialStep(TutorialStepKind.PLACE, "placeC", who = 3),
                TutorialStep(TutorialStepKind.INFO, "locked", target = TutorialStep.T_BOARD),
                TutorialStep(TutorialStepKind.SELECT, "selectB2", who = 2),
                TutorialStep(TutorialStepKind.PLACE, "placeB", who = 2),
                TutorialStep(TutorialStepKind.SELECT, "selectA2", who = 1),
                TutorialStep(TutorialStepKind.PLACE, "placeA", who = 1),
                TutorialStep(TutorialStepKind.INFO, "tools", target = TutorialStep.T_TOOLS),
                TutorialStep(TutorialStepKind.SELECT, "selectV", who = 4),
                TutorialStep(TutorialStepKind.PLACE, "placeV", who = 4),
                TutorialStep(TutorialStepKind.INFO, "solve", target = TutorialStep.T_TOOLS),
                TutorialStep(TutorialStepKind.DIALOG, "verdict", target = TutorialStep.T_DIALOG)
            ).also { require(it.size == 22) }
        }

        /** Schritte der Phase 2 – „Tutorial Wohnung“ 6×6 (Referenz WOHNUNG_STEPS). */
        fun wohnungSteps(): List<TutorialStep> {
            val n = 6
            fun c(row: Int, col: Int) = cell(n, row, col)
            return listOf(
                TutorialStep(TutorialStepKind.INFO, "w_intro", target = TutorialStep.T_BOARD),
                TutorialStep(TutorialStepKind.SELECT, "w_selectE", who = 5),
                TutorialStep(TutorialStepKind.INFO, "w_rowE", who = 5, cells = listOf(c(5, 4), c(5, 5)), target = TutorialStep.T_BOARD),
                TutorialStep(TutorialStepKind.TOOL, "w_armX", target = TutorialStep.T_X_TOOL),
                TutorialStep(TutorialStepKind.CROSS, "w_crossE", who = 5, cells = listOf(c(5, 4), c(5, 5))),
                TutorialStep(TutorialStepKind.SELECT, "w_selectA", who = 1),
                TutorialStep(TutorialStepKind.NOTE, "w_noteA", who = 1),
                TutorialStep(TutorialStepKind.SELECT, "w_selectB", who = 2),
                TutorialStep(TutorialStepKind.NOTE, "w_noteB", who = 2),
                TutorialStep(TutorialStepKind.INFO, "w_rowsAB", cells = listOf(c(0, 1), c(0, 2), c(1, 0), c(1, 1), c(1, 2)), target = TutorialStep.T_BOARD),
                TutorialStep(TutorialStepKind.CROSS, "w_crossAB", cells = listOf(c(0, 1), c(0, 2), c(1, 0), c(1, 1), c(1, 2))),
                TutorialStep(TutorialStepKind.SELECT, "w_selectC", who = 3),
                TutorialStep(TutorialStepKind.PLACE, "w_placeC", who = 3),
                TutorialStep(TutorialStepKind.TOOL, "w_hintBtn", target = TutorialStep.T_HINT_BTN),
                TutorialStep(TutorialStepKind.INFO, "w_hintShown", target = TutorialStep.T_HINT_BAR),
                TutorialStep(TutorialStepKind.TOOL, "w_settingsBtn", target = TutorialStep.T_SETTINGS_BTN),
                TutorialStep(TutorialStepKind.INFO, "w_settingsOpen", target = TutorialStep.T_SETTINGS),
                TutorialStep(TutorialStepKind.SELECT, "w_selectD", who = 4),
                TutorialStep(TutorialStepKind.PLACE, "w_placeD", who = 4),
                TutorialStep(TutorialStepKind.SELECT, "w_selectE2", who = 5),
                TutorialStep(TutorialStepKind.PLACE, "w_placeE", who = 5),
                TutorialStep(TutorialStepKind.SELECT, "w_selectB2", who = 2),
                TutorialStep(TutorialStepKind.PLACE, "w_placeB", who = 2),
                TutorialStep(TutorialStepKind.SELECT, "w_selectA2", who = 1),
                TutorialStep(TutorialStepKind.PLACE, "w_placeA", who = 1),
                TutorialStep(TutorialStepKind.SELECT, "w_selectV", who = 6),
                TutorialStep(TutorialStepKind.PLACE, "w_placeV", who = 6),
                TutorialStep(TutorialStepKind.INFO, "w_solve", target = TutorialStep.T_TOOLS)
            ).also { require(it.size == 28) }
        }

        /** Schritte zur Phase. */
        fun steps(phase: Int): List<TutorialStep> =
            if (phase == PHASE_WOHNUNG) wohnungSteps() else demoSteps()
    }
}
