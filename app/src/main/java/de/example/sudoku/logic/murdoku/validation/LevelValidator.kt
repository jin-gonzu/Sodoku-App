package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.model.MurdokuBoardFeatures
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
    /** Mehrere Lösungen. */
    MULTIPLE,
    /** Keine Lösung – widersprüchlich. */
    CONTRADICTORY,
    /**
     * Genau eine Lösung, aber kein eindeutiger Täter: 0 oder mindestens 2
     * Verdächtige im Opfer-Gebiet (Issue #29). Keine Mehrdeutigkeit – das
     * Level ist trotzdem ungültig, aber mit eigenem Grund gemeldet.
     */
    NO_CULPRIT,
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
     *
     * Bewegliches Opfer (Issue #57): Ist die Opfer-Person bekannt ([victimPerson]
     * in 1..size), wird sie NICHT mehr per Vorgabe auf [victimCell] fixiert – das
     * Opfer wird wie eine normale Person platziert, opfer-relative Clues gegen die
     * aktuelle Opferzelle ausgewertet, und jede vollständige Belegung muss „genau
     * ein Verdächtiger im Opfer-Raum“ erfüllen. Lösungen mit woanders platziertem
     * Opfer sind damit sichtbar: Mehrdeutigkeiten, die die alte Fixierung
     * verdeckte, werden als MULTIPLE erkannt.
     * Ohne bekannte Opfer-Person (victimPerson = 0) gilt das alte Fix-Modell über
     * [victimCell] (Spielkontext: das Opfer wurde dort vom Spieler platziert).
     */
    fun validate(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        nodeLimit: Long = nodeLimitFor(size),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3; leer = keine Boden-Objekte). */
        ground: IntArray = IntArray(0)
    ): ValidationResult {
        val givens = IntArray(width * height)
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = victimCell,
            givens = givens,
            clues = clues,
            objects = objects,
            walkable = walkableCellsOf(objects = objects.toList(), ground = ground.toList(), regions = regions.toList()).toSet(),
            victimPerson = victimPerson,
            attributes = attributes,
            features = features,
            width = width,
            height = height,
            ground = ground
        )
        solver.nodeLimit = nodeLimit
        val solutions = solver.findSolutions(2)
        if (solver.aborted) return ValidationResult.ABORTED
        return when {
            solutions.isEmpty() -> ValidationResult.CONTRADICTORY
            solutions.size > 1 -> ValidationResult.MULTIPLE
            // Eindeutige Lösung, aber kein eindeutiger Täter: eigener Grund statt
            // MULTIPLE (Issue #29) – die Diagnose „mehrere Lösungen“ wäre falsch.
            MurdokuRules.culprit(
                solutions[0], size, regions,
                if (victimPerson in 1..size) solutions[0].indexOf(victimPerson) else victimCell,
                victimPerson
            ) < 0 -> ValidationResult.NO_CULPRIT
            else -> ValidationResult.UNIQUE
        }
    }

    /** true, wenn das Clue-Set eindeutig lösbar ist mit eindeutigem Täter. */
    fun isUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray,
        clues: List<MurdokuClue>,
        victimPerson: Int = 0
    ): Boolean = validate(size, regions, victimCell, objects, clues, victimPerson = victimPerson) == ValidationResult.UNIQUE
}
