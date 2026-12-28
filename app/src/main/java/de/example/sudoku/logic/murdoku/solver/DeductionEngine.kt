package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.rules.CandidateSets
import de.example.sudoku.logic.murdoku.solver.rules.CaseSplitRule
import de.example.sudoku.logic.murdoku.solver.rules.ClueEliminationRule
import de.example.sudoku.logic.murdoku.solver.rules.ContradictionRule
import de.example.sudoku.logic.murdoku.solver.rules.CulpritIdentifiedRule
import de.example.sudoku.logic.murdoku.solver.rules.BoardClueRule
import de.example.sudoku.logic.murdoku.solver.rules.GroupUnitRule
import de.example.sudoku.logic.murdoku.solver.rules.CompanionPairingRule
import de.example.sudoku.logic.murdoku.solver.rules.CompanionRoomFitRule
import de.example.sudoku.logic.murdoku.solver.rules.CrossCenterRule
import de.example.sudoku.logic.murdoku.solver.rules.EmptyRoomForcingRule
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
import de.example.sudoku.logic.murdoku.solver.rules.stripLineOf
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
        values: IntArray = IntArray(0),
        marks: List<Int> = emptyList(),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
        ground: IntArray = IntArray(0)
    ): DeductionState {
        val cellCount = width * height
        val obj = if (objects.size == cellCount) objects else IntArray(cellCount)
        val grnd = if (ground.size == cellCount) ground else IntArray(cellCount)
        val giv = if (givens.size == cellCount) givens else IntArray(cellCount)
        val vals = if (values.size == cellCount) values.copyOf() else IntArray(cellCount)
        // Vorgaben sind feste Platzierungen
        for (i in giv.indices) if (giv[i] != 0) vals[i] = giv[i]
        return DeductionState(
            size = size,
            width = width,
            height = height,
            regions = regions,
            victimCell = victimCell,
            victimPerson = victimPerson.coerceIn(0, size),
            givens = giv,
            clues = clues,
            objects = obj,
            ground = grnd,
            walkable = walkable,
            attributes = attributes,
            features = features,
            values = vals,
            candidates = CandidateSets.initialCandidates(
                size, regions, victimCell, giv, clues, obj, walkable, vals, marks, width, height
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
                // Referenz SolveContext.place: die Zelle samt Zeile und Spalte
                // faellt fuer jede andere Person (eigene Zeile UND Spalte je Person).
                stripLineOf(state.size, next.candidates, step.affectedPerson, cell)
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
        /**
         * Basis-Regelsatz (Referenz createForwardTechniques 'base'): alle
         * Forward-Techniken ohne Hypothesen – auch die inneren Regelmengen der
         * Hypothesen-Techniken.
         */
        fun baseRules(): List<DeductionRule> = listOf(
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
            RoomAssignmentRule
        )

        /**
         * Standard-/Spieler-Regelsatz: Basis + emptyRoomForcing(8) +
         * konvergenter CaseSplit + tighter CaseSplit + Täter. Die tiefen
         * Widerspruchs-Varianten und Forcing sind in der Referenz
         * Diagnose-only und bleiben außen vor.
         */
        fun defaultRules(): List<DeductionRule> {
            val base = baseRules()
            return base + listOf(
                EmptyRoomForcingRule(base, 8),
                CaseSplitRule(base, convergentOnly = true),
                CaseSplitRule(base, convergentOnly = false, tight = true),
                CulpritIdentifiedRule
            )
        }

        /**
         * Generator-Annahme-Pipeline (Referenz noCaseSplit): Basis +
         * emptyRoomForcing mit NUR ~2 offensichtlichen Schritten Tiefe –
         * KEIN CaseSplit (ein Level, das eine Fallunterscheidung braucht, ist
         * vom Generator nicht als menschlich lösbar akzeptiert).
         */
        fun generatorRules(): List<DeductionRule> {
            val base = baseRules()
            return base + listOf(
                EmptyRoomForcingRule(base, 2),
                CulpritIdentifiedRule
            )
        }
    }
}
