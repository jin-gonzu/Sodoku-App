package de.example.sudoku.logic

import de.example.sudoku.model.KillerCage

/** Regelprüfung unabhängig von einer gespeicherten Lösung. */
internal object RuleChecker {

    /** Alle befüllten Felder, die an einem Regelverstoß beteiligt sind. */
    fun conflicts(values: List<Int>, cages: List<KillerCage>): Set<Int> {
        val result = HashSet<Int>()
        for (unit in Grid.UNITS) markDuplicates(unit.asList(), values, result)
        for (cage in cages) {
            markDuplicates(cage.cells, values, result)
            var partial = 0
            var empty = 0
            for (c in cage.cells) {
                if (values[c] == 0) empty++ else partial += values[c]
            }
            val impossible = partial + Grid.minSum(empty) > cage.sum ||
                partial + Grid.maxSum(empty) < cage.sum
            if (impossible) cage.cells.filterTo(result) { values[it] != 0 }
        }
        return result
    }

    /** Kandidaten-Bitmaske pro Feld (0 für befüllte Felder). Setzt konfliktfreie Werte voraus. */
    fun candidates(values: List<Int>, cages: List<KillerCage>): IntArray {
        val solver = BitSolver(values.toIntArray(), cages)
        return IntArray(81) { if (values[it] == 0) solver.candidateMask(it) else 0 }
    }

    private fun markDuplicates(cells: List<Int>, values: List<Int>, out: MutableSet<Int>) {
        val first = IntArray(10) { -1 }
        for (c in cells) {
            val v = values[c]
            if (v == 0) continue
            if (first[v] >= 0) {
                out.add(c)
                out.add(first[v])
            } else first[v] = c
        }
    }
}
