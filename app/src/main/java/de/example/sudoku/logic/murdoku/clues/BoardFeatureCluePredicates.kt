package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel

/**
 * Brett-Feature-Clues (Referenz: unaryClues NearWindow/NearDoor/Inside/Outside,
 * uniquenessClues UniqueNearWindow/UniqueNearDoor/UniqueInside/UniqueOutside,
 * relationalClues InsideXor). Semantik exakt nach Referenz:
 *  - inside/outside über das Außen-Flag des Zell-Gebiets (Room.outside).
 *  - „einzige Person“ über die Zellmenge; das Opfer zählt mit
 *    (Referenz UniqueInCellsClue.test iteriert solution.entries inkl. Opfer).
 *  - insideXor: Subjekt und Bezugsperson auf verschiedenen Seiten.
 *  - Fehlende Feature-Daten = leere Zellmenge (Referenz: Brett ohne Fenster
 *    macht nearWindow unerfüllbar).
 */
internal object BoardFeatureCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    /** Zellen ohne platzierte Person in der Zellmenge [set] (Opfer eingerechnet). */
    private fun othersInSet(clue: MurdokuClue, ctx: EvalContext, set: Set<Int>): Boolean =
        (0 until ctx.cellCount).any { ctx.values[it] != 0 && ctx.values[it] != clue.suspect && it in set }

    /** „Einzige Person in der Zellmenge“ (Referenz UniqueInCellsClue). */
    abstract class UniqueInCellsPredicate : CluePredicate {
        protected abstract fun cells(ctx: EvalContext): Set<Int>

        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            val set = cells(ctx)
            return cell >= 0 && cell in set && !othersInSet(clue, ctx, set)
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val set = cells(ctx)
            val cell = suspectCell(clue, ctx)
            if (cell >= 0 && cell !in set) return true
            return othersInSet(clue, ctx, set)
        }

        // candidateCells: Standard-Implementierung (Trial-Belegung) deckt die
        // Mengen-Semantik ab – Trial in der Menge ist unproblematisch, solange
        // keine andere Person darin steht, Trial außerhalb ist verletzt.

        /** Referenz: UniqueInCellsClue.forbiddenForOthers = die Zellmenge selbst. */
        override fun forbiddenForOthers(clue: MurdokuClue, ctx: EvalContext): Set<Int>? = cells(ctx)
    }

    abstract class UnaryFeaturePredicate : CluePredicate {
        protected abstract fun holdsAt(cell: Int, ctx: EvalContext): Boolean

        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            return cell >= 0 && holdsAt(cell, ctx)
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            return cell >= 0 && !holdsAt(cell, ctx)
        }
    }

    /** Referenz: inside – „{{subject}} war drinnen“. */
    object Inside : UnaryFeaturePredicate() {
        override fun holdsAt(cell: Int, ctx: EvalContext) = !ctx.isOutside(cell)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_inside, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: outside – „{{subject}} war draußen“. */
    object Outside : UnaryFeaturePredicate() {
        override fun holdsAt(cell: Int, ctx: EvalContext) = ctx.isOutside(cell)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_outside, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: nearWindow – „{{subject}} war neben einem Fenster“. */
    object NearWindow : UnaryFeaturePredicate() {
        override fun holdsAt(cell: Int, ctx: EvalContext) = ctx.features.hasWindow(cell)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_near_window, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: nearDoor – „{{subject}} war neben einer Tür“ (Türen zählen zweiseitig). */
    object NearDoor : UnaryFeaturePredicate() {
        override fun holdsAt(cell: Int, ctx: EvalContext) = ctx.features.hasDoor(cell)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_near_door, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: uniqueInside – „die einzige Person drinnen“. */
    object UniqueInside : UniqueInCellsPredicate() {
        override fun cells(ctx: EvalContext): Set<Int> =
            (0 until ctx.cellCount).filterTo(HashSet()) { !ctx.isOutside(it) }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_unique_inside, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: uniqueOutside – „die einzige Person draußen“. */
    object UniqueOutside : UniqueInCellsPredicate() {
        override fun cells(ctx: EvalContext): Set<Int> =
            (0 until ctx.cellCount).filterTo(HashSet()) { ctx.isOutside(it) }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_unique_outside, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: uniqueNearWindow – „die einzige Person an einem Fenster“. */
    object UniqueNearWindow : UniqueInCellsPredicate() {
        override fun cells(ctx: EvalContext): Set<Int> =
            (0 until ctx.cellCount).filterTo(HashSet()) { ctx.features.hasWindow(it) }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_unique_near_window, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: uniqueNearDoor – „die einzige Person an einer Tür“. */
    object UniqueNearDoor : UniqueInCellsPredicate() {
        override fun cells(ctx: EvalContext): Set<Int> =
            (0 until ctx.cellCount).filterTo(HashSet()) { ctx.features.hasDoor(it) }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_unique_near_door, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Referenz: insideXor – einer drinnen, einer draußen. */
    object InsideXor : RelationalCluePredicates.PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, o: Int): Boolean =
            ctx.isOutside(cell) != ctx.isOutside(o)

        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, o: Int): Boolean =
            ctx.isOutside(cell) == ctx.isOutside(o)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_inside_xor,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }
}
