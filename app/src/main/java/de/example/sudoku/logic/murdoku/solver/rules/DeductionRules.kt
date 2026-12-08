package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Deduction Rules der Stufe 1–2 (Konzept §3.2): direkte und kombinierte Regeln.
 * Alle Regeln lesen den Zustand nur über [DeductionState] und begründen jeden
 * Schritt über [DeductionStep.referencedClues] bzw. [DeductionStep.explanation].
 */

/** Widerspruch: eine unplatzierte Person hat keinen clue-feasible Kandidaten mehr. */
internal object ContradictionRule : DeductionRule {
    override val id = "contradiction"
    override val description = "Eine Person hat keine mögliche Position mehr – Widerspruch."
    override val difficultyWeight = 0

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            if (state.effectiveCandidatesOf(p).isEmpty()) {
                return DeductionStep(
                    ruleId = id, kind = DeductionKind.CONTRADICTION, affectedPerson = p,
                    eliminatedCells = emptySet(), remainingCells = emptySet(),
                    referencedClues = state.clueIndicesOf(p),
                    explanation = "Person $p hat keine Kandidatenposition mehr – die Hinweise widersprechen sich.",
                    difficultyWeight = difficultyWeight, stepIndex = stepIndex
                )
            }
        }
        return null
    }
}

/** Einzige Kandidatenzelle: die Position steht endgültig fest (PLACE). */
internal object SingleCandidateRule : DeductionRule {
    override val id = "single_candidate"
    override val description = "Nur noch eine Kandidatenzelle übrig – Position ist eindeutig."
    override val difficultyWeight = 1

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            val eff = state.effectiveCandidatesOf(p)
            if (eff.size == 1) {
                val cell = eff[0]
                return DeductionStep(
                    ruleId = id, kind = DeductionKind.PLACE, affectedPerson = p,
                    eliminatedCells = emptySet(), remainingCells = setOf(cell),
                    referencedClues = state.clueIndicesOf(p),
                    explanation = "Person $p kann nur noch auf Zelle $cell stehen.",
                    difficultyWeight = difficultyWeight, stepIndex = stepIndex
                )
            }
        }
        return null
    }
}

/**
 * Direkter Ausschluss durch einen Clue: Trial-Placement auf einer strukturellen
 * Kandidatenzelle verletzt einen Clue – die Zelle wird ausgeschlossen (ELIMINATE).
 * Wertet die zentrale Clue-Semantik ([MurdokuClueEval.violated]) aus, genau wie
 * Constraint Solver und Hint-System.
 */
internal object ClueEliminationRule : DeductionRule {
    override val id = "clue_elimination"
    override val description = "Ein Hinweis schließt eine Kandidatenposition direkt aus."
    override val difficultyWeight = 1

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val obj = if (state.objects.size == state.cellCount) state.objects else IntArray(state.cellCount)
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            // alle Kandidatenzellen, deren Trial-Placement einen Clue verletzt, auf einen Schlag
            val personCell = IntArray(state.size + 1) { -1 }
            for (i in state.values.indices) if (state.values[i] != 0) personCell[state.values[i]] = i
            val eliminated = sortedSetOf<Int>()
            val refClues = sortedSetOf<Int>()
            val trial = state.values
            for (cell in state.candidates[p].sorted()) {
                trial[cell] = p
                personCell[p] = cell
                // eigene Clues zuerst (wie das Hint-System), dann alle übrigen
                val violated = try {
                    state.clues.withIndex()
                        .sortedBy { if (it.value.suspect == p) 0 else 1 }
                        .firstOrNull {
                            MurdokuClueEval.violated(it.value, trial, state.size, state.regions, state.victimCell, obj, personCell)
                        }
                } finally {
                    trial[cell] = 0
                    personCell[p] = -1
                }
                if (violated != null) {
                    eliminated.add(cell)
                    refClues.add(violated.index)
                }
            }
            if (eliminated.isNotEmpty()) {
                val firstClue = state.clues[refClues.first()]
                return DeductionStep(
                    ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = p,
                    eliminatedCells = eliminated,
                    remainingCells = (state.effectiveCandidatesOf(p) - eliminated).toSet(),
                    referencedClues = refClues.toList(),
                    explanation = "Hinweis von Person ${firstClue.suspect} (${firstClue.type}) schließt ${eliminated.size} Zellen für Person $p aus.",
                    difficultyWeight = difficultyWeight, stepIndex = stepIndex
                )
            }
        }
        return null
    }
}

/** Gemeinsame Basisklasse für „Hidden Single“-Regeln in Zeile/Spalte/Gebiet. */
internal abstract class HiddenUnitRule(
    override val difficultyWeight: Int
) : DeductionRule {

    /** Die zugehörige Einheit (Zeile/Spalte/Gebiet) eines Kandidaten. */
    abstract fun unitOf(cell: Int, state: DeductionState): Int
    abstract fun unitName(unit: Int): String

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            // Basiskandidaten genügen: Sind ALLE strukturellen Kandidaten von p in
            // derselben Einheit, gilt das erst recht für die clue-gefilterten.
            val base = state.candidates[p]
            if (base.size < 2) continue
            val units = base.map { unitOf(it, state) }.toSet()
            if (units.size != 1) continue
            val unit = units.first()
            // Alle Kandidaten von p liegen in derselben Einheit ⇒ kein anderer darf dort stehen.
            for (q in 1..state.size) {
                if (q == p || state.isPlaced(q)) continue
                val cell = state.candidates[q].firstOrNull { unitOf(it, state) == unit }
                if (cell != null) {
                    return DeductionStep(
                        ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = q,
                        eliminatedCells = setOf(cell),
                        remainingCells = (state.effectiveCandidatesOf(q) - cell).toSet(),
                        referencedClues = state.clueIndicesOf(p),
                        explanation = "Person $p steht sicher in ${unitName(unit)} – deshalb kann Person $q nicht auf Zelle $cell stehen.",
                        difficultyWeight = difficultyWeight, stepIndex = stepIndex
                    )
                }
            }
        }
        return null
    }
}

/** Hidden Single in einer Zeile. */
internal object HiddenRowRule : HiddenUnitRule(difficultyWeight = 2) {
    override val id = "hidden_row"
    override val description = "Alle Kandidaten einer Person liegen in derselben Zeile."
    override fun unitOf(cell: Int, state: DeductionState) = MurdokuGeometry.rowOf(cell, state.size)
    override fun unitName(unit: Int) = "Zeile $unit"
}

/** Hidden Single in einer Spalte. */
internal object HiddenColRule : HiddenUnitRule(difficultyWeight = 2) {
    override val id = "hidden_col"
    override val description = "Alle Kandidaten einer Person liegen in derselben Spalte."
    override fun unitOf(cell: Int, state: DeductionState) = MurdokuGeometry.colOf(cell, state.size)
    override fun unitName(unit: Int) = "Spalte $unit"
}

/** Hidden Single in einem Gebiet. */
internal object HiddenAreaRule : HiddenUnitRule(difficultyWeight = 2) {
    override val id = "hidden_area"
    override val description = "Alle Kandidaten einer Person liegen in demselben Gebiet."
    override fun unitOf(cell: Int, state: DeductionState) = state.regions[cell]
    override fun unitName(unit: Int) = "Gebiet $unit"
}

/**
 * Täteridentifikation: Genau eine Person (außer dem Opfer) kann im Opfer-Gebiet
 * stehen ⇒ Täter eindeutig bestimmt. Das Opfer wird über seine Identität
 * ([DeductionState.victimPerson]) ausgeschlossen – nicht über die Belegung der
 * Opfer-Zelle, die im Generator-/HumanSolver-Kontext erst im Laufe der Ableitung
 * entsteht. Ist die Opfer-Person unbekannt (0), fällt die Regel auf die Person
 * auf [DeductionState.victimCell] zurück (Spielkontext: Opfer vom Spieler platziert).
 * Zentrale Täterregel siehe [de.example.sudoku.logic.murdoku.MurdokuRules.culprit].
 */
internal object CulpritIdentifiedRule : DeductionRule {
    override val id = "culprit_identified"
    override val description = "Im Opfer-Gebiet kann nur noch eine Person stehen – der Täter ist eindeutig."
    override val difficultyWeight = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        if (state.culpritIdentified != 0) return null
        if (state.victimCell !in 0 until state.cellCount) return null
        val victimRegion = state.regions[state.victimCell]
        val victimPerson = if (state.victimPerson in 1..state.size) state.victimPerson
        else state.values[state.victimCell]
        val possible = (1..state.size).filter { p ->
            if (p == victimPerson) return@filter false
            if (state.isPlaced(p)) {
                state.regions[state.values.indexOf(p)] == victimRegion
            } else {
                state.candidates[p].any { state.regions[it] == victimRegion } ||
                    state.effectiveCandidatesOf(p).any { state.regions[it] == victimRegion }
            }
        }
        if (possible.size != 1) return null
        val culprit = possible.first()
        return DeductionStep(
            ruleId = id, kind = DeductionKind.CULPRIT_IDENTIFIED, affectedPerson = culprit,
            eliminatedCells = emptySet(),
            remainingCells = state.effectiveCandidatesOf(culprit).filter { state.regions[it] == victimRegion }.toSet(),
            referencedClues = state.clueIndicesOf(culprit),
            explanation = "Nur noch Person $culprit kann im Gebiet des Opfers stehen – der Täter ist Person $culprit.",
            difficultyWeight = difficultyWeight, stepIndex = stepIndex
        )
    }
}
