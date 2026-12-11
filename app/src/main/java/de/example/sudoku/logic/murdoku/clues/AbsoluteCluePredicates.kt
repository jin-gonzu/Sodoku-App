package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsInRegion
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel

/**
 * Absolute Clues: hängen nur von der eigenen Zelle des Verdächtigen ab.
 * Ihre [CluePredicate.candidateCells] filtern statisch (Standard-Implementierung).
 */
internal object AbsoluteCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    interface AbsolutePredicate : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return holdsAt(clue, ctx, cell)
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return violatedAt(clue, ctx, cell)
        }

        /** Referenz: UnaryClue.definiteCells = candidateCells (statisch berechenbar). */
        override fun fixedCandidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int>? =
            candidateCells(clue, ctx)

        /** Semantik am konkreten (platzierten) Ort des Verdächtigen. */
        fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
        fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
    }

    object InRow : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) == clue.value
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) != clue.value
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_in_row, listOf(personLabel(clue.suspect, ctx.victimPerson), clue.value + 1)
        )
    }

    object InCol : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) == clue.value
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) != clue.value
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_in_col, listOf(personLabel(clue.suspect, ctx.victimPerson), clue.value + 1)
        )
    }

    object TopRow : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) == 0
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) != 0
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_top_row, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object BottomRow : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) == ctx.height - 1
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) != ctx.height - 1
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_bottom_row, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object FirstCol : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) == 0
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) != 0
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_first_col, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object LastCol : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) == ctx.width - 1
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) != ctx.width - 1
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_last_col, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object InArea : AbsolutePredicate {
        /**
         * Occupancy (Referenz: InRoomClue.occupancy): [MurdokuClue.value2] = 0 allein /
         * 1 nicht allein im Gebiet (Opfer zählt mit, Referenz allIds), -1 = ohne.
         * Die Occupancy schränkt die Kandidaten nicht ein (Referenz: candidateCells
         * bleiben die Gebiets-Zellen), sie wirkt nur in holds.
         */
        private fun occupancyOk(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            if (clue.value2 < 0) return true
            val others = ClueSemantics.personsInRegion(ctx.values, ctx.regions, ctx.regions[cell])
                .count { it != clue.suspect }
            return if (clue.value2 == 0) others == 0 else others >= 1
        }

        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.regions[cell] == clue.other && occupancyOk(clue, ctx, cell)

        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.regions[cell] != clue.other

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.areaNameOf(clue.other))
            return when (clue.value2) {
                0 -> ClueDisplay(R.string.murdoku_clue_in_area_alone, args)
                1 -> ClueDisplay(R.string.murdoku_clue_in_area_not_alone, args)
                else -> ClueDisplay(R.string.murdoku_clue_in_area, args)
            }
        }
    }

    object NotInArea : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.regions[cell] != clue.other
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.regions[cell] == clue.other
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_in_area,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.areaNameOf(clue.other))
        )
    }

    object Corner : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = MurdokuGeometry.isCorner(cell, ctx.width, ctx.height, ctx.regions)
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !MurdokuGeometry.isCorner(cell, ctx.width, ctx.height, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_corner, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object Edge : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = MurdokuGeometry.isAtWall(cell, ctx.width, ctx.height, ctx.regions)
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !MurdokuGeometry.isAtWall(cell, ctx.width, ctx.height, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_edge, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object NotCorner : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !MurdokuGeometry.isCorner(cell, ctx.width, ctx.height, ctx.regions)
        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int) = MurdokuGeometry.isCorner(cell, ctx.width, ctx.height, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_corner, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Opfer-relative Clues: nur mit bekannter Opferzelle auswertbar (sonst weder erfüllt noch verletzt). */
    interface VictimPredicate : AbsolutePredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean =
            ctx.victimKnown && holdsVictimKnown(clue, ctx, cell)

        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean =
            ctx.victimKnown && violatedVictimKnown(clue, ctx, cell)

        /** Opferzelle unbekannt: der Clue schränkt nichts ein (keine Trial-Schleife nötig). */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (!ctx.victimKnown) ClueSemantics.openCells(clue, ctx) else super.candidateCells(clue, ctx)

        fun holdsVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
        fun violatedVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
    }

    object NotAreaOfVictim : VictimPredicate {
        override fun holdsVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.regions[cell] != ctx.regions[ctx.vc]
        override fun violatedVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.regions[cell] == ctx.regions[ctx.vc]
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_area_victim, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object NotInRowOfVictim : VictimPredicate {
        override fun holdsVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) != MurdokuGeometry.rowOf(ctx.vc, ctx.width)
        override fun violatedVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) == MurdokuGeometry.rowOf(ctx.vc, ctx.width)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_in_row_victim, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object NotInColOfVictim : VictimPredicate {
        override fun holdsVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) != MurdokuGeometry.colOf(ctx.vc, ctx.width)
        override fun violatedVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) == MurdokuGeometry.colOf(ctx.vc, ctx.width)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_in_col_victim, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

}
