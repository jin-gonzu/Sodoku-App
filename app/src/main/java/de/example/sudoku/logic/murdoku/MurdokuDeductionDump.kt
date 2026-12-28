package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.VOID_REGION
import de.example.sudoku.model.personLabel
import de.example.sudoku.model.walkableCellsOf

/**
 * Deduktions-Dump für die Ctrl/Cmd+B-Taste im Spiel (Referenz game/debugSolve.ts,
 * logSolution): vollständig gelöstes Brett plus die Schritt-für-Schritt-Deduktion
 * der Engine als Text – lokal als Dialog („Dev-Dump“) statt Konsolenausgabe,
 * zusätzlich per android.util.Log.
 *
 * Rein (kein Android-Zugriff): [dump] bekommt den Spielstand plus die Clue-Texte
 * und Anzeigenamen vom Aufrufer; alle Solver-Läufe laufen mit demselben Knoten-Budget
 * wie die Editor-Prüfung, damit ein degeneriertes Brett die App nicht einfriert.
 */
object MurdokuDeductionDump {

    /** Knoten-Budget der Eindeutigkeitssuche (Referenz CHECK_BUDGET = 500.000). */
    const val CHECK_BUDGET = 500_000L

    /** Titelzeile des Dumps (Referenz console.group-Header). */
    fun header(state: MurdokuState): String =
        "[Murdoku] ${state.levelId.ifEmpty { state.levelTitle }}  ${state.width}×${state.height}"

    /**
     * Brett als Monospace-Raster (Referenz gridText): Personen-Buchstaben
     * (personLabel), `O` = Opfer, `·` = begehbar, `#` = blockiert.
     */
    fun gridText(state: MurdokuState, solution: List<Int>): String {
        // Lösung zellindiziert: Index = Zelle, Wert = Person (0 = leer).
        val placed = HashMap<Int, Int>()
        for (cell in solution.indices) {
            val person = solution[cell]
            if (person in 1..state.size) placed[cell] = person
        }
        val rows = mutableListOf<String>()
        for (row in 0 until state.height) {
            val line = StringBuilder()
            for (col in 0 until state.width) {
                val cell = row * state.width + col
                val who = placed[cell]
                line.append(
                    when {
                        who != null -> " ${personLabel(who, state.victimPerson)} "
                        state.regions.getOrNull(cell) == VOID_REGION -> " # "
                        state.walkableSet.contains(cell) || state.objects.getOrNull(cell) == 0 -> " · "
                        else -> " # "
                    }
                )
            }
            rows.add(line.toString())
        }
        return rows.joinToString("\n")
    }

    /**
     * Vollständiger Dump: Verdächtige mit Clue-Texten, Deduktionsweg (HumanSolver),
     * Eindeutigkeitsprüfung mit Mörder und Lösungsraster.
     *
     * [clueTexts]: Person (1..size) → ihre Clue-Texte (Aufrufer rendert sie, im Spiel
     * über [MurdokuClueText.asText] bzw. die Original-Notiz); ohne Eintrag leer.
     * [names]: Anzeigenamen (Index person-1); leer → personLabel.
     */
    fun dump(
        state: MurdokuState,
        clueTexts: Map<Int, List<String>> = emptyMap(),
        names: List<String> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine(header(state))

        // --- Verdächtige mit Clues (Referenz console.group "Verdächtige") ---
        sb.appendLine("Verdächtige")
        for (person in state.suspects) {
            val name = nameOf(state, names, person)
            val clues = clueTexts[person].orEmpty()
                .ifEmpty { state.clues.filter { it.suspect == person }.map { clueToString(it) } }
            sb.appendLine("  ${personLabel(person, state.victimPerson)} = $name: ${clues.joinToString("  |  ").ifEmpty { "(kein Hinweis)" }}")
        }
        if (state.victimPerson in 1..state.size) {
            sb.appendLine("  Opfer = ${nameOf(state, names, state.victimPerson)}")
        }

        // --- Deduktionsweg (Referenz console.group "Deduktion (Weg)") ---
        sb.appendLine("Deduktion (Weg)")
        val human = HumanSolver.solve(
            size = state.size,
            regions = state.regions.toIntArray(),
            victimCell = -1,
            givens = IntArray(state.cellCount),
            clues = state.clues,
            objects = state.objects.toIntArray(),
            walkable = state.walkableSet,
            victimPerson = state.victimPerson,
            attributes = state.traitsArray,
            features = state.boardFeatures,
            width = state.width,
            height = state.height,
            ground = state.ground.toIntArray()
        )
        for (step in human.steps) {
            sb.appendLine("  - ${step.explanation}")
        }
        sb.appendLine(
            "  Gelöst (reine Deduktion): ${if (human.result == HumanSolveResult.FULLY_SOLVABLE) "ja" else "nein"}" +
                " · Schritte: ${human.steps.size}"
        )

        // --- Lösung (Referenz checkLevel mit Budget: eindeutig? Mörder? Raster) ---
        sb.appendLine("Lösung")
        val cells = state.cellCount
        val walkable = walkableCellsOf(
            objects = state.objects, ground = state.ground, regions = state.regions
        ).toSet()
        val solver = MurdokuSolver(
            size = state.size,
            regions = state.regions.toIntArray(),
            victimCell = -1,
            givens = IntArray(cells),
            clues = state.clues,
            objects = state.objects.toIntArray(),
            walkable = walkable,
            victimPerson = state.victimPerson,
            attributes = state.traitsArray,
            features = state.boardFeatures,
            ground = state.ground.toIntArray()
        )
        solver.nodeLimit = CHECK_BUDGET
        val solutions = solver.findSolutions(2)
        when {
            solver.aborted -> sb.appendLine("  Eindeutig: unbekannt (Suche abgebrochen — Budget erschöpft)")
            solutions.isEmpty() -> sb.appendLine("  Eindeutig: nein (keine Lösung)")
            solutions.size >= 2 -> sb.appendLine("  Eindeutig: nein (mehrere Lösungen)")
            else -> {
                sb.appendLine("  Eindeutig: ja")
                val sol = solutions[0]
                val vc = if (state.victimPerson in 1..state.size) sol.indexOf(state.victimPerson) else -1
                val culprit = MurdokuRules.culprit(sol, state.size, state.regions.toIntArray(), vc, state.victimPerson)
                sb.appendLine("  Mörder: ${if (culprit in 1..state.size) nameOf(state, names, culprit) else "uneindeutig"}")
                sb.appendLine(gridText(state, sol.toList()).prependIndent("  "))
            }
        }
        return sb.toString().trimEnd()
    }

    private fun nameOf(state: MurdokuState, names: List<String>, person: Int): String =
        names.getOrElse(person - 1) { "" }.ifBlank { personLabel(person, state.victimPerson) }

    /** Kompakte Clue-Kurzform ohne Renderer (Clue-Typ + Personenbezug). */
    private fun clueToString(clue: MurdokuClue): String =
        buildString {
            append(clue.type)
            if (clue.suspect in 1..99) append(" P${clue.suspect}")
        }
}
