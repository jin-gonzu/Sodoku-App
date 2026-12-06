package de.example.sudoku.logic.murdoku.solver

/**
 * Einheitliches Regelmodell der Deduction Engine (Konzept §3.2).
 * Eine Regel darf den Zustand nur über [findStep] abfragen und liefert einen
 * vollständig begründeten [DeductionStep] – niemals wird willkürlich eine
 * Position ausgewählt. Regeln sind schrittweise erweiterbar, ohne die Engine
 * umzubauen: einfach in [DeductionEngine.defaultRules] einreihen.
 */
internal interface DeductionRule {
    /** Eindeutige ID der Regel (z. B. "clue_elimination"). */
    val id: String
    /** Menschenlesbare Beschreibung der Regel. */
    val description: String
    /** Schwierigkeitsgewicht: 1 = direkte Regel, höher = fortgeschritten. */
    val difficultyWeight: Int
    /** Findet einen im Zustand [state] anwendbaren Schritt oder null. */
    fun findStep(state: DeductionState, stepIndex: Int): DeductionStep?
}
