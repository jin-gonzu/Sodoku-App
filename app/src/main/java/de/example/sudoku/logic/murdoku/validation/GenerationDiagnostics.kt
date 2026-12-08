package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.logic.murdoku.solver.HumanSolveResult

/**
 * Grund, warum ein Generierungsversuch verworfen wurde (Konzept §11.4, §16.14).
 * BUDGET_EXCEEDED entfällt mit Issue #27: Das Zeitbudget kürzt nur die Anzahl der
 * Versuche, ein begonnener Versuch wird nie mehr wegen der Uhr verworfen.
 * NO_CULPRIT seit Issue #29: eindeutige Lösung, aber kein eindeutiger Täter.
 */
enum class AttemptRejectReason {
    PLACE_SOLUTION_FAILED,
    NO_CANDIDATES,
    NOT_UNIQUE,
    NO_CULPRIT,
    CONSTRAINTS_UNSATISFIABLE,
    NOT_HUMAN_SOLVABLE,
    /** Zu viele Verdächtige sind direkt aus dem Start-Clue platzierbar (Anker). */
    TOO_MANY_ANCHORS,
    /** Easy-Pfad: Das Opfer wird nicht erst zuletzt platziert. */
    VICTIM_NOT_LAST,
    /** Family-Cap nicht reparierbar – der Versuch verstößt gegen die Vielfhaltsregel. */
    FAMILY_CAP
}

/** Diagnose eines Generierungsversuchs. */
data class AttemptDiagnostics(
    val attempt: Int,
    val accepted: Boolean,
    val validation: ValidationResult? = null,
    val humanResult: HumanSolveResult? = null,
    val rejectReason: AttemptRejectReason? = null,
    val elapsedMs: Long,
    /** Technik-Rang des Lösungswegs bei akzeptierten Versuchen (sonst 0). */
    val maxRank: Int = 0
)

/** Gesamte Diagnose einer Generierung (Konzept §11.4 Performance-Messungen). */
data class GenerationDiagnostics(
    val attempts: List<AttemptDiagnostics>,
    val totalElapsedMs: Long,
    val acceptedAttempt: Int
) {
    val rejectedCount: Int get() = attempts.count { !it.accepted }
}
