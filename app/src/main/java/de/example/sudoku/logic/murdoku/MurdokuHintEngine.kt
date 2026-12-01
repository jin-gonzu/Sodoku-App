package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue

/**
 * Ein erklärender Hinweis-Schritt. Die Auswertung benutzt ausschließlich dieselbe
 * zentrale Regelauswertung ([MurdokuClueEval]) wie Solver und UI.
 */
data class MurdokuHint(
    val kind: Kind,
    val person: Int,
    /** Zielzelle bei [Kind.PLACE]. */
    val cell: Int = -1,
    /** Zellen, die ein Hinweis ausschließt (bei [Kind.ELIMINATE] genau eine). */
    val eliminatedCells: List<Int> = emptyList(),
    /** Der zugrunde liegende Clue (bei [Kind.ELIMINATE] und [Kind.CONTRADICTION]). */
    val clue: MurdokuClue? = null
) {
    enum class Kind { PLACE, ELIMINATE, CONTRADICTION }
}

/**
 * Findet den nächsten sinnvollen logischen Schritt aus der aktuellen Teilbelegung:
 * 1. Widerspruch (eine unplatzierte Person hat kein Kandidatenfeld mehr),
 * 2. Platzierung (genau ein Kandidatenfeld übrig),
 * 3. Ausschluss (ein Feld ist durch einen Clue definitiv ausgeschlossen).
 * Kandidaten sind Zellen, die nicht blockiert/vorgegeben/belegt/markiert sind, deren
 * Zeile und Spalte frei sind und auf denen die Person keinen Clue verletzen würde.
 */
internal object MurdokuHintEngine {

    fun nextHint(
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        marks: List<Int> = emptyList()
    ): MurdokuHint? {
        val cellCount = size * size
        if (values.size != cellCount) return null
        val obj = if (objects.size == cellCount) objects else IntArray(cellCount)
        val blocked = BooleanArray(cellCount) { obj[it] != 0 && it !in walkable }
        val rowUsed = BooleanArray(size)
        val colUsed = BooleanArray(size)
        for (i in 0 until cellCount) {
            val p = values[i]
            if (p != 0) {
                rowUsed[MurdokuGeometry.rowOf(i, size)] = true
                colUsed[MurdokuGeometry.colOf(i, size)] = true
            }
        }
        val trial = values.copyOf()
        val trialPersonCell = IntArray(size + 1) { -1 }
        for (i in 0 until cellCount) if (values[i] != 0) trialPersonCell[values[i]] = i

        fun candidates(person: Int): List<Int> {
            val out = mutableListOf<Int>()
            for (cell in 0 until cellCount) {
                if (blocked[cell] || values[cell] != 0) continue
                if (givens[cell] != 0) continue
                if (MurdokuRules.isMarked(marks, cell, person)) continue
                val r = MurdokuGeometry.rowOf(cell, size)
                val c = MurdokuGeometry.colOf(cell, size)
                if (rowUsed[r] || colUsed[c]) continue
                trial[cell] = person
                trialPersonCell[person] = cell
                val ok = clues.none { MurdokuClueEval.violated(it, trial, size, regions, victimCell, obj, trialPersonCell) }
                trial[cell] = 0
                trialPersonCell[person] = -1
                if (ok) out.add(cell)
            }
            return out
        }

        // 1. Widerspruch
        for (person in 1..size) {
            if (values.indexOf(person) >= 0) continue
            if (candidates(person).isEmpty()) {
                return MurdokuHint(
                    kind = MurdokuHint.Kind.CONTRADICTION,
                    person = person,
                    clue = clues.firstOrNull { it.suspect == person }
                )
            }
        }

        // 2. Eindeutige Platzierung
        for (person in 1..size) {
            if (values.indexOf(person) >= 0) continue
            val cands = candidates(person)
            if (cands.size == 1) {
                return MurdokuHint(kind = MurdokuHint.Kind.PLACE, person = person, cell = cands[0])
            }
        }

        // 3. Ausschluss durch einen Clue: Zelle wäre zeilen-/spaltenmäßig möglich,
        //    verletzt aber einen Clue der Person.
        for (person in 1..size) {
            if (values.indexOf(person) >= 0) continue
            val myClues = clues.filter { it.suspect == person }
            if (myClues.isEmpty()) continue
            for (cell in 0 until cellCount) {
                if (blocked[cell] || values[cell] != 0 || givens[cell] != 0) continue
                if (MurdokuRules.isMarked(marks, cell, person)) continue
                val r = MurdokuGeometry.rowOf(cell, size)
                val c = MurdokuGeometry.colOf(cell, size)
                if (rowUsed[r] || colUsed[c]) continue
                trial[cell] = person
                trialPersonCell[person] = cell
                val violatedClue = clues.firstOrNull { MurdokuClueEval.violated(it, trial, size, regions, victimCell, obj, trialPersonCell) }
                trial[cell] = 0
                trialPersonCell[person] = -1
                if (violatedClue != null && violatedClue.suspect == person) {
                    return MurdokuHint(
                        kind = MurdokuHint.Kind.ELIMINATE,
                        person = person,
                        cell = cell,
                        eliminatedCells = listOf(cell),
                        clue = violatedClue
                    )
                }
            }
        }
        return null
    }
}
