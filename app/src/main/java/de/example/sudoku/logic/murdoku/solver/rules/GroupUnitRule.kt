package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Referenz: NakedGroupTechnique (difficulty 3) – k unplatzierte Personen, die
 * gemeinsam nur k Zeilen (bzw. Spalten) belegen können, füllen genau diese –
 * jede andere unplatzierte Person scheidet dort aus. Exhaustive Suche über
 * alle Teilmengen wie in der Referenz (k = 1..min(4, n-1), „naked quads sind
 * die praktische Obergrenze"); k = 1 ist der alte Hidden-Single-Spezialfall.
 */
internal object GroupUnitRule : DeductionRule {
    override val id = "group_unit"
    override val description = "k Personen sind gemeinsam auf k Zeilen/Spalten beschränkt – niemand sonst passt dort."
    override val difficultyWeight = 3

    /** Referenz: combinations.ts – alle k-Teilmengen in stabiler Reihenfolge. */
    private fun combinations(items: List<Int>, k: Int): List<List<Int>> {
        if (k == 0) return listOf(emptyList())
        if (items.size < k) return emptyList()
        val out = mutableListOf<List<Int>>()
        for (i in 0..items.size - k) {
            for (rest in combinations(items.drop(i + 1), k - 1)) {
                out.add(listOf(items[i]) + rest)
            }
        }
        return out
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val unplaced = cache.unplaced().filter { cache.domain(it).isNotEmpty() }
        val n = unplaced.size
        if (n < 2) return null
        val maxK = minOf(4, n - 1)

        for (isRow in listOf(true, false)) {
            fun unitOf(cell: Int): Int =
                if (isRow) MurdokuGeometry.rowOf(cell, state.width) else MurdokuGeometry.colOf(cell, state.width)

            val linesByPerson = unplaced.associateWith { p -> cache.domain(p).mapTo(HashSet()) { unitOf(it) } }

            for (k in 1..maxK) {
                for (subset in combinations(unplaced, k)) {
                    val union = mutableSetOf<Int>()
                    for (p in subset) union.addAll(linesByPerson.getValue(p))
                    if (union.size != k) continue
                    for (r in unplaced) {
                        if (r in subset) continue
                        val hit = state.candidates[r].filter { unitOf(it) in union }.toSortedSet()
                        if (hit.isNotEmpty()) {
                            return DeductionStep(
                                ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = r,
                                eliminatedCells = hit,
                                remainingCells = (state.effectiveCandidatesOf(r) - hit).toSet(),
                                referencedClues = subset.flatMap { state.clueIndicesOf(it) }.distinct().sorted(),
                                explanation = "Personen ${subset.joinToString(", ")} sind gemeinsam auf " +
                                    "${if (isRow) "Zeilen" else "Spalten"} ${union.sorted().joinToString(", ")} beschränkt und füllen sie – Person $r scheidet dort aus.",
                                difficultyWeight = difficultyWeight, stepIndex = stepIndex
                            )
                        }
                    }
                }
            }
        }
        return null
    }
}
