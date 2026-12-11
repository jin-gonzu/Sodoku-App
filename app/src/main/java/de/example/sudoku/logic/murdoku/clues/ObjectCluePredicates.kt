package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.besideEveryObjectOfType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.besideObjectOfType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.nextToObjectType
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.personLabel

/**
 * Objekt-Clues: hängen von der eigenen Zelle und den Objekten des Levels ab.
 * Ohne Objekt-Daten ([EvalContext.objectsPresent] = false) sind sie weder
 * erfüllt noch definitiv verletzt.
 */
internal object ObjectCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    /**
     * Referenz ON_OBJECT_KEY_SUFFIX (unaryClues.ts): „in“ statt „auf“ für
     * Objekte, in denen man LIEGT. Von den Referenz-Typen (tent, parasol,
     * carriage, hottub, hammock) existieren lokal Kutsche und Hängematte –
     * beide „in“. (Parasol „unter“ gibt es im lokalen Sprite-Satz nicht.)
     */
    private val ON_OBJECT_IN_TYPES = setOf(MurdokuObject.CARRIAGE, MurdokuObject.HAMMOCK)

    private fun onObjectTemplate(clue: MurdokuClue, onRes: Int, inRes: Int): Int {
        val obj = MurdokuObject.entries.getOrNull(clue.other - 1) ?: return onRes
        return if (obj in ON_OBJECT_IN_TYPES) inRes else onRes
    }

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

    /** Richtungsnamen fuer die Anzeige (0 = N, 1 = O, 2 = S, 3 = W, 4 = NO, 5 = SO, 6 = SW, 7 = NW). */
    internal fun dirNameRes(dir: Int): Int = when (dir) {
        0 -> R.string.murdoku_dir_north
        1 -> R.string.murdoku_dir_east
        2 -> R.string.murdoku_dir_south
        3 -> R.string.murdoku_dir_west
        4 -> R.string.murdoku_dir_northeast
        5 -> R.string.murdoku_dir_southeast
        6 -> R.string.murdoku_dir_southwest
        else -> R.string.murdoku_dir_northwest
    }

    /** Raum-Qualifier fuer die Anzeige ([MurdokuClue.other2]: 0 = beliebig, 1 = selbiger Raum, 2 = anderer Raum). */
    internal fun roomQualRes(qual: Int): Int = when (qual) {
        1 -> R.string.murdoku_room_qual_same
        2 -> R.string.murdoku_room_qual_other
        else -> R.string.murdoku_room_qual_any
    }

    /** Objektliste als Anzeige-Text (Referenz: nearObjectAny – „eines dieser Objekte“). */
    private fun objectList(clue: MurdokuClue, ctx: ClueTextContext): String =
        clue.types.joinToString(", ") { ctx.objectNameOf(it) }

    /** Referenz roomRelOk: 'same' verlangt denselben Raum, 'other' einen anderen. */
    internal fun roomRelOk(qual: Int, sameRoom: Boolean): Boolean = when (qual) {
        1 -> sameRoom
        2 -> !sameRoom
        else -> true
    }

    /** 8-Wege-Richtung von from nach to (Referenz inDirection8). */
    internal fun inDirection8(dir: Int, from: Int, to: Int, width: Int): Boolean {
        val fr = MurdokuGeometry.rowOf(from, width)
        val fc = MurdokuGeometry.colOf(from, width)
        val tr = MurdokuGeometry.rowOf(to, width)
        val tc = MurdokuGeometry.colOf(to, width)
        return when (dir) {
            0 -> tr < fr
            1 -> tc > fc
            2 -> tr > fr
            3 -> tc < fc
            4 -> tr < fr && tc > fc
            5 -> tr > fr && tc > fc
            6 -> tr > fr && tc < fc
            else -> tr < fr && tc < fc
        }
    }

    /** NEXT_TO_OBJECT – Typ-Semantik wie angezeigt: jedes gleichartige Objekt zählt. */
    object NextToObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            besideObjectOfType(cell, ctx.objects[clue.other], ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !besideObjectOfType(cell, ctx.objects[clue.other], ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_next_to_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(ctx.objects.getOrElse(clue.other) { 0 }))
        )
    }

    object NextToObjectType : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return when {
                clue.types.isNotEmpty() -> ClueDisplay(
                    R.string.murdoku_clue_next_to_object_type_list,
                    listOf(s, objectList(clue, ctx))
                )
                clue.value != 0 -> ClueDisplay(
                    R.string.murdoku_clue_next_to_object_type,
                    listOf(s, ctx.objectNameOf(clue.other), ctx.objectNameOf(clue.value))
                )
                else -> ClueDisplay(R.string.murdoku_clue_next_to_object_type_one, listOf(s, ctx.objectNameOf(clue.other)))
            }
        }
    }

    object OnObject : ObjectPredicate {
        // Referenz Tile.hasObjectType: „auf dem Teppich“ gilt auch für die Zelle
        // eines Stuhls ÜBER dem Teppich (E3, Top- oder Boden-Ebene).
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.hasObjectType(cell, clue.other)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !ctx.hasObjectType(cell, clue.other)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            onObjectTemplate(
                clue,
                R.string.murdoku_clue_on_object,
                R.string.murdoku_clue_on_object_in
            ),
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    object NotOnObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !ctx.hasObjectType(cell, clue.other)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = ctx.hasObjectType(cell, clue.other)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            onObjectTemplate(
                clue,
                R.string.murdoku_clue_not_on_object,
                R.string.murdoku_clue_not_on_object_in
            ),
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    object AloneOnObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.hasObjectType(cell, clue.other) &&
                ClueSemantics.personsOnObjectType(ctx.values, ctx.objects, clue.other, ctx.ground)
                    .count { it != clue.suspect } == 0
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !ctx.hasObjectType(cell, clue.other) ||
                ClueSemantics.personsOnObjectType(ctx.values, ctx.objects, clue.other, ctx.ground)
                    .any { it != clue.suspect }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            onObjectTemplate(
                clue,
                R.string.murdoku_clue_alone_on_object,
                R.string.murdoku_clue_alone_on_object_in
            ),
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )

        /** Referenz: uniqueOnObject.forbiddenForOthers – begehbare Zellen des Typs. */
        override fun forbiddenForOthers(clue: MurdokuClue, ctx: EvalContext): Set<Int>? =
            if (!ctx.objectsPresent) null
            else (0 until ctx.cellCount).filterTo(HashSet()) {
                // Typ auf Top- oder Boden-Ebene, begehbar ist das OBERSTE Objekt (E3).
                ctx.hasObjectType(it, clue.other) &&
                    MurdokuObject.entries[ctx.topOrGroundAt(it) - 1].walkable
            }
    }

    object NotNextToObjectType : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return when {
                clue.types.isNotEmpty() -> ClueDisplay(
                    R.string.murdoku_clue_not_next_to_object_type_list,
                    listOf(s, objectList(clue, ctx))
                )
                clue.value != 0 -> ClueDisplay(
                    R.string.murdoku_clue_not_next_to_object_type,
                    listOf(s, ctx.objectNameOf(clue.other), ctx.objectNameOf(clue.value))
                )
                else -> ClueDisplay(R.string.murdoku_clue_not_next_to_object_type_one, listOf(s, ctx.objectNameOf(clue.other)))
            }
        }
    }

    /** Anker-Clue (Issue #61): konkretes Objekt mit sichtbarer Koordinate. */
    object NextToObjectAt : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            ctx.topOrGroundAt(clue.other) != 0 && MurdokuGeometry.beside(cell, clue.other, ctx.width, ctx.regions)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !MurdokuGeometry.beside(cell, clue.other, ctx.width, ctx.regions)
        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            // Koordinate nur anzeigen, wenn der Objekttyp mehrfach im Level vorkommt.
            val t = ctx.objects.getOrElse(clue.other) { 0 }
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (ctx.objects.count { it == t } > 1) {
                ClueDisplay(
                    R.string.murdoku_clue_next_to_object_at,
                    listOf(s, ctx.objectNameOf(t), clue.other / ctx.width + 1, clue.other % ctx.width + 1)
                )
            } else {
                ClueDisplay(R.string.murdoku_clue_next_to_object, listOf(s, ctx.objectNameOf(t)))
            }
        }
    }

    /**
     * SAME_LINE_AS_OBJECT (Referenz: sameLineAsObject) – der Verdächtige steht in
     * derselben Zeile/Spalte wie ein Objekt des Typs [MurdokuClue.other].
     * [MurdokuClue.value]: 1 = Spalte, 2 = Zeile, 3 = Zeile oder Spalte;
     * [MurdokuClue.other2]: Raum-Qualifier (0 = beliebig, 1 = selbiger Raum,
     * 2 = anderer Raum – Referenz: room any/same/other). Mehrere Instanzen
     * bedeuten „wie IRGENDEIN“ (Referenz: ∃ über die Kacheln).
     */
    object SameLineAsObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val r = MurdokuGeometry.rowOf(cell, ctx.width)
            val c = MurdokuGeometry.colOf(cell, ctx.width)
            val myRegion = ctx.regions[cell]
            return (0 until ctx.values.size).any { i ->
                ctx.hasObjectType(i, clue.other) &&
                    (clue.value == 3 && (MurdokuGeometry.rowOf(i, ctx.width) == r || MurdokuGeometry.colOf(i, ctx.width) == c) ||
                        clue.value == 2 && MurdokuGeometry.rowOf(i, ctx.width) == r ||
                        clue.value == 1 && MurdokuGeometry.colOf(i, ctx.width) == c) &&
                    roomRelOk(clue.other2, ctx.regions[i] == myRegion)
            }
        }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !holdsObject(clue, ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(
                personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other),
                ClueResArg(roomQualRes(clue.other2))
            )
            return when (clue.value) {
                1 -> ClueDisplay(R.string.murdoku_clue_same_col_as_object, args)
                2 -> ClueDisplay(R.string.murdoku_clue_same_row_as_object, args)
                else -> ClueDisplay(R.string.murdoku_clue_same_either_as_object, args)
            }
        }
    }

    /**
     * DIRECTION_FROM_OBJECT (Referenz: directionFromObject) – der Verdächtige
     * steht in Himmelsrichtung [MurdokuClue.value] (0 = N, 1 = O, 2 = S, 3 = W,
     * 4 = NO, 5 = SO, 6 = SW, 7 = NW) von einem Objekt des Typs
     * [MurdokuClue.other]; bei [MurdokuClue.value2] = 1 von JEDER Instanz
     * (Referenz: ∀-Form für mehrfach vorkommende Typen).
     * [MurdokuClue.other2]: Raum-Qualifier (0 = beliebig, 1 = selbiger Raum,
     * 2 = anderer Raum – Referenz: room any/same/other).
     */
    object DirectionFromObject : ObjectPredicate {
        /**
         * Referenz: directionFromObject – 8 Himmelsrichtungen, Raum-Qualifier,
         * optionaler Zellanker [MurdokuClue.value3] (Ankerzelle + 1; 0 = keiner –
         * Referenz: at, nur vom Editor nutzbar, der Generator bietet ihn nie an)
         * und ∀-Form bei [MurdokuClue.value2] = 1 (nur unankergelagert, Referenz).
         */
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val myRegion = ctx.regions[cell]
            val anchor = clue.value3 - 1
            val instances = (0 until ctx.values.size).filter {
                ctx.hasObjectType(it, clue.other) && (anchor < 0 || it == anchor)
            }
            if (instances.isEmpty()) return false
            fun ok(i: Int) = inDirection8(clue.value, i, cell, ctx.width) &&
                roomRelOk(clue.other2, ctx.regions[i] == myRegion)
            return if (clue.value2 == 1) instances.all { ok(it) } else instances.any { ok(it) }
        }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !holdsObject(clue, ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            // Anker-Koordinate nur anzeigen, wenn der Typ mehrfach vorkommt
            // (Referenz: Renderer zeigt atCell nur bei mehreren Instanzen).
            val anchor = clue.value3 - 1
            if (anchor >= 0 && ctx.objects.count { it == clue.other } > 1) {
                return ClueDisplay(
                    R.string.murdoku_clue_direction_from_object_at,
                    listOf(
                        personLabel(clue.suspect, ctx.victimPerson),
                        ClueResArg(dirNameRes(clue.value)),
                        ctx.objectNameOf(clue.other),
                        MurdokuGeometry.rowOf(anchor, ctx.width) + 1,
                        MurdokuGeometry.colOf(anchor, ctx.width) + 1
                    )
                )
            }
            val args = listOf(
                personLabel(clue.suspect, ctx.victimPerson),
                ClueResArg(dirNameRes(clue.value)),
                ctx.objectNameOf(clue.other),
                ClueResArg(roomQualRes(clue.other2))
            )
            return if (clue.value2 == 1) {
                ClueDisplay(R.string.murdoku_clue_direction_from_every_object, args)
            } else {
                ClueDisplay(R.string.murdoku_clue_direction_from_object, args)
            }
        }
    }

    /** NOT_SAME_LINE_AS_OBJECT (Referenz: not(sameLineAsObject)) – KEINE gemeinsame Zeile/Spalte. */
    object NotSameLineAsObject : ObjectPredicate {
        private fun positive(clue: MurdokuClue) = MurdokuClue(
            clue.suspect, de.example.sudoku.model.MurdokuClueType.SAME_LINE_AS_OBJECT,
            other = clue.other, value = clue.value, other2 = clue.other2
        )

        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !SameLineAsObject.holdsObject(positive(clue), ctx, cell)

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            SameLineAsObject.holdsObject(positive(clue), ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
            return when (clue.value) {
                1 -> ClueDisplay(R.string.murdoku_clue_not_same_col_as_object, args)
                2 -> ClueDisplay(R.string.murdoku_clue_not_same_row_as_object, args)
                else -> ClueDisplay(R.string.murdoku_clue_not_same_either_as_object, args)
            }
        }
    }

    /** NOT_DIRECTION_FROM_OBJECT (Referenz: not(directionFromObject)) – nicht in der Richtung vom Objekt. */
    object NotDirectionFromObject : ObjectPredicate {
        private fun positive(clue: MurdokuClue) = MurdokuClue(
            clue.suspect, de.example.sudoku.model.MurdokuClueType.DIRECTION_FROM_OBJECT,
            other = clue.other, value = clue.value, other2 = clue.other2
        )

        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            !DirectionFromObject.holdsObject(positive(clue), ctx, cell)

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            DirectionFromObject.holdsObject(positive(clue), ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val args = listOf(
                personLabel(clue.suspect, ctx.victimPerson),
                ClueResArg(dirNameRes(clue.value)),
                ctx.objectNameOf(clue.other),
                ClueResArg(roomQualRes(clue.other2))
            )
            return ClueDisplay(R.string.murdoku_clue_not_direction_from_object, args)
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
            (0 until ctx.values.size).any { ctx.regions[it] == region && ctx.hasObjectType(it, type) }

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
            (0 until ctx.values.size).none { ctx.regions[it] == ctx.regions[cell] && ctx.hasObjectType(it, clue.other) }

        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) = !holdsObject(clue, ctx, cell)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_not_same_area_as_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }

    object NextToEveryObject : ObjectPredicate {
        override fun holdsObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            besideEveryObjectOfType(cell, clue.other, ctx.width, ctx.regions, ctx.objects, ctx.ground)
        override fun violatedObject(clue: MurdokuClue, ctx: EvalContext, cell: Int) =
            (0 until ctx.values.size).any {
                ctx.hasObjectType(it, clue.other) && !MurdokuGeometry.beside(cell, it, ctx.width, ctx.regions)
            }
        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_next_to_every_object,
            listOf(personLabel(clue.suspect, ctx.victimPerson), ctx.objectNameOf(clue.other))
        )
    }
}
