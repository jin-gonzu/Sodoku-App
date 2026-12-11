package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuInstances
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsInRegion
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.personLabel

/**
 * Relationale Clues: hängen von der Zelle des Verdächtigen UND der Bezugsperson
 * (oder des Opfers) ab. Ist die Bezugsperson unplatziert, sind sie weder erfüllt
 * noch definitiv verletzt; [CluePredicate.candidateCells] bleibt dann offen.
 */
internal object RelationalCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    interface RelationalPredicate : CluePredicate {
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

        fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
        fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
    }

    interface PersonPredicate : RelationalPredicate {
        /** Zelle der Bezugsperson ([MurdokuClue.other]), -1 = unplatziert. */
        fun otherCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.other)

        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val o = otherCell(clue, ctx)
            return o >= 0 && holdsWith(clue, ctx, cell, o)
        }

        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val o = otherCell(clue, ctx)
            return o >= 0 && violatedWith(clue, ctx, cell, o)
        }

        /** Bezugsperson unplatziert: der Clue schränkt nichts ein (keine Trial-Schleife nötig). */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (otherCell(clue, ctx) < 0) ClueSemantics.openCells(clue, ctx) else super.candidateCells(clue, ctx)

        fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean
        fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean
    }

    object SameAreaAs : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            ctx.regions[cell] == ctx.regions[other]
        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            ctx.regions[cell] != ctx.regions[other]
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_same_area,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }

    object DiffAreaFrom : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            ctx.regions[cell] != ctx.regions[other]
        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            ctx.regions[cell] == ctx.regions[other]
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_diff_area,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }

    object NextTo : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.beside(cell, other, ctx.width, ctx.regions)
        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            !MurdokuGeometry.beside(cell, other, ctx.width, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_next_to,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }

    object AloneInAreaWith : RelationalPredicate {
        override fun holdsAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val o = ctx.cellOf(clue.other)
            return o >= 0 && ctx.regions[cell] == ctx.regions[o] &&
                personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).size == 2
        }

        override fun violatedAt(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val o = ctx.cellOf(clue.other)
            return (o >= 0 && ctx.regions[cell] != ctx.regions[o]) ||
                personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).size > 2
        }

        /** Bezugsperson unplatziert: nur Gebiete mit höchstens 2 Personen kommen infrage. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (ctx.cellOf(clue.other) < 0) {
                ClueSemantics.openCells(clue, ctx).filterTo(HashSet()) { cell ->
                    personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).size <= 2
                }
            } else {
                super.candidateCells(clue, ctx)
            }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_alone_in_area_with,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }

    /** Opfer-relative Clues gegen die effektive Opferzelle ([EvalContext.vc]). */
    interface VictimRelPredicate : RelationalPredicate {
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

    object NextToVictim : VictimRelPredicate {
        override fun holdsVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.beside(cell, ctx.vc, ctx.width, ctx.regions)
        override fun violatedVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !MurdokuGeometry.beside(cell, ctx.vc, ctx.width, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_next_to_victim, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object NotNextToVictim : VictimRelPredicate {
        override fun holdsVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !MurdokuGeometry.beside(cell, ctx.vc, ctx.width, ctx.regions)
        override fun violatedVictimKnown(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            MurdokuGeometry.beside(cell, ctx.vc, ctx.width, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_next_to_victim, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /** Himmelsrichtungen: strikt nördlich/südlich/östlich/westlich der Bezugsperson. */
    interface DirectionPredicate : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean =
            holdsDirection(clue, ctx, cell, other)

        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean =
            violatedDirection(clue, ctx, cell, other)

        fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean
        fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean
        val templateRes: Int
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            templateRes,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }

    object NorthOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) < MurdokuGeometry.rowOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) >= MurdokuGeometry.rowOf(other, ctx.width)
        override val templateRes = R.string.murdoku_clue_north_of
    }

    object SouthOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) > MurdokuGeometry.rowOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) <= MurdokuGeometry.rowOf(other, ctx.width)
        override val templateRes = R.string.murdoku_clue_south_of
    }

    object EastOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) > MurdokuGeometry.colOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) <= MurdokuGeometry.colOf(other, ctx.width)
        override val templateRes = R.string.murdoku_clue_east_of
    }

    object WestOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) < MurdokuGeometry.colOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) >= MurdokuGeometry.colOf(other, ctx.width)
        override val templateRes = R.string.murdoku_clue_west_of
    }

    object NeOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) < MurdokuGeometry.rowOf(other, ctx.width) &&
                MurdokuGeometry.colOf(cell, ctx.width) > MurdokuGeometry.colOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) = !holdsDirection(clue, ctx, cell, other)
        override val templateRes = R.string.murdoku_clue_ne_of
    }

    object SeOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) > MurdokuGeometry.rowOf(other, ctx.width) &&
                MurdokuGeometry.colOf(cell, ctx.width) > MurdokuGeometry.colOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) = !holdsDirection(clue, ctx, cell, other)
        override val templateRes = R.string.murdoku_clue_se_of
    }

    object SwOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) > MurdokuGeometry.rowOf(other, ctx.width) &&
                MurdokuGeometry.colOf(cell, ctx.width) < MurdokuGeometry.colOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) = !holdsDirection(clue, ctx, cell, other)
        override val templateRes = R.string.murdoku_clue_sw_of
    }

    object NwOf : DirectionPredicate {
        override fun holdsDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) < MurdokuGeometry.rowOf(other, ctx.width) &&
                MurdokuGeometry.colOf(cell, ctx.width) < MurdokuGeometry.colOf(other, ctx.width)
        override fun violatedDirection(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) = !holdsDirection(clue, ctx, cell, other)
        override val templateRes = R.string.murdoku_clue_nw_of
    }

    object ExactRowOffset : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) - MurdokuGeometry.rowOf(other, ctx.width) == clue.value
        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.rowOf(cell, ctx.width) - MurdokuGeometry.rowOf(other, ctx.width) != clue.value
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val o = personLabel(clue.other, ctx.victimPerson)
            return if (clue.value >= 0) {
                ClueDisplay(R.string.murdoku_clue_exact_rows_south, listOf(s, clue.value, o))
            } else {
                ClueDisplay(R.string.murdoku_clue_exact_rows_north, listOf(s, -clue.value, o))
            }
        }
    }

    object ExactColOffset : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) - MurdokuGeometry.colOf(other, ctx.width) == clue.value
        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int) =
            MurdokuGeometry.colOf(cell, ctx.width) - MurdokuGeometry.colOf(other, ctx.width) != clue.value
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val o = personLabel(clue.other, ctx.victimPerson)
            return if (clue.value >= 0) {
                ClueDisplay(R.string.murdoku_clue_exact_cols_east, listOf(s, clue.value, o))
            } else {
                ClueDisplay(R.string.murdoku_clue_exact_cols_west, listOf(s, -clue.value, o))
            }
        }
    }

    object SameDiagonal : PersonPredicate {
        override fun holdsWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean {
            val dr = MurdokuGeometry.rowOf(cell, ctx.width) - MurdokuGeometry.rowOf(other, ctx.width)
            val dc = MurdokuGeometry.colOf(cell, ctx.width) - MurdokuGeometry.colOf(other, ctx.width)
            return dr != 0 && dr * dr == dc * dc
        }

        override fun violatedWith(clue: MurdokuClue, ctx: EvalContext, cell: Int, other: Int): Boolean {
            val dr = MurdokuGeometry.rowOf(cell, ctx.width) - MurdokuGeometry.rowOf(other, ctx.width)
            val dc = MurdokuGeometry.colOf(cell, ctx.width) - MurdokuGeometry.colOf(other, ctx.width)
            return !(dr != 0 && dr * dr == dc * dc)
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_same_diagonal,
            listOf(personLabel(clue.suspect, ctx.victimPerson), personLabel(clue.other, ctx.victimPerson))
        )
    }

    /** „neben demselben <Objekt> wie <Person>“ – Instanz-Identität (Issue #60). */
    object NextToSameObjectAs : CluePredicate {
        /**
         * Mate-Filter (Referenz: ObjectMate / mates()): „irgendein anderer Verdächtiger“
         * ([MurdokuClue.other] = 0, [MurdokuClue.other2] = 0), namentliche Person
         * ([MurdokuClue.other] ≠ 0, überschreibt das Merkmal) oder Merkmal
         * ([MurdokuClue.other2] = Merkmal-ID, [MurdokuClue.value2] = Wert).
         * Der Mate ist nie das Opfer (Referenz: mates() filtert puzzle.suspects).
         * [MurdokuClue.value3]: 0 = ohne Richtung, sonst Himmelsrichtung 0..7 + 1 –
         * der Mate steht dann in dieser Richtung vom Subjekt (Referenz: dir).
         */
        private fun mateOk(clue: MurdokuClue, ctx: EvalContext, p: Int): Boolean = when {
            clue.other != 0 -> p == clue.other
            clue.other2 != 0 -> MurdokuTraits.matches(ctx.traitsOf(p), clue.other2, clue.value2)
            else -> true
        }

        private fun dirOk(clue: MurdokuClue, ctx: EvalContext, mateCell: Int, cell: Int): Boolean =
            // Lokale Konvention: inDirection8(dir, from, to) = „to ist in Richtung dir
            // von from“ – der MATE muss in Richtung des SUBJEKTS stehen (Referenz:
            // inDirection8(dir, rc(mc), subjRc) = „Mate war nördlich von ihm“).
            clue.value3 <= 0 || ObjectCluePredicates.inDirection8(clue.value3 - 1, cell, mateCell, ctx.width)

        /** Instanz-IDs des Clue-Typs, neben denen [cell] steht. */
        private fun instancesBesideOf(cell: Int, clue: MurdokuClue, ctx: EvalContext): Set<Int> {
            val instances = MurdokuInstances.instancesOf(ctx.objects, ctx.width, ctx.height, ctx.regions, ctx.ground)
            return MurdokuInstances.instancesBeside(cell, ctx.objects, instances, ctx.width, ctx.regions, clue.value, ctx.ground)
        }

        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            // Referenz: Mate ist nie das Opfer – ein Opfer-Mate kann den Clue nie erfüllen.
            if (clue.other != 0 && clue.other == ctx.victimPerson) return false
            val cell = ctx.cellOf(clue.suspect)
            if (!ctx.objectsPresent || cell < 0) return false
            val mine = instancesBesideOf(cell, clue, ctx)
            if (mine.isEmpty()) return false
            val mates = (1..ctx.size).filter { p ->
                p != clue.suspect && p != ctx.victimPerson &&
                    ctx.cellOf(p) >= 0 && mateOk(clue, ctx, p)
            }
            return mates.any { p ->
                val mc = ctx.cellOf(p)
                instancesBesideOf(mc, clue, ctx).any { it in mine } && dirOk(clue, ctx, mc, cell)
            }
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            if (clue.other != 0 && clue.other == ctx.victimPerson) return false
            val cell = ctx.cellOf(clue.suspect)
            if (!ctx.objectsPresent || cell < 0) return false
            val mine = instancesBesideOf(cell, clue, ctx)
            if (mine.isEmpty()) return true
            // Namentlicher Mate platziert, aber keine gemeinsame Instanz (in Richtung):
            if (clue.other != 0 && ctx.cellOf(clue.other) >= 0) {
                val mc = ctx.cellOf(clue.other)
                return !instancesBesideOf(mc, clue, ctx).any { it in mine } || !dirOk(clue, ctx, mc, cell)
            }
            // „jemand/merkmal“: erst verletzt, wenn JEDE mögliche Mate-Person platziert
            // ist und keine passt (Referenz: kein violatedBy – Soundness wie AloneWith).
            val candidates = (1..ctx.size).filter { p ->
                p != clue.suspect && p != ctx.victimPerson && mateOk(clue, ctx, p)
            }
            if (candidates.isEmpty()) return clue.other2 != 0 // Merkmal trägt niemand
            return candidates.all { p -> ctx.cellOf(p) >= 0 } &&
                candidates.none { p ->
                    val mc = ctx.cellOf(p)
                    instancesBesideOf(mc, clue, ctx).any { it in mine } && dirOk(clue, ctx, mc, cell)
                }
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val objName = ctx.objectNameOf(clue.value)
            val mateLabel: Any = when {
                clue.other != 0 -> personLabel(clue.other, ctx.victimPerson)
                clue.other2 != 0 -> ClueResArg(R.string.murdoku_mate_attr, listOf(ClueResArg(MurdokuTraits.dativPhraseRes(clue.other2, clue.value2))))
                else -> ClueResArg(R.string.murdoku_mate_any)
            }
            return if (clue.value3 > 0) {
                ClueDisplay(
                    R.string.murdoku_clue_next_to_same_object_dir,
                    listOf(s, objName, mateLabel, ClueResArg(ObjectCluePredicates.dirNameRes(clue.value3 - 1)))
                )
            } else {
                ClueDisplay(R.string.murdoku_clue_next_to_same_object, listOf(s, objName, mateLabel))
            }
        }
    }
}
