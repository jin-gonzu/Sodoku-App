package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClueType

/**
 * Fortgeschrittene Deduction Rules (Konzept §3.2 „kombinierte Regeln“):
 * vergleichen die Kandidatenmengen mehrerer Personen. Alle Regeln arbeiten auf
 * den engine-gepflegten Kandidatenmengen ([DeductionState.candidates]) – das ist
 * eine Obermenge der clue-gefeasible Kandidaten und macht Eliminierungen
 * konservativ; die Schlussfolgerung jeder Regel muss trotzdem für sich sound
 * sein (vgl. Issues #44–#46).
 */

/**
 * Naked Subset (Gewichtung 3): k (>= 3) unplatzierte Personen, deren Kandidaten
 * gemeinsam auf k Zellen beschränkt sind. Schubfachprinzip: die k Personen
 * belegen genau diese k Zellen – alle anderen scheiden dort aus. Die k=2-Variante
 * mit identischen Mengen ist [NakedPairRule].
 *
 * Die frühere Version schloss aus einer echten Teilmenge cp ⊆ cq, dass q keine
 * cp-Zelle nutzen kann – unsound (Issue #45): p belegt nur EINE Zelle von cp,
 * die übrigen bleiben für q frei (Gegenbeispiel: p->c1, q->c2 mit cp = {c1, c2}).
 */
internal object SubsetRule : DeductionRule {
    override val id = "subset"
    override val description = "k Personen sind gemeinsam auf k Zellen beschränkt (naked subset)."
    override val difficultyWeight = 3

    /** Obergrenze für k: Tripel/Quadrupel sind die praktisch relevanten Fälle,
     *  größere Mengen würden die Suche deutlich verteuern. */
    private const val MAX_PERSONS = 4

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val avail = (1..state.size).filter { !state.isPlaced(it) && state.candidates[it].size >= 2 }
        fun search(from: Int, persons: List<Int>, cells: Set<Int>): DeductionStep? {
            if (persons.size >= 3 && cells.size == persons.size) {
                for (r in 1..state.size) {
                    if (r in persons || state.isPlaced(r)) continue
                    val hit = (state.candidates[r] intersect cells).toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = r,
                            eliminatedCells = hit,
                            remainingCells = (state.candidates[r] - hit).toSortedSet(),
                            referencedClues = persons.flatMap { state.clueIndicesOf(it) }.distinct().sorted(),
                            explanation = "Personen ${persons.joinToString(", ")} sind gemeinsam auf die Zellen ${cells.sorted()} beschränkt – Person $r scheidet dort aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
            if (persons.size >= MAX_PERSONS) return null
            for (i in from until avail.size) {
                val q = avail[i]
                val nextCells = cells + state.candidates[q]
                // Zellen-Defizit nicht mehr durch die verbleibenden Personen ausgleichbar
                if (nextCells.size - (persons.size + 1) > avail.size - (i + 1)) continue
                search(i + 1, persons + q, nextCells)?.let { return it }
            }
            return null
        }
        return search(0, emptyList(), emptySet())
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
 * Pointing (Gewichtung 2): Person p muss laut IN_AREA-Clue in Gebiet A stehen,
 * und alle ihre Kandidaten in A liegen in derselben Zeile/Spalte ⇒ p steht dort
 * sicher – p selbst scheidet im Rest dieser Zeile/Spalte außerhalb von A aus.
 *
 * Die frühere Variante schloss aus „p's Kandidaten in Zeile r liegen alle in
 * einem Gebiet", dass andere Personen im Rest der Zeile ausscheiden – unsound
 * (Issue #46): Die Prämisse erzwingt nicht, dass p in Zeile r steht (p's
 * Kandidaten dürfen über mehrere Zeilen verteilt sein). Das Sudoku-Pendant
 * gilt nur, weil jede Ziffer zwingend in jeder Box vorkommt – Personen in
 * Murdoku nicht; die Gebiets-Mitgliedschaft muss hier per Clue belegt sein.
 */
internal object PointingRule : DeductionRule {
    override val id = "pointing"
    override val description = "Person muss in einem Gebiet stehen und kommt dort nur in einer Zeile/Spalte vor."
    override val difficultyWeight = 2

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        for (p in 1..state.size) {
            if (state.isPlaced(p)) continue
            val cp = state.candidates[p]
            if (cp.size < 2) continue
            // Gebiete, in denen p laut IN_AREA-Clue zwingend steht
            val requiredRegions = state.clues
                .filter { it.suspect == p && it.type == MurdokuClueType.IN_AREA }
                .map { it.other }
                .toSet()
            for (region in requiredRegions) {
                val inArea = cp.filter { state.regions[it] == region }
                if (inArea.size < 2) continue // ein Kandidat in A übernimmt ClueEliminationRule
                val rows = inArea.map { MurdokuGeometry.rowOf(it, state.width) }.toSet()
                if (rows.size == 1) {
                    val row = rows.first()
                    val hit = cp.filter {
                        MurdokuGeometry.rowOf(it, state.width) == row && state.regions[it] != region
                    }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = p,
                            eliminatedCells = hit,
                            remainingCells = (cp - hit).toSortedSet(),
                            referencedClues = state.clueIndicesOf(p),
                            explanation = "Person $p muss in Gebiet $region stehen und kommt dort nur in Zeile $row vor – im Rest der Zeile scheidet sie aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
                val cols = inArea.map { MurdokuGeometry.colOf(it, state.width) }.toSet()
                if (cols.size == 1) {
                    val col = cols.first()
                    val hit = cp.filter {
                        MurdokuGeometry.colOf(it, state.width) == col && state.regions[it] != region
                    }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = p,
                            eliminatedCells = hit,
                            remainingCells = (cp - hit).toSortedSet(),
                            referencedClues = state.clueIndicesOf(p),
                            explanation = "Person $p muss in Gebiet $region stehen und kommt dort nur in Spalte $col vor – im Rest der Spalte scheidet sie aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
        }
        return null
    }
}
