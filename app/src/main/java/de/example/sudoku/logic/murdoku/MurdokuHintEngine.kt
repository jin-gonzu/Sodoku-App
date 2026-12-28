package de.example.sudoku.logic.murdoku

import de.example.sudoku.logic.murdoku.solver.DeductionEngine
import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Ein erklärender Hinweis-Schritt. Die Auswertung benutzt ausschließlich dieselbe
 * zentrale Deduction Engine ([DeductionEngine]) wie Human Solver und Generator –
 * das Hint-System hat keine eigene Logik (Konzept §8).
 */
data class MurdokuHint(
    val kind: Kind,
    val person: Int,
    /** Zielzelle bei [Kind.PLACE]. */
    val cell: Int = -1,
    /** Zellen, die ein Hinweis ausschließt (bei [Kind.ELIMINATE] alle direkt ausgeschlossenen). */
    val eliminatedCells: List<Int> = emptyList(),
    /** Der zugrunde liegende Clue (bei [Kind.ELIMINATE] und [Kind.CONTRADICTION]). */
    val clue: MurdokuClue? = null
) {
    enum class Kind { PLACE, ELIMINATE, CONTRADICTION }
}

/**
 * Findet den nächsten sinnvollen logischen Schritt aus der aktuellen Teilbelegung.
 * Delegiert an die [DeductionEngine]; der zurückgegebene [DeductionStep] enthält
 * zusätzlich Begründung, Regel-ID, referenzierte Clues und Schwierigkeitsgewicht
 * (Konzept §8.1, Stufe 5 – als vollständiger Deduction Step verfügbar).
 *
 * Abbildung auf das Hint-Modell:
 *  1. Widerspruch (eine unplatzierte Person hat kein Kandidatenfeld mehr),
 *  2. Platzierung (genau ein Kandidatenfeld übrig),
 *  3. Ausschluss (ein Feld ist durch einen Clue definitiv ausgeschlossen).
 */
internal object MurdokuHintEngine {

    private val engine = DeductionEngine()

    /**
     * Nächster Deduction Step im aktuellen Spielzustand – derselbe logische Zustand,
     * den auch der Human Solver verwendet (Konzept §8.2). Liefert null, wenn kein
     * Brett-Schritt (PLACE/ELIMINATE/CONTRADICTION) möglich ist.
     */
    fun nextDeductionStep(
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        marks: List<Int> = emptyList(),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
        ground: IntArray = IntArray(0)
    ): DeductionStep? {
        if (values.size != width * height) return null
        val state = engine.initialState(size, regions, victimCell, givens, clues, objects, walkable, values, marks, victimPerson, attributes, features, width, height, ground)
        var current = state
        var step = engine.nextStep(current, 0)
        // CULPRIT_IDENTIFIED ist kein Brett-Hinweis – überspringen
        while (step != null && step.kind == DeductionKind.CULPRIT_IDENTIFIED) {
            current = engine.apply(current, step)
            step = engine.nextStep(current, 1)
        }
        return step
    }

    /**
     * Nächster Hinweis in der Stufe [stage] (1..5, Konzept §8.1) – derselbe
     * Deduction Step wie [nextDeductionStep], nur gestuft aufbereitet.
     */
    fun nextStagedHint(
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        marks: List<Int> = emptyList(),
        victimPerson: Int = 0,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
        width: Int = size,
        height: Int = size,
        stage: Int,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
        ground: IntArray = IntArray(0)
    ): StagedHint? {
        val step = nextDeductionStep(values, size, regions, victimCell, givens, clues, objects, walkable, marks, victimPerson, attributes, features, width, height, ground)
            ?: return null
        return StagedHintBuilder.build(step, stage)
    }

    fun nextHint(
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        givens: IntArray,
        clues: List<MurdokuClue>,
        objects: IntArray = IntArray(0),
        walkable: Set<Int> = emptySet(),
        marks: List<Int> = emptyList(),
        victimPerson: Int = 0,
        width: Int = size,
        height: Int = size,
        /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
        ground: IntArray = IntArray(0)
    ): MurdokuHint? {
        val step = nextDeductionStep(values, size, regions, victimCell, givens, clues, objects, walkable, marks, victimPerson, width = width, height = height, ground = ground)
            ?: return null
        return when (step.kind) {
            DeductionKind.PLACE -> MurdokuHint(
                kind = MurdokuHint.Kind.PLACE,
                person = step.affectedPerson,
                cell = step.remainingCells.first()
            )
            DeductionKind.ELIMINATE -> MurdokuHint(
                kind = MurdokuHint.Kind.ELIMINATE,
                person = step.affectedPerson,
                cell = step.eliminatedCells.minOrNull() ?: -1,
                eliminatedCells = step.eliminatedCells.toList(),
                clue = step.referencedClues.firstOrNull()?.let { clues.getOrNull(it) }
            )
            DeductionKind.CONTRADICTION -> MurdokuHint(
                kind = MurdokuHint.Kind.CONTRADICTION,
                person = step.affectedPerson,
                clue = clues.firstOrNull { it.suspect == step.affectedPerson }
            )
            DeductionKind.CULPRIT_IDENTIFIED -> null
        }
    }
}
