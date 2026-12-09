package de.example.sudoku.logic.murdoku.rules

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Single Source of Truth für die Kandidatenberechnung (Konzept §9.1):
 * Deduction Engine, Human Solver und Hint-System ermitteln Kandidatenpositionen
 * alle über diese Funktionen – der CSP-Solver nutzt dieselbe Clue-Semantik
 * ([MurdokuClueEval]) für sein Forward-Checking.
 *
 * Zwei Stufen:
 *  - [isBaseCandidate]: strukturell möglich (Zeile/Spalte frei, nicht blockiert,
 *    keine andere Person, keine abweichende Vorgabe, nicht markiert).
 *  - [isClueFeasible]: zusätzlich verletzt ein Trial-Placement keinen Clue.
 *    Erst die Kombination ist der Kandidatenbereich einer Person im Sinne der
 *    Deduction Engine (Konzept §3.1).
 */
internal object CandidateSets {

    /** Blockierte Zellen: Objekt drauf und nicht begehbar. */
    fun blockedCells(objects: IntArray, cellCount: Int, walkable: Set<Int>): BooleanArray =
        BooleanArray(cellCount) { i -> objects.getOrElse(i) { 0 } != 0 && i !in walkable }

    /** Strukturelle Kandidatenprüfung (ohne Clue-Auswertung). */
    fun isBaseCandidate(
        cell: Int,
        person: Int,
        values: IntArray,
        size: Int,
        givens: IntArray,
        blocked: BooleanArray,
        marks: List<Int>
    ): Boolean {
        if (cell !in values.indices) return false
        if (blocked[cell]) return false
        if (values[cell] != 0) return false
        val g = givens[cell]
        if (g != 0 && g != person) return false
        if (MurdokuRules.isMarked(marks, cell, person)) return false
        val r = MurdokuGeometry.rowOf(cell, size)
        val c = MurdokuGeometry.colOf(cell, size)
        for (i in 0 until values.size) {
            val v = values[i]
            if (v == 0 || i == cell) continue
            if (MurdokuGeometry.rowOf(i, size) == r || MurdokuGeometry.colOf(i, size) == c) return false
        }
        return true
    }

    /**
     * Clue-Feasibility: Trial-Placement von [person] auf [cell] verletzt keinen Clue.
     * Nutzt ausschließlich die zentrale Auswertung [MurdokuClueEval.violated].
     */
    fun isClueFeasible(
        cell: Int,
        person: Int,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        clues: List<MurdokuClue>,
        objects: IntArray,
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ): Boolean {
        val trial = values.copyOf()
        val personCell = IntArray(size + 1) { -1 }
        for (i in trial.indices) if (trial[i] != 0) personCell[trial[i]] = i
        trial[cell] = person
        personCell[person] = cell
        val obj = if (objects.size == values.size) objects else IntArray(values.size)
        return clues.none {
            MurdokuClueEval.violated(it, trial, size, regions, victimCell, obj, personCell, victimPerson, attributes, features)
        }
    }

    /** Strukturelle Kandidaten einer Person (ohne Clue-Filter). */
    fun baseCandidates(
        person: Int,
        values: IntArray,
        size: Int,
        givens: IntArray,
        blocked: BooleanArray,
        marks: List<Int>
    ): List<Int> {
        val out = mutableListOf<Int>()
        for (cell in values.indices) {
            if (isBaseCandidate(cell, person, values, size, givens, blocked, marks)) out.add(cell)
        }
        return out
    }

    /**
     * Kandidatenbereich einer Person: strukturell möglich UND clue-feasible.
     * Trial-Placement mutiert [values] nur temporär (sofortiges Revert), damit keine
     * Arrays pro Zelle kopiert werden müssen.
     */
    fun effectiveCandidates(
        person: Int,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray,
        blocked: BooleanArray,
        marks: List<Int>,
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ): List<Int> {
        val obj = if (objects.size == values.size) objects else IntArray(values.size)
        val personCell = IntArray(size + 1) { -1 }
        for (i in values.indices) if (values[i] != 0) personCell[values[i]] = i
        return baseCandidates(person, values, size, givens, blocked, marks).filter { cell ->
            values[cell] = person
            personCell[person] = cell
            val ok = try {
                clues.none {
                    MurdokuClueEval.violated(it, values, size, regions, victimCell, obj, personCell, victimPerson, attributes, features)
                }
            } finally {
                values[cell] = 0
                personCell[person] = -1
            }
            ok
        }
    }

    /**
     * Initialer Kandidatenzustand der Deduction Engine:
     * candidates[person] = strukturelle Kandidaten (Clue-Eliminations laufen als
     * eigene Deduction Rules, damit jeder Ausschluss begründet ist).
     */
    fun initialCandidates(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray,
        walkable: Set<Int>,
        values: IntArray,
        marks: List<Int>
    ): Array<MutableSet<Int>> {
        val cellCount = size * size
        val obj = if (objects.size == cellCount) objects else IntArray(cellCount)
        val blocked = blockedCells(obj, cellCount, walkable)
        return Array(size + 1) { p ->
            if (p == 0) mutableSetOf()
            else baseCandidates(p, values, size, givens, blocked, marks).toMutableSet()
        }
    }
}
