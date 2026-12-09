package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsInRegion
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsNextToObjectType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.nextToObjectType
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel

/**
 * Mengen-Clues: hängen NICHT von der eigenen Zelle des Verdächtigen ab und
 * können schon bei Teilbelegung definitiv verletzt sein (z. B. zählt eine
 * andere Person neben dem Objekt-Typ „einzige Person“-Clues weg).
 */
internal object SetCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    /** ALONE_IN_AREA: der Verdächtige ist die einzige Person in seinem Gebiet. */
    object AloneInArea : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return personsInRegion(ctx.values, ctx.regions, ctx.regions[cell])
                .count { it != clue.suspect } == 0
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).any { it != clue.suspect }
        }

        /** Mengen-Semantik: nur Gebiete ohne weitere Person kommen infrage. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            ClueSemantics.openCells(clue, ctx).filterTo(HashSet()) { cell ->
                personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).none { it != clue.suspect }
            }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_alone_in_area, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    /**
     * NOT_ALONE (Referenz: NotAloneClue) – mindestens eine weitere Person (Opfer
     * eingerechnet, Referenz allIds) teilt das Gebiet des Verdächtigen.
     */
    object NotAlone : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).any { it != clue.suspect }
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            // Definitiv verletzt, wenn alle Personen platziert sind und niemand
            // sonst das Gebiet teilt.
            val allPlaced = (1..ctx.size).all { p -> ctx.cellOf(p) >= 0 }
            return allPlaced &&
                personsInRegion(ctx.values, ctx.regions, ctx.regions[cell]).none { it != clue.suspect }
        }

        /**
         * Keine Kandidaten-Einschränkung: notAlone hängt von OTHERS ab (Referenz:
         * Clue-Basis liefert für Sozial-Clues null – „candidates depend on other
         * people“). Eine Einschränkung auf bereits besetzte Gebiete wäre unsound,
         * weil die Mitbewohner noch platziert werden müssen.
         */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            ClueSemantics.openCells(clue, ctx)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_alone, listOf(personLabel(clue.suspect, ctx.victimPerson))
        )
    }

    object CountInArea : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val count = personsInRegion(ctx.values, ctx.regions, clue.other).size
            return count >= clue.value && (clue.value2 < 0 || count <= clue.value2)
        }

        /** Mengen-Clue: schon bei Teilbelegung definitiv verletzt, unabhängig vom Verdächtigen. */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val count = personsInRegion(ctx.values, ctx.regions, clue.other).size
            val unplaced = ctx.size - ctx.values.count { it != 0 }
            return (clue.value2 >= 0 && count > clue.value2) || (count + unplaced < clue.value)
        }

        /** Mengen-Clue: hängt nicht von der Zelle des Verdächtigen ab. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (violated(clue, ctx)) emptySet() else ClueSemantics.openCells(clue, ctx)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (clue.value2 >= 0 && clue.value2 == clue.value) {
                ClueDisplay(R.string.murdoku_clue_count_in_area_exact, listOf(s, ctx.areaNameOf(clue.other), clue.value))
            } else {
                ClueDisplay(R.string.murdoku_clue_count_in_area_at_least, listOf(s, ctx.areaNameOf(clue.other), clue.value))
            }
        }
    }

    object CountObjectInArea : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean =
            ctx.objectsPresent &&
                (0 until ctx.values.size)
                    .count { ctx.regions[it] == clue.other && ctx.objects[it] == clue.value } >= clue.value2.coerceAtLeast(1)

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean =
            ctx.objectsPresent &&
                (0 until ctx.values.size)
                    .count { ctx.regions[it] == clue.other && ctx.objects[it] == clue.value } < clue.value2.coerceAtLeast(1)

        /** Mengen-Clue: hängt nicht von der Zelle des Verdächtigen ab. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (violated(clue, ctx)) emptySet() else ClueSemantics.openCells(clue, ctx)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_count_object_in_area,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.areaNameOf(clue.other), ctx.objectNameOf(clue.value))
        )
    }

    /** ALONE_NEXT_TO_OBJECT_TYPE: einzige Person neben dem Objekt-Typ (optional zweiter Typ). */
    object AloneNextToObjectType : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            if (!ctx.objectsPresent) return false
            return nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects) &&
                personsNextToObjectType(ctx.values, ctx.objects, clue, ctx.size, ctx.regions)
                    .count { it != clue.suspect } == 0
        }

        /**
         * Sobald eine ANDERE Person neben dem Objekt-Typ steht, ist der Clue definitiv
         * verletzt (egal, ob der Verdächtige schon steht); steht der Verdächtige selbst
         * nicht daneben, ebenfalls.
         */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            if (!ctx.objectsPresent) return false
            if (personsNextToObjectType(ctx.values, ctx.objects, clue, ctx.size, ctx.regions)
                    .any { it != clue.suspect }) return true
            val cell = suspectCell(clue, ctx)
            return cell >= 0 && !nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects)
        }

        /** Mengen-Semantik: keine Zelle, wenn schon eine andere Person daneben steht;
         *  sonst nur Zellen neben dem Objekt-Typ. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> {
            if (!ctx.objectsPresent) return ClueSemantics.openCells(clue, ctx)
            if (personsNextToObjectType(ctx.values, ctx.objects, clue, ctx.size, ctx.regions)
                    .any { it != clue.suspect }) return emptySet()
            return ClueSemantics.openCells(clue, ctx).filterTo(HashSet()) { cell ->
                nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects)
            }
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (clue.value != 0) {
                ClueDisplay(
                    R.string.murdoku_clue_alone_next_to_object_type,
                    listOf(s, ctx.objectNameOf(clue.other), ctx.objectNameOf(clue.value))
                )
            } else {
                ClueDisplay(R.string.murdoku_clue_alone_next_to_object_type_one, listOf(s, ctx.objectNameOf(clue.other)))
            }
        }
    }

    /** ANY_OF: Disjunktion – erfüllt, wenn eine Alternative erfüllt, verletzt, wenn alle verletzt. */
    object AnyOf : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean =
            clue.alternatives.isNotEmpty() && clue.alternatives.any { CluePredicates.of(it.type).holds(it, ctx) }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean =
            clue.alternatives.isNotEmpty() && clue.alternatives.all { CluePredicates.of(it.type).violated(it, ctx) }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay = ClueDisplay(
            alternatives = clue.alternatives.map { alt -> CluePredicates.of(alt.type).display(alt, ctx) }
        )
    }
}
