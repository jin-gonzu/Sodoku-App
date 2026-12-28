package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.difficulty.DifficultyMetrics
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/** Ergebnis des Human Solvers (Konzept §4.2). */
enum class HumanSolveResult {
    /**
     * Vollständig durch Deduction Rules lösbar UND die gefundene Belegung
     * erfüllt alle Clues (finale Verifikation, Issue #47).
     */
    FULLY_SOLVABLE,
    /**
     * Teilweise logisch lösbar (Fortschritt, aber nicht vollständig) – oder die
     * finale Belegung verletzt einen Clue, z. B. durch einen unsounden
     * Deduction-Schritt.
     */
    PARTIALLY_SOLVABLE,
    /** Mit den vorhandenen Regeln nicht lösbar (keine anwendbare Regel). */
    NOT_SOLVABLE,
    /** Widersprüchlicher Zustand. */
    CONTRADICTORY
}

/** Vollständiges Ergebnis eines Human-Solver-Laufs. */
internal data class HumanSolveOutcome(
    val result: HumanSolveResult,
    val steps: List<DeductionStep>,
    val finalState: DeductionState,
    val metrics: DifficultyMetrics
)

/**
 * Human Solver (Konzept §4.2): prüft die tatsächliche logische Lösbarkeit.
 * Verwendet ausschließlich die [DeductionEngine] – kein Backtracking, kein
 * Erraten, keine Information aus der gespeicherten Lösung (Konzept §3.4).
 *
 * Ablauf: Start im Anfangszustand → anwendbare Regel suchen → Schritt ausführen →
 * Kandidatenzustand aktualisieren → wiederholen, bis gelöst oder keine Regel mehr
 * anwendbar. Jeder Schritt wird protokolliert.
 *
 * Determinismus (Issue #27): Der Lauf wird ausschließlich über [stepLimit] begrenzt –
 * keine Wanduhr. Ein Zeitabbruch würde das Ergebnis von der Maschinengeschwindigkeit
 * abhängig machen.
 */
internal object HumanSolver {

    const val DEFAULT_STEP_LIMIT = 5000

    fun solve(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        values: IntArray = IntArray(0),
        marks: List<Int> = emptyList(),
        stepLimit: Int = DEFAULT_STEP_LIMIT,
        engine: DeductionEngine = DeductionEngine(),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
        ground: IntArray = IntArray(0)
    ): HumanSolveOutcome {
        val cells = width * height
        val vals = if (values.size == cells) values else IntArray(cells)
        var state = engine.initialState(size, regions, victimCell, givens, clues, objects, walkable, vals, marks, victimPerson, attributes, features, width, height, ground)
        val steps = mutableListOf<DeductionStep>()
        while (steps.size < stepLimit) {
            val step = engine.nextStep(state, steps.size) ?: break
            steps.add(step)
            state = engine.apply(state, step)
            if (step.kind == DeductionKind.CONTRADICTION) break
        }
        // Bewegliches Opfer (Issue #57): Bei bekannter Opfer-Person liegt die
        // aktuelle Opferzelle in der Belegung selbst (per Elimination platziert).
        val effectiveVictimCell =
            if (state.victimPerson in 1..state.size) state.values.indexOf(state.victimPerson)
            else state.victimCell
        val result = when {
            steps.any { it.kind == DeductionKind.CONTRADICTION } -> HumanSolveResult.CONTRADICTORY
            state.values.count { it != 0 } == size &&
                // Finale Clue-Verifikation (Issue #47): Eine unsounde Regel kann eine
                // vollständige Belegung erzwingen, die die Clues verletzt. Ohne diese
                // Prüfung würde FULLY_SOLVABLE solche Fehler verdecken (genau so
                // blieben #44–#46 unentdeckt). Verletzte Clues ⇒ PARTIALLY_SOLVABLE.
                state.clues.all {
                    MurdokuClueEval.holds(
                        it, state.values, size, state.regions, state.victimCell, state.objects,
                        victimPerson = state.victimPerson, features = state.features,
                        width = state.width, height = state.height, ground = state.ground
                    )
                } &&
                MurdokuRules.culprit(state.values, size, state.regions, effectiveVictimCell, state.victimPerson) >= 0 ->
                HumanSolveResult.FULLY_SOLVABLE
            steps.isEmpty() -> HumanSolveResult.NOT_SOLVABLE
            else -> HumanSolveResult.PARTIALLY_SOLVABLE
        }
        return HumanSolveOutcome(
            result = result,
            steps = steps,
            finalState = state,
            metrics = DifficultyMetrics.from(steps, state)
        )
    }
}
