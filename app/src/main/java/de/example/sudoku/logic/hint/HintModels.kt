package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType

/**
 * Öffentliches Datenmodell der Hint Engine. Enthält keinerlei UI-Abhängigkeiten.
 *
 * Zellen werden nach außen als (row, column) modelliert (0-basiert). Über
 * [Cell.index] ist die flache 0..80-Darstellung erreichbar, die im Rest der
 * App verwendet wird.
 */
data class Cell(val row: Int, val column: Int) {
    /** Flacher Index 0..80 (Zeile * 9 + Spalte). */
    val index: Int get() = row * 9 + column

    companion object {
        fun of(index: Int): Cell = Cell(index / 9, index % 9)
    }
}

data class Placement(val cell: Cell, val value: Int)

data class Elimination(val cell: Cell, val candidate: Int)

/** Referenz auf eine Sudoku-Einheit (Zeile/Spalte/Box/Käfig). Index 0-basiert. */
data class UnitRef(val type: UnitType, val index: Int) {
    val label: String
        get() = when (type) {
            UnitType.ROW -> "Zeile ${index + 1}"
            UnitType.COLUMN -> "Spalte ${index + 1}"
            UnitType.BOX -> "Block ${index / 3 + 1}/${index % 3 + 1}"
            UnitType.CAGE -> "Käfig ${index + 1}"
            UnitType.CELL -> "Feld"
        }
}

/**
 * Eine Strategie (= logische Technik). Die difficulty entspricht der
 * didaktischen Stufe: kleinere Werte sind einfachere, bevorzugte Techniken.
 */
enum class Technique(val difficulty: Int) {
    MISTAKE(0),
    WRONG_NOTE(0),
    NAKED_SINGLE(1),
    HIDDEN_SINGLE(2),
    NAKED_PAIR(3),
    POINTING_PAIR_TRIPLE(4),
    BOX_LINE_REDUCTION(5),
    HIDDEN_PAIR(6),
    NAKED_TRIPLE(7),
    HIDDEN_TRIPLE(8),
    X_WING(9),
    NAKED_QUAD(10),
    HIDDEN_QUAD(11),
    SWORDFISH(12),
    XY_WING(13)
}

/** Einzelner, für sich erklärbarer Beweisschritt eines Hinweises. */
data class HintStep(
    val description: String,
    val highlightedCells: List<Cell>,
    val highlightedCandidates: List<Int>,
    val action: HintAction
)

enum class HintAction { HIGHLIGHT, ELIMINATE, PLACE }

/**
 * Vier Hinweisstufen, alle zum selben logischen Schritt:
 * 1 Orientierung, 2 Strategie, 3 logischer Schluss, 4 vollständige Lösung.
 */
data class HintExplanation(
    val orientation: String,
    val strategy: String,
    val reasoning: String,
    val solution: String,
    val steps: List<HintStep> = emptyList()
)

/**
 * Einheitliches Ergebnis einer Strategie. Struktur vor Text: die Felder
 * (affectedCells, evidenceCells, placements, eliminations, patternCells,
 * numbers, unit, extraUnit) beschreiben den logischen Schritt vollständig,
 * der [HintPresenter] erzeugt daraus die vier Erklärstufen.
 */
data class SudokuHint(
    val technique: Technique,
    val difficulty: Int,
    /** Zellen, die eine Zahl erhalten oder Kandidaten verlieren. */
    val affectedCells: List<Cell>,
    /** Zellen, die den Schritt logisch beweisen (Muster-Zellen, Peers, Einheit). */
    val evidenceCells: List<Cell>,
    val placements: List<Placement>,
    val eliminations: List<Elimination>,
    /** Haupt-Einheit des Musters (Zeile/Spalte/Box/Käfig). */
    val unit: UnitRef? = null,
    /** Sekundäre Einheit (z. B. Zeile bei Pointing Pair in Box, Box bei Box-Line). */
    val extraUnit: UnitRef? = null,
    /** Zellen des Musters selbst (Paar-/Drilling-/X-Wing-Zellen). */
    val patternCells: List<Cell> = emptyList(),
    /** Relevante Ziffern des Musters. */
    val numbers: List<Int> = emptyList(),
    val explanation: HintExplanation? = null
) {
    fun withExplanation(e: HintExplanation): SudokuHint = copy(explanation = e)
}

/** Hervorhebungs-Informationen einer Hinweisstufe für die UI (rein datengetrieben). */
data class HintHighlight(
    val targetCells: Set<Int>,
    val affectedCells: Set<Int>,
    val evidenceCells: Set<Int>,
    val regionCells: Set<Int>,
    val highlightedDigits: Set<Int>,
    /** Flacher Zellindex -> gestrichene Kandidaten (rot markierbar). */
    val eliminations: Map<Int, Set<Int>>
) {
    companion object {
        val EMPTY = HintHighlight(emptySet(), emptySet(), emptySet(), emptySet(), emptySet(), emptyMap())
    }
}

/** Eine der vier Hinweisstufen mit Text und zugehöriger Hervorhebung. */
data class HintLevel(
    val level: Int,
    val text: String,
    val highlight: HintHighlight
)

/** Vollständige aufbereitete Präsentation eines logischen Schritts. */
data class HintPresentation(
    val hint: SudokuHint,
    val levels: List<HintLevel>
) {
    fun level(n: Int): HintLevel = levels[n.coerceIn(1, levels.size) - 1]
}
