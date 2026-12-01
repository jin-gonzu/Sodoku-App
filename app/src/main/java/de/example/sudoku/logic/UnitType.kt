package de.example.sudoku.logic

/**
 * Typ einer Sudoku-Einheit. Wird von der Hint Engine verwendet, um
 * Zeilen, Spalten, Blöcke und (bei Killer-Sudoku) Käfige einheitlich
 * zu referenzieren. CELL wird für Techniken verwendet, die sich auf
 * einzelne Felder statt auf Einheiten beziehen.
 */
enum class UnitType {
    ROW,
    COLUMN,
    BOX,
    CAGE,
    CELL
}
