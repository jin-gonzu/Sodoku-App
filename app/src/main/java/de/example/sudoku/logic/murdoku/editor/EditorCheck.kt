package de.example.sudoku.logic.murdoku.editor

import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.requireValid
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.solver.HumanSolveResult
import de.example.sudoku.logic.murdoku.solver.HumanSolver
import de.example.sudoku.logic.murdoku.validation.startCoverage
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.VOID_REGION
import de.example.sudoku.model.personLabel
import de.example.sudoku.model.walkableCellsOf

/**
 * „Prüfen“ des Level-Editors (Referenz: EditorScreen.check + engine checkLevel):
 * Eindeutigkeitssuche mit Knoten-Budget, pure vs. Widerspruchs-Lösbarkeit und
 * Startabdeckung – die Diagnose-API aus WP15/16 ([MurdokuSolver], [startCoverage],
 * [HumanSolver]).
 */

/** Ergebnis-Arten der Prüfung (Referenz: CheckResult.kind). */
enum class EditorCheckKind { OK, MULTI, NONE, ABORTED, ERROR }

/** Vollständiges Prüfungs-Ergebnis. */
data class EditorCheckResult(
    val kind: EditorCheckKind,
    /** Nur bei OK: Täter-Person (1..size), sonst -1. */
    val culpritPerson: Int = -1,
    /** Nur bei OK: Anzeigename des Täters. */
    val culpritName: String = "",
    /** Nur bei OK: true = per reiner Deduktion lösbar („pure“), false = nur mit Widerspruch. */
    val pure: Boolean? = null,
    /** Startabdeckung in Prozent (Union der eingeschränkten Verdächtigen). */
    val coveragePercent: Int = 0,
    /** Mittlere Domänenbreite je Verdächtigem in Prozent. */
    val breadthPercent: Int = 0,
    /** Besuchte Solver-Knoten. */
    val nodes: Long = 0
)

/**
 * Knoten-Budget der Eindeutigkeitssuche (Referenz: CHECK_BUDGET = 500.000 –
 * echte Level bleiben weit darunter, ein degeneriertes Brett (Mordregel
 * unerfüllbar) bricht nach ~0,4 s ab statt „0 Lösungen“ ewig zu beweisen).
 */
const val EDITOR_CHECK_BUDGET = 500_000L

/**
 * Billiger Struktur-Check ohne Solver: das Brett muss mindestens 2 Räume haben
 * (sonst kann das Opfer nie allein mit genau einem Verdächtigen sein) und ein
 * gültiges Level bauen (Referenz: boardReady – Check/Play/Save bleiben sonst aus).
 */
fun editorBoardReady(state: EditorState): Boolean {
    if (usedRegions(state).size < 2) return false
    return runCatching {
        toBundledLevel(state, "editor-validate", "validate", "easy").requireValid()
    }.isSuccess
}

/**
 * Prüft ein gebautes Editor-Level: zählt Lösungen bis 2 (Budget [budget]),
 * ermittelt bei Eindeutigkeit den Täter, die Lösbarkeit per reiner Logik
 * (HumanSolver) und die Startabdeckung (WP16).
 */
fun checkEditorLevel(level: BundledMurdokuLevel, budget: Long = EDITOR_CHECK_BUDGET): EditorCheckResult {
    val size = level.size
    val cells = level.width * level.height
    val regions = level.regions.toIntArray()
    val objects = IntArray(cells) { level.objects.getOrElse(it) { 0 } }
    val ground = IntArray(cells) { level.ground.getOrElse(it) { 0 } }
    val walkable = walkableCellsOf(objects = objects.toList(), ground = ground.toList(), regions = level.regions).toSet()
    // begehbare Zellen insgesamt (Referenz: board.occupiableCells – total der
    // Coverage); Void-Zellen sind nie begehbar (Referenz isOccupiable).
    val occupiable = (0 until cells)
        .filter { regions[it] != VOID_REGION && (objects[it] == 0 || it in walkable) }
        .toSet()
    val victimPerson = level.bundledVictimPerson
    val attributes = IntArray(size + 1) { p -> level.attributes.getOrElse(p - 1) { 0 } }
    val features = MurdokuBoardFeatures(
        windows = level.windows.toBooleanArray(),
        doors = level.doors.toBooleanArray(),
        outsideRegions = level.outsideRegions.toBooleanArray()
    )
    val clues = level.structuredClues
    val solver = MurdokuSolver(
        size = size,
        regions = regions,
        victimCell = -1,
        givens = IntArray(cells),
        clues = clues,
        objects = objects,
        walkable = walkable,
        victimPerson = victimPerson,
        attributes = attributes,
        features = features,
        ground = ground
    )
    solver.nodeLimit = budget
    val solutions = solver.findSolutions(2)
    if (solver.aborted) return EditorCheckResult(EditorCheckKind.ABORTED, nodes = solver.nodes)
    if (solutions.isEmpty()) return EditorCheckResult(EditorCheckKind.NONE, nodes = solver.nodes)
    if (solutions.size > 1) return EditorCheckResult(EditorCheckKind.MULTI, nodes = solver.nodes)
    val sol = solutions[0]
    val vc = if (victimPerson in 1..size) sol.indexOf(victimPerson) else -1
    val culprit = MurdokuRules.culprit(sol, size, regions, vc, victimPerson)
    // pure vs. contradiction: derselbe Human-Solver-Verlauf wie die Schwierigkeit
    val human = HumanSolver.solve(
        size = size,
        regions = regions,
        victimCell = -1,
        givens = IntArray(cells),
        clues = clues,
        objects = objects,
        walkable = walkable,
        victimPerson = victimPerson,
        attributes = attributes,
        features = features,
        ground = ground
    )
    val pure = human.result == HumanSolveResult.FULLY_SOLVABLE
    val cov = startCoverage(
        size, regions, -1, clues, objects, occupiable,
        victimPerson = victimPerson, attributes = attributes, features = features,
        width = level.width, height = level.height, ground = ground
    )
    val culpritName = if (culprit in 1..size) {
        level.personNames.getOrElse(culprit - 1) { "" }.ifBlank { personLabel(culprit, victimPerson) }
    } else ""
    return EditorCheckResult(
        kind = EditorCheckKind.OK,
        culpritPerson = culprit,
        culpritName = culpritName,
        pure = pure,
        coveragePercent = (cov.constrainedRatio * 100).toInt(),
        breadthPercent = (cov.avgBreadth * 100).toInt(),
        nodes = solver.nodes
    )
}
