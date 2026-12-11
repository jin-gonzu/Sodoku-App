package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.solver.DeductionEngine
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Eine SPIELER-AKTION des Hinweises (Referenz HintResult/HintAction,
 * DeductionEngine.ts): "kreuze diese Felder aus" oder "setze diese Person" –
 * plus die Korrektur-Arten für Spieler-Eingaben. [step] trägt die lesbare
 * Begründung, [seq] die Position im Ableitungslauf (strenge Reihenfolge).
 */
/** Referenz HintResult.kind: cross/place/unplace/uncross/unmark. */
enum class MurdokuHintActionKind {
    /** Felder endgültig ausschließen (Referenz cross). */
    CROSS,
    /** Person auf ihrer Zelle setzen (Referenz place). */
    PLACE,
    /** Falsch platzierte Figur entfernen (Referenz unplace). */
    UNPLACE,
    /** Falsches ✕ entfernen (Referenz uncross). */
    UNCROSS,
    /** Falsche Notiz entfernen (Referenz unmark). */
    UNMARK
}

data class MurdokuHintAction(
    val kind: MurdokuHintActionKind,
    /** Betroffene Person (PLACE/UNPLACE/UNMARK); 0 bei CROSS/UNCROSS. */
    val person: Int,
    /** Zielzellen (PLACE/UNPLACE: die eine Zelle; CROSS/UNCROSS: alle Felder). */
    val cells: List<Int>,
    /** Lesbare Begründung (Referenz step) – nie aus der gespeicherten Lösung. */
    val step: DeductionStep,
    /** Position der Aktion im Ableitungslauf. */
    val seq: Int,
    /**
     * Referenz lastBy: für jedes zu kreuzende Feld die letzte Person, für die
     * dieser Schritt das Feld entfernt hat („nur X könnte noch hier stehen").
     */
    val lastBy: Map<Int, List<Int>> = emptyMap()
)

/**
 * Referenz-Parität des Hint-Aktions-Modells (WP22): Der Hinweis wird AUS DEM
 * SPIELER-BRETT berechnet – Korrekturen zuerst (Referenz: "first straighten the
 * player's own input, then build on it"), danach die erste noch nicht
 * ausgeführte Aktion des Ableitungslaufs.
 *
 * Reihenfolge wie Referenz nextHint (Auszug):
 *  (0)  falsch platzierte Figur → UNPLACE
 *  (0b) falsches ✕ (die Engine-Lösung steht dort) → UNCROSS
 *  (A)  die eigene einzelne Notiz einer Person → PLACE (aus den Notizen);
 *       eine falsche einzelne Notiz → UNMARK
 *  (4/5) Kreuzen und Setzen entlang des Ableitungslaufs vom Spieler-Brett aus;
 *        bereits erledigtes (gekreuzt/platziert) wird übersprungen.
 *
 * Die Engine-Lösung für die Validierung stammt ausschließlich aus dem
 * Human Solver (Konzept §8.2 – nie die gespeicherte Lösung). Ohne eindeutige
 * Engine-Lösung entfallen die Korrekturen (Referenz: "editor test play").
 */
object MurdokuHintActions {

    /**
     * Referenz GameScreen hintHL: die aktuell vom Hinweis betroffenen Zellen.
     * Ein CROSS-Hinweis hebt nur die noch NICHT gekreuzten Zellen hervor (schrumpft
     * beim Durcharbeiten), UNMARK nur die Zellen, wo die Notiz noch steht, UNCROSS
     * nur die noch gesetzten Kreuze; PLACE/UNPLACE nur, solange die Figur (nicht)
     * dort steht.
     */
    fun focusCells(
        action: MurdokuHintAction,
        values: IntArray,
        marks: List<Int>,
        notes: List<Int>,
        size: Int
    ): Set<Int> = when (action.kind) {
        MurdokuHintActionKind.CROSS ->
            action.cells.filter { !MurdokuRules.isCrossedCell(marks, it, size) }.toSet()
        MurdokuHintActionKind.UNCROSS ->
            action.cells.filter { MurdokuRules.isCrossedCell(marks, it, size) }.toSet()
        MurdokuHintActionKind.UNMARK ->
            action.cells.filter { MurdokuRules.isMarked(notes, it, action.person) }.toSet()
        MurdokuHintActionKind.PLACE ->
            action.cells.filter { values.getOrElse(it) { 0 } != action.person }.toSet()
        MurdokuHintActionKind.UNPLACE ->
            action.cells.filter { values.getOrElse(it) { 0 } == action.person }.toSet()
    }

    /**
     * Referenz GameScreen hintDone: der Hinweis ist erledigt, sobald keine
     * Fokus-Zelle mehr offen ist (alle Kreuze gesetzt / Notizen entfernt /
     * Kreuze aufgehoben; PLACE/UNPLACE wird zusätzlich durch jede
     * Platzierungs-Änderung invalidiert).
     */
    fun isDone(
        action: MurdokuHintAction,
        values: IntArray,
        marks: List<Int>,
        notes: List<Int>,
        size: Int
    ): Boolean = focusCells(action, values, marks, notes, size).isEmpty()

    private val engine = DeductionEngine()

    fun nextAction(
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        notes: List<Int> = emptyList(),
        marks: List<Int> = emptyList(),
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ): MurdokuHintAction? {
        if (values.size != size * size) return null
        val sol = engineSolution(size, regions, victimCell, givens, clues, objects, walkable, victimPerson, attributes, features)

        // (0) falsch platzierte Figur -> entfernen (Referenz removableReason-Vorstufe)
        if (sol != null) {
            for (cell in values.indices) {
                val p = values[cell]
                if (p == 0) continue
                if (sol[p] != null && sol[p] != cell) {
                    return MurdokuHintAction(
                        kind = MurdokuHintActionKind.UNPLACE,
                        person = p, cells = listOf(cell),
                        step = correctionStep(p, "Figur ${p} steht falsch – entferne sie zuerst."),
                        seq = 0
                    )
                }
            }
            // (0b) falsches manuelles ✕: die Engine-Lösung steht genau dort
            val wrongCrosses = (0 until size * size).filter {
                MurdokuRules.isCrossedCell(marks, it, size) && sol.values.contains(it)
            }
            if (wrongCrosses.isNotEmpty()) {
                return MurdokuHintAction(
                    kind = MurdokuHintActionKind.UNCROSS,
                    person = 0, cells = wrongCrosses.sorted(),
                    step = correctionStep(0, "Ein ✕ ist falsch – dort kann durchaus jemand stehen."),
                    seq = 0
                )
            }
            // (A) die eigene einzelne Notiz einer Person: setzen (oder korrigieren)
            for (p in 1..size) {
                if (p == victimPerson && victimPerson in 1..size) continue
                if (values.indexOf(p) >= 0) continue
                val noted = (0 until size * size).filter { MurdokuRules.isMarked(notes, it, p) }
                if (noted.size != 1) continue
                val cell = noted.first()
                if (sol[p] == cell) {
                    return MurdokuHintAction(
                        kind = MurdokuHintActionKind.PLACE,
                        person = p, cells = listOf(cell),
                        step = correctionStep(p, "Deine Notizen setzen Person $p bereits fest."),
                        seq = 0
                    )
                }
                if (sol[p] != null) {
                    return MurdokuHintAction(
                        kind = MurdokuHintActionKind.UNMARK,
                        person = p, cells = listOf(cell),
                        step = correctionStep(p, "Die Notiz von Person $p auf diesem Feld ist falsch."),
                        seq = 0
                    )
                }
            }
        }

        // (4/5) Kreuzen und Setzen entlang des Ableitungslaufs vom Spieler-Brett aus
        // (Referenz buildActions/walkActions): Eine Kreuz-Aktion umfasst NUR die
        // Zellen, die der Schritt leer laufen laesst (niemand kann mehr dort stehen) –
        // nicht jede blosse Kandidaten-Entfernung einer einzelnen Person.
        var state = engine.initialState(
            size, regions, victimCell, givens, clues, objects, walkable,
            values.copyOf(), marks, victimPerson, attributes, features
        )
        var live = liveCells(state)
        var seq = 0
        while (seq < HumanSolver.DEFAULT_STEP_LIMIT) {
            val step = engine.nextStep(state, seq) ?: return null
            when (step.kind) {
                DeductionKind.CULPRIT_IDENTIFIED -> {
                    state = engine.apply(state, step)
                    continue
                }
                DeductionKind.CONTRADICTION -> return null
                DeductionKind.PLACE -> {
                    val cell = step.remainingCells.first()
                    if (values[cell] != step.affectedPerson) {
                        return MurdokuHintAction(
                            kind = MurdokuHintActionKind.PLACE,
                            person = step.affectedPerson, cells = listOf(cell),
                            step = step, seq = seq
                        )
                    }
                    state = engine.apply(state, step)
                    live = liveCells(state)
                }
                DeductionKind.ELIMINATE -> {
                    state = engine.apply(state, step)
                    val nowLive = liveCells(state)
                    val dead = (live - nowLive).filter { !MurdokuRules.isCrossedCell(marks, it, size) }.sorted()
                    live = nowLive
                    if (dead.isNotEmpty()) {
                        // Referenz lastBy: wer war der letzte moegliche Beleger der
                        // toten Zelle (der von DIESEM Schritt Entfernte)?
                        val lastBy = dead
                            .filter { it in step.eliminatedCells }
                            .associateWith { listOf(step.affectedPerson) }
                        // Referenz ready-Filter: eine Zelle, deren letzter Beleger das
                        // SUBJEKT des Schritts ist, ist ein non sequitur, bevor die
                        // Person steht ("nur X koennte hier stehen – aber X muss woanders
                        // hin"). Ausnahme: das Opfer (steht implizit fest).
                        val subjectPlaced = values.indexOf(step.affectedPerson) >= 0
                        val ready = dead.filter { c ->
                            val who = lastBy[c] ?: return@filter true
                            who.size != 1 || who[0] != step.affectedPerson ||
                                who[0] == victimPerson || subjectPlaced
                        }
                        if (ready.isNotEmpty()) {
                            return MurdokuHintAction(
                                kind = MurdokuHintActionKind.CROSS,
                                person = step.affectedPerson, cells = ready,
                                step = step, seq = seq,
                                lastBy = lastBy.filterKeys { it in ready }
                            )
                        }
                    }
                }
            }
            seq++
        }
        return null
    }

    /**
     * Referenz liveCells: alle Zellen, die noch jemand erreichen kann, plus die
     * bereits besetzten. Basis sind die GEPFLEGTEN Kandidatenmengen (Referenz
     * domain – sie schrumpfen mit jedem Schritt); eine Zelle faellt aus live,
     * wenn sie der Schritt fuer JEDE Person unmoeglich gemacht hat – genau dann
     * ist sie kreuzbar.
     */
    private fun liveCells(state: DeductionState): Set<Int> {
        val out = HashSet<Int>()
        for (p in 1..state.size) {
            if (state.isPlaced(p)) out.add(state.values.indexOf(p))
            else out.addAll(state.candidates[p])
        }
        return out
    }

    /**
     * Eindeutige Engine-Lösung (Referenz solvedCells): vollständiger
     * Human-Solver-Lauf vom leeren Brett – NIE die gespeicherte Lösung.
     */
    private fun engineSolution(
        size: Int, regions: IntArray, victimCell: Int, givens: IntArray,
        clues: List<MurdokuClue>, objects: IntArray, walkable: Set<Int>,
        victimPerson: Int, attributes: IntArray, features: MurdokuBoardFeatures
    ): Map<Int, Int>? {
        val outcome = HumanSolver.solve(
            size = size, regions = regions, victimCell = victimCell, givens = givens,
            clues = clues, objects = objects, walkable = walkable,
            values = IntArray(size * size), marks = emptyList(),
            victimPerson = victimPerson, attributes = attributes, features = features
        )
        if (outcome.result != HumanSolveResult.FULLY_SOLVABLE) return null
        val sol = HashMap<Int, Int>()
        for (cell in outcome.finalState.values.indices) {
            val p = outcome.finalState.values[cell]
            if (p != 0) sol[p] = cell
        }
        return sol
    }

    /** Korrektur-Schritt (Referenz technique 'playerError'). */
    private fun correctionStep(person: Int, explanation: String): DeductionStep = DeductionStep(
        ruleId = "player_error",
        kind = DeductionKind.ELIMINATE,
        affectedPerson = person,
        eliminatedCells = emptySet(),
        remainingCells = emptySet(),
        referencedClues = emptyList(),
        explanation = explanation,
        difficultyWeight = 0,
        stepIndex = 0
    )
}
