package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Fortgeschrittene Deduction Rules (Konzept §3.2 „kombinierte Regeln“):
 * vergleichen die Kandidatenmengen mehrerer Personen. Alle Regeln arbeiten auf
 * den engine-gepflegten Kandidatenmengen ([DeductionState.candidates]) – das ist
 * Obermenge der clue-gefeasible Kandidaten, daher sind die Schlüsse stets solide.
 */

/**
 * Subset-Regel (Gewichtung 3): Ist die Kandidatenmenge von p eine echte Teilmenge
 * der von q, kann q keine dieser Zellen mehr nutzen (p könnte sie belegen).
 */
internal object SubsetRule : DeductionRule {
    override val id = "subset"
    override val description = "Kandidatenmenge einer Person ist Teilmenge einer anderen."
    override val difficultyWeight = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            val cp = state.candidates[p]
            if (cp.size < 2) continue
            for (q in 1..state.size) {
                if (q == p || state.isPlaced(q)) continue
                val cq = state.candidates[q]
                if (cq.size <= cp.size) continue
                if (cp.all { it in cq }) {
                    return DeductionStep(
                        ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = q,
                        eliminatedCells = cp.toSortedSet(),
                        remainingCells = (cq - cp).toSortedSet(),
                        referencedClues = state.clueIndicesOf(p) + state.clueIndicesOf(q),
                        explanation = "Alle Kandidaten von Person $p liegen auch bei Person $q – Person $q kann dort nicht stehen (${cp.size} Zellen).",
                        difficultyWeight = difficultyWeight, stepIndex = stepIndex
                    )
                }
            }
        }
        return null
    }
}

/**
 * Naked Pair (Gewichtung 3): Zwei Personen haben exakt dieselbe 2-Zellen-Kandidatenmenge
 * ⇒ diese beiden Zellen scheiden für alle anderen Personen aus.
 */
internal object NakedPairRule : DeductionRule {
    override val id = "naked_pair"
    override val description = "Zwei Personen mit derselben 2er-Kandidatenmenge."
    override val difficultyWeight = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            val cp = state.candidates[p]
            if (cp.size != 2) continue
            for (q in p + 1..state.size) {
                if (state.isPlaced(q)) continue
                if (state.candidates[q] != cp) continue
                // Paar gefunden: Zellen bei allen übrigen streichen
                for (r in 1..state.size) {
                    if (r == p || r == q || state.isPlaced(r)) continue
                    val hit = (state.candidates[r] intersect cp).toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = r,
                            eliminatedCells = hit,
                            remainingCells = (state.candidates[r] - hit).toSortedSet(),
                            referencedClues = state.clueIndicesOf(p) + state.clueIndicesOf(q),
                            explanation = "Personen $p und $q können nur auf Zellen $cp stehen – Person $r scheidet dort aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
        }
        return null
    }
}

/**
 * Pointing (Gewichtung 2): Alle Kandidaten von p in einer Zeile liegen in demselben
 * Gebiet ⇒ der Rest dieser Zeile (außerhalb des Gebiets) scheidet für andere aus.
 * Analog für Spalten.
 */
internal object PointingRule : DeductionRule {
    override val id = "pointing"
    override val description = "Kandidaten einer Person in Zeile/Spalte liegen in einem Gebiet."
    override val difficultyWeight = 2

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            val cp = state.candidates[p]
            if (cp.size < 2) continue
            // Zeilen prüfen
            for (row in 0 until state.size) {
                val inRow = cp.filter { MurdokuGeometry.rowOf(it, state.size) == row }
                if (inRow.isEmpty()) continue
                val regions = inRow.map { state.regions[it] }.toSet()
                if (regions.size != 1) continue
                val region = regions.first()
                for (q in 1..state.size) {
                    if (q == p || state.isPlaced(q)) continue
                    val hit = state.candidates[q].filter {
                        MurdokuGeometry.rowOf(it, state.size) == row && state.regions[it] != region
                    }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = q,
                            eliminatedCells = hit,
                            remainingCells = (state.candidates[q] - hit).toSortedSet(),
                            referencedClues = state.clueIndicesOf(p),
                            explanation = "Person $p steht in Zeile $row sicher in Gebiet $region – Person $q scheidet im Rest der Zeile aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
            // Spalten prüfen
            for (col in 0 until state.size) {
                val inCol = cp.filter { MurdokuGeometry.colOf(it, state.size) == col }
                if (inCol.isEmpty()) continue
                val regions = inCol.map { state.regions[it] }.toSet()
                if (regions.size != 1) continue
                val region = regions.first()
                for (q in 1..state.size) {
                    if (q == p || state.isPlaced(q)) continue
                    val hit = state.candidates[q].filter {
                        MurdokuGeometry.colOf(it, state.size) == col && state.regions[it] != region
                    }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = q,
                            eliminatedCells = hit,
                            remainingCells = (state.candidates[q] - hit).toSortedSet(),
                            referencedClues = state.clueIndicesOf(p),
                            explanation = "Person $p steht in Spalte $col sicher in Gebiet $region – Person $q scheidet im Rest der Spalte aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
        }
        return null
    }
}
