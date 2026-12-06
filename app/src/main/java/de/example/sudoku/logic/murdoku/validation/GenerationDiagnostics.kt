package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.logic.murdoku.solver.HumanSolveResult

/** Grund, warum ein Generierungsversuch verworfen wurde (Konzept §11.4, §16.14). */
enum class AttemptRejectReason {
    PLACE_SOLUTION_FAILED,
    NO_CANDIDATES,
    NOT_UNIQUE,
    CONSTRAINTS_UNSATISFIABLE,
    NOT_HUMAN_SOLVABLE,
    BUDGET_EXCEEDED
}

/** Diagnose eines einzelnen Generierungsversuchs. */
data class AttemptDiagnostics(
    val attempt: Int,
    val accepted: Boolean,
    val validation: ValidationResult? = null,
    val humanResult: HumanSolveResult? = null,
    val rejectReason: AttemptRejectReason? = null,
    val elapsedMs: Long
)

/** Gesamte Diagnose einer Generierung (Konzept §11.4 Performance-Messungen). */
data class GenerationDiagnostics(
    val attempts: List<AttemptDiagnostics>,
    val totalElapsedMs: Long,
    val acceptedAttempt: Int
) {
    val rejectedCount: Int get() = attempts.count { !it.accepted }
}
