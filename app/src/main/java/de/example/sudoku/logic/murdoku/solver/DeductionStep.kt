package de.example.sudoku.logic.murdoku.solver

/**
 * Art eines Deduction Steps (Konzept §3.3 – die drei Vorgänge dürfen nicht
 * verwechselt werden):
 *  - [ELIMINATE]: Kandidatenzellen werden ausgeschlossen.
 *  - [PLACE]: eine Position wird endgültig bestimmt.
 *  - [CULPRIT_IDENTIFIED]: der Täter steht eindeutig fest.
 *  - [CONTRADICTION]: ein Zustand ist widersprüchlich (keine Kandidaten mehr).
 */
enum class DeductionKind { ELIMINATE, PLACE, CULPRIT_IDENTIFIED, CONTRADICTION }

/**
 * Ein einzelner, vollständig begründeter logischer Schritt (Konzept §3.3).
 *
 * [referencedClues] sind Clue-IDs – aktuell der Index des Clues in der
 * Clue-Liste des Levels (ClueId = Index, damit bestehende Level-IDs stabil bleiben).
 * [stepIndex] referenziert den Vorzustand: Schritt i baut auf Schritt i-1 auf,
 * die Kette steps[0..stepIndex-1] ist der bisherige Lösungsweg.
 */
internal data class DeductionStep(
    val ruleId: String,
    val kind: DeductionKind,
    val affectedPerson: Int,
    val eliminatedCells: Set<Int>,
    val remainingCells: Set<Int>,
    val referencedClues: List<Int>,
    val explanation: String,
    val difficultyWeight: Int,
    val stepIndex: Int
)
