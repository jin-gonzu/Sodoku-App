package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.rules.CandidateSets
import de.example.sudoku.logic.murdoku.solver.rules.ClueEliminationRule
import de.example.sudoku.logic.murdoku.solver.rules.ContradictionRule
import de.example.sudoku.logic.murdoku.solver.rules.CulpritIdentifiedRule
import de.example.sudoku.logic.murdoku.solver.rules.BoardClueRule
import de.example.sudoku.logic.murdoku.solver.rules.GroupUnitRule
import de.example.sudoku.logic.murdoku.solver.rules.CompanionPairingRule
import de.example.sudoku.logic.murdoku.solver.rules.CompanionRoomFitRule
import de.example.sudoku.logic.murdoku.solver.rules.CrossCenterRule
import de.example.sudoku.logic.murdoku.solver.rules.GroupRoomRule
import de.example.sudoku.logic.murdoku.solver.rules.ObjectPigeonholeRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomBijectionRule
import de.example.sudoku.logic.murdoku.solver.rules.ForcedCellRule
import de.example.sudoku.logic.murdoku.solver.rules.InsideXorRule
import de.example.sudoku.logic.murdoku.solver.rules.MurderRule
import de.example.sudoku.logic.murdoku.solver.rules.RectangleRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomAssignmentRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomCapacityRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomCoverageRule
import de.example.sudoku.logic.murdoku.solver.rules.HiddenSingleColRule
import de.example.sudoku.logic.murdoku.solver.rules.HiddenSingleRowRule
import de.example.sudoku.logic.murdoku.solver.rules.RelationalRule
import de.example.sudoku.logic.murdoku.solver.rules.SameObjectRule
import de.example.sudoku.logic.murdoku.solver.rules.UniqueConstraintRule
import de.example.sudoku.logic.murdoku.solver.rules.NakedPairRule
import de.example.sudoku.logic.murdoku.solver.rules.PointingRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomCountRule
import de.example.sudoku.logic.murdoku.solver.rules.RoomReasoningRule
import de.example.sudoku.logic.murdoku.solver.rules.SingleCandidateRule
import de.example.sudoku.logic.murdoku.solver.rules.SubsetRule
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Zentrale Deduction Engine (Konzept §3): gemeinsamer logischer Kern von
 * Generator, Human Solver, Schwierigkeitsbewertung und Hint-System.
 *
 * Die Engine arbeitet ausschließlich auf [DeductionState] – nie auf der
 * gespeicherten Lösung (Konzept §3.4). Jede Zustandsänderung ist ein
 * begründeter [DeductionStep]. Die Engine wählt niemals willkürlich eine
 * Position aus: Ein PLACE-Schritt ist nur zulässig, wenn genau ein Kandidat
 * übrig ist.
 */
internal class DeductionEngine(val rules: List<DeductionRule> = defaultRules()) {

    /** Initialer Zustand aus den spielerisch sichtbaren Informationen. */
    fun initialState(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        values: IntArray = IntArray(size * size),
        marks: List<Int> = emptyList(),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ): DeductionState {
        val cellCount = size * size
        val obj = if (objects.size == cellCount) objects else IntArray(cellCount)
        val giv = if (givens.size == cellCount) givens else IntArray(cellCount)
        val vals = if (values.size == cellCount) values.copyOf() else IntArray(cellCount)
        // Vorgaben sind feste Platzierungen
        for (i in giv.indices) if (giv[i] != 0) vals[i] = giv[i]
        return DeductionState(
            size = size,
            regions = regions,
            victimCell = victimCell,
            victimPerson = victimPerson.coerceIn(0, size),
            givens = giv,
            clues = clues,
            objects = obj,
            walkable = walkable,
            attributes = attributes,
            features = features,
            values = vals,
            candidates = CandidateSets.initialCandidates(
                size, regions, victimCell, giv, clues, obj, walkable, vals, marks
            ),
            marks = marks
        )
    }

    /** Nächster anwendbarer Schritt (erste Regel, die feuert) oder null. */
    fun nextStep(state: DeductionState, stepIndex: Int): DeductionStep? =
        rules.firstNotNullOfOrNull { it.findStep(state, stepIndex) }

    /** Wendet einen Schritt an und liefert den Folgezustand. */
    fun apply(state: DeductionState, step: DeductionStep): DeductionState {
        val next = state.copyState()
        when (step.kind) {
            DeductionKind.ELIMINATE -> {
                next.candidates[step.affectedPerson].removeAll(step.eliminatedCells)
            }
            DeductionKind.PLACE -> {
                val cell = step.remainingCells.first()
                next.values[cell] = step.affectedPerson
                next.candidates[step.affectedPerson] = mutableSetOf(cell)
                for (q in 1..state.size) {
                    if (q != step.affectedPerson) next.candidates[q].remove(cell)
                }
            }
            DeductionKind.CULPRIT_IDENTIFIED -> {
                return next.copy(culpritIdentified = step.affectedPerson)
            }
            DeductionKind.CONTRADICTION -> {
                // Zustand bleibt – der Human Solver wertet den Widerspruch aus
            }
        }
        return next
    }

    companion object {
        /** Standard-Regelsatz: Widerspruch, Platzierung, direkte Ausschlüsse, Hidden Singles, fortgeschrittene Regeln, Täter. */
        fun defaultRules(): List<DeductionRule> = listOf(
            ContradictionRule,
            SingleCandidateRule,
            ClueEliminationRule,
            UniqueConstraintRule,
            HiddenSingleRowRule,
            HiddenSingleColRule,
            ForcedCellRule,
            RelationalRule,
            SameObjectRule,
            GroupUnitRule,
            CrossCenterRule,
            RectangleRule,
            InsideXorRule,
            PointingRule,
            NakedPairRule,
            SubsetRule,
            RoomCountRule,
            BoardClueRule,
            RoomReasoningRule,
            RoomCoverageRule,
            RoomCapacityRule,
            RoomBijectionRule,
            GroupRoomRule,
            CompanionRoomFitRule,
            CompanionPairingRule,
            MurderRule,
            ObjectPigeonholeRule,
            RoomAssignmentRule,
            CulpritIdentifiedRule
        )
    }
}
