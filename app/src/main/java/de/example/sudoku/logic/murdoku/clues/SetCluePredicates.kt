package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.besideObjectOfType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsInRegion
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsNextToObjectType
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.nextToObjectType
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.personLabel

/**
 * Mengen-Clues: hängen NICHT von der eigenen Zelle des Verdächtigen ab und
 * können schon bei Teilbelegung definitiv verletzt sein (z. B. zählt eine
 * andere Person neben dem Objekt-Typ „einzige Person“-Clues weg).
 */
internal object SetCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    /** Bindet eine Alternative an den Verdächtigen des Composite (Referenz: Subject wird weitergereicht). */
    private fun bound(inner: MurdokuClue, suspect: Int): MurdokuClue =
        if (inner.suspect == suspect) inner else inner.copy(suspect = suspect)

    /** Begehbar wie in der Referenz (occupiable): leer oder begehbar – entschieden
     *  vom OBERSTEN Objekt (Top vor Boden, Referenz Tile.occupiable, E3). */
    private fun occupiable(ctx: EvalContext, cell: Int): Boolean {
        val t = ctx.topOrGroundAt(cell)
        return !ctx.objectsPresent || t == 0 || MurdokuObject.entries[t - 1].walkable
    }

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
                    .count { ctx.regions[it] == clue.other && ctx.hasObjectType(it, clue.value) } >= clue.value2.coerceAtLeast(1)

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean =
            ctx.objectsPresent &&
                (0 until ctx.values.size)
                    .count { ctx.regions[it] == clue.other && ctx.hasObjectType(it, clue.value) } < clue.value2.coerceAtLeast(1)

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
            return nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects) &&
                personsNextToObjectType(ctx.values, ctx.objects, clue, ctx.width, ctx.height, ctx.regions)
                    .count { it != clue.suspect } == 0
        }

        /**
         * Sobald eine ANDERE Person neben dem Objekt-Typ steht, ist der Clue definitiv
         * verletzt (egal, ob der Verdächtige schon steht); steht der Verdächtige selbst
         * nicht daneben, ebenfalls.
         */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            if (!ctx.objectsPresent) return false
            if (personsNextToObjectType(ctx.values, ctx.objects, clue, ctx.width, ctx.height, ctx.regions)
                    .any { it != clue.suspect }) return true
            val cell = suspectCell(clue, ctx)
            return cell >= 0 && !nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects)
        }

        /** Mengen-Semantik: keine Zelle, wenn schon eine andere Person daneben steht;
         *  sonst nur Zellen neben dem Objekt-Typ. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> {
            if (!ctx.objectsPresent) return ClueSemantics.openCells(clue, ctx)
            if (personsNextToObjectType(ctx.values, ctx.objects, clue, ctx.width, ctx.height, ctx.regions)
                    .any { it != clue.suspect }) return emptySet()
            return ClueSemantics.openCells(clue, ctx).filterTo(HashSet()) { cell ->
                nextToObjectType(cell, clue, ctx.width, ctx.height, ctx.regions, ctx.objects)
            }
        }

        /** Referenz: uniqueNearObject.forbiddenForOthers – Zellen neben dem Typ (mehrfach-Typen vereinigt). */
        override fun forbiddenForOthers(clue: MurdokuClue, ctx: EvalContext): Set<Int>? {
            if (!ctx.objectsPresent) return null
            val types = buildSet {
                if (clue.other != 0) add(clue.other)
                if (clue.value != 0) add(clue.value)
                addAll(clue.types)
            }
            if (types.isEmpty()) return null
            return (0 until ctx.cellCount).filterTo(HashSet()) { cell ->
                occupiable(ctx, cell)
            }.filterTo(HashSet()) { cell ->
                types.any { t -> besideObjectOfType(cell, t, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground) }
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
            clue.alternatives.isNotEmpty() &&
                clue.alternatives.any { CluePredicates.of(it.type).holds(bound(it, clue.suspect), ctx) }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean =
            clue.alternatives.isNotEmpty() &&
                clue.alternatives.all { CluePredicates.of(it.type).violated(bound(it, clue.suspect), ctx) }

        /** Referenz: OrClue.candidateCells – Vereinigung, nur wenn ALLE Kinder berechenbar sind. */
        override fun fixedCandidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int>? {
            if (clue.alternatives.isEmpty()) return null
            val sets = clue.alternatives.map { alt ->
                CluePredicates.of(alt.type).fixedCandidateCells(bound(alt, clue.suspect), ctx) ?: return null
            }
            return HashSet<Int>().apply { sets.forEach { addAll(it) } }
        }

        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            fixedCandidateCells(clue, ctx) ?: super.candidateCells(clue, ctx)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay = ClueDisplay(
            alternatives = clue.alternatives.map {
                alt -> CluePredicates.of(alt.type).display(bound(alt, clue.suspect), ctx)
            }
        )
    }

    /**
     * Referenz: NotClue – generische Negation über JEDEN Clue.
     * [MurdokuClue.alternatives] trägt genau den inneren Clue.
     */
    object NotOf : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val inner = clue.alternatives.firstOrNull() ?: return false
            return !CluePredicates.of(inner.type).holds(bound(inner, clue.suspect), ctx)
        }

        /** Referenz: NotClue überschreibt violatedBy nicht (Default false). */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean = false

        /**
         * Referenz: NotClue.candidateCells – schließt nur Zellen aus, in denen
         * der innere Clue DEFINITIV wahr ist (UnaryClue.definiteCells). Ohne
         * definitive Menge des inneren Clues (relational/sozial/Uniqueness)
         * wird nicht geprunt; entschieden wird per holds.
         */
        override fun fixedCandidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int>? {
            val inner = clue.alternatives.firstOrNull() ?: return null
            val definite = CluePredicates.of(inner.type)
                .fixedCandidateCells(bound(inner, clue.suspect), ctx) ?: return null
            return ctx.values.indices.filterTo(HashSet()) { it !in definite && occupiable(ctx, it) }
        }

        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            fixedCandidateCells(clue, ctx) ?: super.candidateCells(clue, ctx)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val inner = clue.alternatives.firstOrNull()
                ?: return ClueDisplay(raw = personLabel(clue.suspect, ctx.victimPerson))
            return ClueDisplay(
                args = listOf(personLabel(clue.suspect, ctx.victimPerson)),
                alternativesPrefixRes = R.string.murdoku_clue_not_of,
                alternatives = listOf(
                    CluePredicates.of(inner.type).display(bound(inner, clue.suspect), ctx)
                )
            )
        }
    }

    /** Referenz: AndClue – Konjunktion: ALLE Kinder müssen erfüllt sein. */
    object AndOf : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean =
            clue.alternatives.isNotEmpty() &&
                clue.alternatives.all { CluePredicates.of(it.type).holds(bound(it, clue.suspect), ctx) }

        /** Referenz: AndClue.violatedBy – ein verletztes Kind genügt. */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean =
            clue.alternatives.isNotEmpty() &&
                clue.alternatives.any { CluePredicates.of(it.type).violated(bound(it, clue.suspect), ctx) }

        /** Referenz: AndClue.candidateCells – Schnitt der berechenbaren Kinder. */
        override fun fixedCandidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int>? {
            val sets = clue.alternatives.mapNotNull { alt ->
                CluePredicates.of(alt.type).fixedCandidateCells(bound(alt, clue.suspect), ctx)
            }
            if (sets.isEmpty()) return null
            val acc = HashSet(sets[0])
            for (set in sets.drop(1)) acc.retainAll(set)
            return acc
        }

        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            fixedCandidateCells(clue, ctx) ?: super.candidateCells(clue, ctx)

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay = ClueDisplay(
            alternativesJoinerRes = R.string.murdoku_clue_and_joiner,
            alternatives = clue.alternatives.map { alt ->
                CluePredicates.of(alt.type).display(bound(alt, clue.suspect), ctx)
            }
        )
    }
}
