package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep

/**
 * Naked Group über Zeilen/Spalten (Gewichtung 3) – Port von nakedGroupRows/Cols aus
 * dem Referenzprojekt: Sind k unplatzierte Personen gemeinsam auf k Zeilen (bzw.
 * Spalten) beschränkt (die Vereinigung ihrer Kandidaten liegt in genau k Zeilen),
 * belegen diese k Personen genau diese k Zeilen – jede andere unplatzierte Person
 * scheidet dort aus („E und F nehmen Zeile 2+3 ⇒ niemand sonst dort“).
 *
 * [de.example.sudoku.logic.murdoku.solver.rules.HiddenRowRule]/[HiddenColRule]
 * sind der Spezialfall k = 1. Sound per Schubfachprinzip: jede der k Personen
 * MUSS in einer der k Zeilen stehen (alle ihre Kandidaten liegen dort), also
 * belegen sie alle k Zeilen.
 *
 * Damit deckt diese Regel auch objectPigeonhole des Referenzprojekts auf
 * Einheiten-Ebene ab: Personen, die per ON_OBJECT-Clue auf die Zellen eines
 * Objekttyps confined sind, bilden hier die nicht-angreifende Gruppe (die
 * feinere Zellen-Ebene braucht das Merkmals-Vokabular der Referenz nicht).
 */
internal object GroupUnitRule : DeductionRule {
    override val id = "group_unit"
    override val description = "k Personen sind gemeinsam auf k Zeilen/Spalten beschränkt – niemand sonst passt dort."
    override val difficultyWeight = 3

    /** Obergrenze für k (Paare und Tripel sind die praktisch relevanten Fälle). */
    private const val MAX_PERSONS = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val unplaced = (1..state.size).filter { !state.isPlaced(it) && state.candidates[it].isNotEmpty() }
        if (unplaced.size < 2) return null

        for (isRow in listOf(true, false)) {
            fun unitOf(cell: Int): Int =
                if (isRow) MurdokuGeometry.rowOf(cell, state.size) else MurdokuGeometry.colOf(cell, state.size)

            // Greedy-Gruppierung: Anfangen bei jeder Person, weitere Personen aufnehmen,
            // solange die Vereinigung der Einheiten klein genug bleibt. Sobald die
            // Gruppe passt (k Personen auf k Einheiten), nicht weiter aufblähen.
            for (start in unplaced) {
                val persons = mutableListOf(start)
                val units = mutableSetOf<Int>()
                units.addAll(state.candidates[start].map(::unitOf))
                if (units.size > MAX_PERSONS) continue
                for (q in unplaced) {
                    if (q == start) continue
                    if (persons.size >= MAX_PERSONS) break
                    if (persons.size >= 2 && units.size == persons.size) break
                    val qUnits = state.candidates[q].map(::unitOf).toSet()
                    if (units.union(qUnits).size <= MAX_PERSONS) {
                        persons.add(q)
                        units.addAll(qUnits)
                    }
                }
                if (persons.size < 2 || units.size != persons.size) continue
                // k Personen füllen genau k Einheiten -> alle anderen dort ausschließen
                for (r in unplaced) {
                    if (r in persons) continue
                    val hit = state.candidates[r].filter { unitOf(it) in units }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return DeductionStep(
                            ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = r,
                            eliminatedCells = hit,
                            remainingCells = (state.effectiveCandidatesOf(r) - hit).toSet(),
                            referencedClues = persons.flatMap { state.clueIndicesOf(it) }.distinct().sorted(),
                            explanation = "Personen ${persons.joinToString(", ")} sind gemeinsam auf " +
                                "${if (isRow) "Zeilen" else "Spalten"} ${units.sorted().joinToString(", ")} beschränkt und füllen sie – Person $r scheidet dort aus.",
                            difficultyWeight = difficultyWeight, stepIndex = stepIndex
                        )
                    }
                }
            }
        }
        return null
    }
}
