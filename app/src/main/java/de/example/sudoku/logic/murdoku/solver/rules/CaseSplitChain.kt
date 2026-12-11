package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.solver.DeductionState

/**
 * Rendert aus den Trial-Daten der [CaseSplitRule] die lesbare
 * „wenn X hier → … → unmöglich“-Kette (Referenz CaseSplitTechnique) als
 * mehrzeilige Erklärung für den Hinweis-Kasten. Reine String-Generierung –
 * jede Zeile stammt aus dem propagierten Trial-Zustand (Zwangs-Platzierungen,
 * leere Kandidatenmengen, gescheiterter Mord), nie aus der gespeicherten Lösung.
 */
internal object CaseSplitChain {

    /** Zellenname wie im Hinweis-Kasten der UI (Zr/Ss, Issue #56); [width] = Brettbreite. */
    internal fun cellName(width: Int, cell: Int): String =
        "Z" + (cell / width + 1) + "/S" + (cell % width + 1)

    /**
     * Tight-Kette (Referenz: kurzer Widerspruch): „Angenommen Person p steht
     * auf Zelle c“ – dann die Zwangs-Folgen der Weiter-Propagierung und die
     * Person ohne freies Feld (bzw. der gescheiterte Mord), dann der Widerspruch.
     */
    internal fun tight(state: DeductionState, p: Int, cell: Int, trial: DeductionState): String {
        val size = state.size
        val lines = mutableListOf("Wenn Person $p auf ${cellName(state.width, cell)} stünde:")
        for (q in 1..size) {
            val c = trial.values.indexOf(q)
            if (q != p && c >= 0 && state.values.indexOf(q) < 0) {
                lines.add("→ müsste Person $q auf ${cellName(state.width, c)} stehen.")
            }
        }
        val starved = starvedPersons(trial)
        for (q in starved) {
            lines.add("→ hätte Person $q kein freies Feld mehr.")
        }
        if (starved.isEmpty() && !murderPossible(DomainCache(trial), trial)) {
            lines.add("→ ließe sich der Mord nicht mehr aufklären.")
        }
        lines.add("→ Widerspruch – ${cellName(state.width, cell)} ist für Person $p unmöglich.")
        return lines.joinToString("\n")
    }

    /**
     * Convergent-Kette (Referenz: „egal wo X steht“): eine Zeile je Fall der
     * Fallunterscheidung (Zwangs-Platzierungen des Trials bzw. die gesperrte
     * Zeile/Spalte), dann die in JEDEM Fall blockierten Zellen.
     */
    internal fun convergent(
        state: DeductionState,
        p: Int,
        cases: List<Pair<Int, DeductionState>>,
        blockedCells: Collection<Int>,
        other: Int
    ): String {
        val width = state.width
        val lines = mutableListOf("Wo kann Person $p stehen?")
        for ((cell, trial) in cases) {
            val forced = forcedPlacements(state, p, trial)
            lines.add(
                if (forced.isEmpty()) {
                    val row = MurdokuGeometry.rowOf(cell, width) + 1
                    val col = MurdokuGeometry.colOf(cell, width) + 1
                    "Wäre Person $p auf ${cellName(width, cell)} → sperrte sie Zeile $row und Spalte $col."
                } else {
                    "Wäre Person $p auf ${cellName(width, cell)} → müsste " +
                        forced.joinToString(", ") { (q, c) -> "Person $q auf ${cellName(width, c)}" } + "."
                }
            )
        }
        val names = blockedCells.sorted().joinToString(", ") { cellName(state.width, it) }
        val verb = if (blockedCells.size == 1) "bleibt" else "bleiben"
        lines.add("→ In jedem Fall $verb $names für Person $other blockiert.")
        return lines.joinToString("\n")
    }

    /** Zwangs-Platzierungen des Trials, die vor dem Trial noch nicht galten. */
    private fun forcedPlacements(state: DeductionState, except: Int, trial: DeductionState): List<Pair<Int, Int>> {
        val out = mutableListOf<Pair<Int, Int>>()
        for (q in 1..state.size) {
            val c = trial.values.indexOf(q)
            if (q != except && c >= 0 && state.values.indexOf(q) < 0) out.add(q to c)
        }
        return out
    }

    /** Unplatzierte Personen ohne jede Kandidatin im Trial (Referenz deadReason). */
    private fun starvedPersons(trial: DeductionState): List<Int> {
        val cache = DomainCache(trial)
        return (1..trial.size).filter { q -> !trial.isPlaced(q) && cache.domain(q).isEmpty() }
    }
}
