package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.walkableCellsOf

/**
 * Ergebnis der mathematischen Validierung (Konzept §11.2) – ein Timeout darf
 * niemals als erfolgreiche Validierung gelten; das Zeitbudget wird vom Generator
 * separat überwacht und als eigener Grund gemeldet.
 */
enum class ValidationResult {
    /** Genau eine Lösung und eindeutiger Täter. */
    UNIQUE,
    /** Mehrere Lösungen (oder keine eindeutige Täterzuordnung). */
    MULTIPLE,
    /** Keine Lösung – widersprüchlich. */
    CONTRADICTORY,
    /** Solver abgebrochen (Node-Limit erreicht). */
    ABORTED
}

/**
 * Level-Validator (Konzept §9.1): kapselt den Constraint Solver ([MurdokuSolver])
 * als Referenz für die mathematische Eindeutigkeit. Der Constraint Solver darf
 * nicht zur Bestimmung des menschlichen Schwierigkeitsgrads verwendet werden
 * (Konzept §4.1) – dafür ist der Human Solver zuständig.
 */
internal object LevelValidator {

    /** Node-Limit je nach Brettgröße (wie bisher im Generator). */
    fun nodeLimitFor(size: Int): Long = when {
        size <= 7 -> 5_000_000L
        size <= 10 -> 20_000_000L
        size <= 13 -> 60_000_000L
        else -> 150_000_000L
    }

    /**
     * Prüft ein Clue-Set auf mathematische Eindeutigkeit: Der Constraint Solver
     * sucht bis zu 2 Lösungen; UNIQUE erfordert genau eine Lösung mit eindeutigem
     * Täter ([MurdokuRules.culprit]).
     */
    fun validate(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        nodeLimit: Long = nodeLimitFor(size)
    ): ValidationResult {
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = victimCell,
            givens = IntArray(size * size),
            clues = clues,
            objects = objects,
            walkable = walkableCellsOf(objects.toList()).toSet()
        )
        solver.nodeLimit = nodeLimit
        val solutions = solver.findSolutions(2)
        if (solver.aborted) return ValidationResult.ABORTED
        return when {
            solutions.isEmpty() -> ValidationResult.CONTRADICTORY
            solutions.size > 1 -> ValidationResult.MULTIPLE
            MurdokuRules.culprit(solutions[0], size, regions, victimCell) < 0 -> ValidationResult.MULTIPLE
            else -> ValidationResult.UNIQUE
        }
    }

    /** true, wenn das Clue-Set eindeutig lösbar ist mit eindeutigem Täter. */
    fun isUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>
    ): Boolean = validate(size, regions, victimCell, objects, clues) == ValidationResult.UNIQUE
}
