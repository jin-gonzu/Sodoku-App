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

    /**
     * SAME_LINE_AS_OBJECT (Referenz: sameLineAsObject) – der Verdächtige steht in
     * derselben Zeile/Spalte wie ein Objekt des Typs [MurdokuClue.other].
     * [MurdokuClue.value]: 1 = Spalte, 2 = Zeile, 3 = Zeile oder Spalte.
     * Mehrere Instanzen bedeuten „wie IRGENDEIN“ (Referenz: ∃ über die Kacheln).
     */
    object SameLineAsObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val r = MurdokuGeometry.rowOf(cell, ctx.size)
            val c = MurdokuGeometry.colOf(cell, ctx.size)
            return (0 until ctx.values.size).any { i ->
                ctx.objects[i] == clue.other &&
                    (clue.value == 3 && (MurdokuGeometry.rowOf(i, ctx.size) == r || MurdokuGeometry.colOf(i, ctx.size) == c) ||
                        clue.value == 2 && MurdokuGeometry.rowOf(i, ctx.size) == r ||
                        clue.value == 1 && MurdokuGeometry.colOf(i, ctx.size) == c)
            }
        }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !holdsObject(clue, ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
            return when (clue.value) {
                1 -> ClueDisplay(R.string.murdoku_clue_same_col_as_object, args)
                2 -> ClueDisplay(R.string.murdoku_clue_same_row_as_object, args)
                else -> ClueDisplay(R.string.murdoku_clue_same_either_as_object, args)
            }
        }
    }

    /**
     * DIRECTION_FROM_OBJECT (Referenz: directionFromObject) – der Verdächtige
     * steht in Himmelsrichtung [MurdokuClue.value] (0=N, 1=O, 2=S, 3=W) von einem
     * Objekt des Typs [MurdokuClue.other]. Bei [MurdokuClue.value2] = 1 von JEDER
     * Instanz (∀ – Referenz bietet die ∃-Form nur bei eindeutiger Instanz an).
     */
    object DirectionFromObject : ObjectPredicate {
        private fun inDirection(dir: Int, from: Int, to: Int, size: Int): Boolean {
            val fr = MurdokuGeometry.rowOf(from, size)
            val fc = MurdokuGeometry.colOf(from, size)
            val tr = MurdokuGeometry.rowOf(to, size)
            val tc = MurdokuGeometry.colOf(to, size)
            return when (dir) {
                0 -> tr < fr   // nördlich des Objekts
                1 -> tc > fc   // östlich
                2 -> tr > fr   // südlich
                else -> tc < fc // westlich
            }
        }

        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val instances = (0 until ctx.values.size).filter { ctx.objects[it] == clue.other }
            if (instances.isEmpty()) return false
            return if (clue.value2 == 1) {
                instances.all { inDirection(clue.value, it, cell, ctx.size) }
            } else {
                instances.any { inDirection(clue.value, it, cell, ctx.size) }
            }
        }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !holdsObject(clue, ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
            val every = clue.value2 == 1
            return when (clue.value) {
                0 -> ClueDisplay(if (every) R.string.murdoku_clue_north_of_every_object else R.string.murdoku_clue_north_of_object, args)
                1 -> ClueDisplay(if (every) R.string.murdoku_clue_east_of_every_object else R.string.murdoku_clue_east_of_object, args)
                2 -> ClueDisplay(if (every) R.string.murdoku_clue_south_of_every_object else R.string.murdoku_clue_south_of_object, args)
                else -> ClueDisplay(if (every) R.string.murdoku_clue_west_of_every_object else R.string.murdoku_clue_west_of_object, args)
            }
        }
    }

    /**
     * SAME_AREA_AS_OBJECT (Referenz: sameRoomAsObject) – das Gebiet des
     * Verdächtigen enthält ein Objekt des Typs [MurdokuClue.other]; bei
     * [MurdokuClue.value2] = 1 ist er zudem ALLEIN in diesem Gebiet (keine
     * andere Person, Opfer eingeschlossen).
     */
    object SameAreaAsObject : ObjectPredicate {
        private fun regionHasType(ctx: EvalContext, region: Int, type: Int) =
            (0 until ctx.values.size).any { ctx.regions[it] == region && ctx.objects[it] == type }

        private fun aloneInRegion(ctx: EvalContext, region: Int, suspect: Int) =
            (0 until ctx.values.size).none { ctx.values[it] != 0 && ctx.values[it] != suspect && ctx.regions[it] == region }

        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val region = ctx.regions[cell]
            if (!regionHasType(ctx, region, clue.other)) return false
            return clue.value2 != 1 || aloneInRegion(ctx, region, clue.suspect)
        }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val region = ctx.regions[cell]
            if (!regionHasType(ctx, region, clue.other)) return true
            return clue.value2 == 1 && !aloneInRegion(ctx, region, clue.suspect)
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
            return if (clue.value2 == 1) {
                ClueDisplay(R.string.murdoku_clue_same_area_as_object_alone, args)
            } else {
                ClueDisplay(R.string.murdoku_clue_same_area_as_object, args)
            }
        }
    }

    /** NOT_SAME_AREA_AS_OBJECT (Referenz: not(sameRoomAsObject)) – kein Objekt des Typs im Gebiet. */
    object NotSameAreaAsObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            (0 until ctx.values.size).none { ctx.regions[it] == ctx.regions[cell] && ctx.objects[it] == clue.other }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !holdsObject(clue, ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_same_area_as_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    /**
     * NOT_SAME_LINE_AS_OBJECT (Referenz: not(sameLineAsObject)) – der Verdächtige
     * teilt KEINE Zeile/Spalte mit einer Instanz des Typs. [MurdokuClue.value]:
     * 1 = Spalte, 2 = Zeile, 3 = Zeile oder Spalte (Negation der ∃-Form).
     */
    object NotSameLineAsObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !SameLineAsObject.holdsObject(
                MurdokuClue(clue.suspect, de.example.sudoku.model.MurdokuClueType.SAME_LINE_AS_OBJECT, other = clue.other, value = clue.value),
                ctx, cell
            )

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            SameLineAsObject.holdsObject(
                MurdokuClue(clue.suspect, de.example.sudoku.model.MurdokuClueType.SAME_LINE_AS_OBJECT, other = clue.other, value = clue.value),
                ctx, cell
            )

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
            return when (clue.value) {
                1 -> ClueDisplay(R.string.murdoku_clue_not_same_col_as_object, args)
                2 -> ClueDisplay(R.string.murdoku_clue_not_same_row_as_object, args)
                else -> ClueDisplay(R.string.murdoku_clue_not_same_either_as_object, args)
            }
        }
    }

    /**
     * NOT_DIRECTION_FROM_OBJECT (Referenz: not(directionFromObject)) – der
     * Verdächtige steht in KEINER Instanz-Richtung [MurdokuClue.value]
     * (0 = N, 1 = O, 2 = S, 3 = W). Nur bei eindeutiger Instanz sinnvoll.
     */
    object NotDirectionFromObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !DirectionFromObject.holdsObject(
                MurdokuClue(clue.suspect, de.example.sudoku.model.MurdokuClueType.DIRECTION_FROM_OBJECT, other = clue.other, value = clue.value),
                ctx, cell
            )

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            DirectionFromObject.holdsObject(
                MurdokuClue(clue.suspect, de.example.sudoku.model.MurdokuClueType.DIRECTION_FROM_OBJECT, other = clue.other, value = clue.value),
                ctx, cell
            )

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
            return when (clue.value) {
                0 -> ClueDisplay(R.string.murdoku_clue_not_north_of_object, args)
                1 -> ClueDisplay(R.string.murdoku_clue_not_east_of_object, args)
                2 -> ClueDisplay(R.string.murdoku_clue_not_south_of_object, args)
                else -> ClueDisplay(R.string.murdoku_clue_not_west_of_object, args)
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
