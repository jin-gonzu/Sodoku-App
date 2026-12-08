package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.besideEveryObjectOfType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.besideObjectOfType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.nextToObjectType
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.personLabel

/**
 * Objekt-Clues: hängen von der eigenen Zelle und den Objekten des Levels ab.
 * Ohne Objekt-Daten ([EvalContext.objectsPresent] = false) sind sie weder
 * erfüllt noch definitiv verletzt.
 */
internal object ObjectCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    interface ObjectPredicate : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return ctx.objectsPresent && holdsObject(clue, ctx, cell)
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return ctx.objectsPresent && violatedObject(clue, ctx, cell)
        }

        /** Ohne Objekt-Daten schränkt der Clue nichts ein (keine Trial-Schleife nötig). */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (!ctx.objectsPresent) ClueSemantics.openCells(clue, ctx) else super.candidateCells(clue, ctx)

        fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
        fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
    }

    /** NEXT_TO_OBJECT – Typ-Semantik wie angezeigt: jedes gleichartige Objekt zählt. */
    object NextToObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            besideObjectOfType(cell, ctx.objects[clue.other], ctx.size, ctx.regions, ctx.objects)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !besideObjectOfType(cell, ctx.objects[clue.other], ctx.size, ctx.regions, ctx.objects)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_next_to_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(ctx.objects.getOrElse(clue.other) { 0 }))
        )
    }

    object NextToObjectType : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (clue.value != 0) {
                ClueDisplay(
                    R.string.murdoku_clue_next_to_object_type,
                    listOf(s, ctx.objectNameOf(clue.other), ctx.objectNameOf(clue.value))
                )
            } else {
                ClueDisplay(R.string.murdoku_clue_next_to_object_type_one, listOf(s, ctx.objectNameOf(clue.other)))
            }
        }
    }

    object OnObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.objects[cell] == clue.other
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.objects[cell] != clue.other
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_on_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    object NotOnObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.objects[cell] != clue.other
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.objects[cell] == clue.other
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_on_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    object AloneOnObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.objects[cell] == clue.other &&
                ClueSemantics.personsOnObjectType(ctx.values, ctx.objects, clue.other)
                    .count { it != clue.suspect } == 0
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.objects[cell] != clue.other ||
                ClueSemantics.personsOnObjectType(ctx.values, ctx.objects, clue.other)
                    .any { it != clue.suspect }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_alone_on_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    object NotNextToObjectType : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            nextToObjectType(cell, clue, ctx.size, ctx.regions, ctx.objects)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (clue.value != 0) {
                ClueDisplay(
                    R.string.murdoku_clue_not_next_to_object_type,
                    listOf(s, ctx.objectNameOf(clue.other), ctx.objectNameOf(clue.value))
                )
            } else {
                ClueDisplay(R.string.murdoku_clue_not_next_to_object_type_one, listOf(s, ctx.objectNameOf(clue.other)))
            }
        }
    }

    /** Anker-Clue (Issue #61): konkretes Objekt mit sichtbarer Koordinate. */
    object NextToObjectAt : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.objects[clue.other] != 0 && MurdokuGeometry.beside(cell, clue.other, ctx.size, ctx.regions)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !MurdokuGeometry.beside(cell, clue.other, ctx.size, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            // Koordinate nur anzeigen, wenn der Objekttyp mehrfach im Level vorkommt.
            val t = ctx.objects.getOrElse(clue.other) { 0 }
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (ctx.objects.count { it == t } > 1) {
                ClueDisplay(
                    R.string.murdoku_clue_next_to_object_at,
                    listOf(s, ctx.objectNameOf(t), clue.other / ctx.size + 1, clue.other % ctx.size + 1)
                )
            } else {
                ClueDisplay(R.string.murdoku_clue_next_to_object, listOf(s, ctx.objectNameOf(t)))
            }
        }
    }

    object NextToEveryObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            besideEveryObjectOfType(cell, clue.other, ctx.size, ctx.regions, ctx.objects)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            (0 until ctx.values.size).any {
                ctx.objects[it] == clue.other && !MurdokuGeometry.beside(cell, it, ctx.size, ctx.regions)
            }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_next_to_every_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }
}
