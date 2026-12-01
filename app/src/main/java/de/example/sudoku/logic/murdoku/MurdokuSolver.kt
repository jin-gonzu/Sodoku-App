package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue

/**
 * Backtracking-Solver für Murdoku: platziert size Personen so, dass jede Zeile
 * und jede Spalte genau eine Person enthält, die Vorgaben (givens) respektiert
 * und alle Clues erfüllt. Zählt Lösungen bis zu einem Limit.
 */
internal class MurdokuSolver(
    val size: Int,
    val regions: IntArray,
    val victimCell: Int,
    val givens: IntArray,
    val clues: List<MurdokuClue>
) {
    var nodeLimit: Long = 200_000L
    var aborted: Boolean = false
        private set
    private var nodes = 0L

    private val values = IntArray(size * size)
    private val colUsed = BooleanArray(size)
    private val personUsed = BooleanArray(size + 1)
    private val personGivenRow = IntArray(size + 1) { -1 }
    private val personGivenCol = IntArray(size + 1) { -1 }

    init {
        for (i in givens.indices) {
            val p = givens[i]
            if (p != 0) {
                personGivenRow[p] = i / size
                personGivenCol[p] = i % size
            }
        }
    }

    /** Findet bis zu [limit] Lösungen. Bricht nach [nodeLimit] Knoten ab ([aborted]). */
    fun findSolutions(limit: Int): List<IntArray> {
        val out = mutableListOf<IntArray>()
        backtrack(0, limit, out)
        return out
    }

    private fun backtrack(row: Int, limit: Int, out: MutableList<IntArray>) {
        if (aborted || out.size >= limit) return
        if (++nodes > nodeLimit) {
            aborted = true
            return
        }
        if (row == size) {
            if (clues.all { MurdokuClueEval.holds(it, values, size, regions, victimCell) }) {
                out.add(values.copyOf())
            }
            return
        }
        for (c in 0 until size) {
            if (colUsed[c]) continue
            for (p in 1..size) {
                if (personUsed[p]) continue
                if (personGivenRow[p] >= 0 && personGivenRow[p] != row) continue
                if (personGivenCol[p] >= 0 && personGivenCol[p] != c) continue
                val cell = row * size + c
                if (givens[cell] != 0 && givens[cell] != p) continue
                values[cell] = p
                colUsed[c] = true
                personUsed[p] = true
                if (clues.none { MurdokuClueEval.violated(it, values, size, regions, victimCell) }) {
                    backtrack(row + 1, limit, out)
                }
                values[cell] = 0
                colUsed[c] = false
                personUsed[p] = false
                if (aborted || out.size >= limit) return
            }
        }
    }
}
