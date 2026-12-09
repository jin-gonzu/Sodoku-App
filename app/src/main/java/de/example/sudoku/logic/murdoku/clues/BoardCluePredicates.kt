package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.clues.ClueSemantics.personsInRegion
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Globale Brett-Clues (Referenz: boardClues – countOnObject / emptyRooms):
 * Mengen-Clues OHNE Verdächtigen (suspect = 0), die brettweit gelten.
 * Solver, Validator und Deduction werten sie über dieselbe Prädikat-Schnittstelle
 * aus wie jeden anderen Clue; nur die pro-Verdächtigen-Filter (Start-Clue, Domänen,
 * Anzeige pro Person) überspringen sie.
 */
internal object BoardCluePredicates {

    /**
     * PERSONS_ON_OBJECT (Referenz: countOnObject): Genau [MurdokuClue.value]
     * Personen (Verdächtige UND Opfer) stehen auf einem Objekt des Typs
     * [MurdokuClue.other] (ordinal+1).
     */
    object PersonsOnObject : CluePredicate {

        private fun countOn(ctx: EvalContext, type: Int): Int {
            var n = 0
            for (cell in ctx.values.indices) {
                if (ctx.values[cell] != 0 && ctx.objects.getOrElse(cell) { 0 } == type) n++
            }
            // Fix-Modell: Das Opfer liegt fest auf victimCell und zaehlt mit –
            // die Referenz zaehlt ALLE Solution-Eintraege inklusive Opfer.
            if (ctx.victimPerson == 0 && ctx.victimCell in ctx.values.indices &&
                ctx.objects.getOrElse(ctx.victimCell) { 0 } == type
            ) n++
            return n
        }

        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            if (!ctx.objectsPresent) return true
            return countOn(ctx, clue.other) == clue.value
        }

        /** Mengen-Clue: überschritten oder nicht mehr erreichbar ⇒ definitiv verletzt. */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            if (!ctx.objectsPresent) return false
            val count = countOn(ctx, clue.other)
            val unplaced = ctx.size - ctx.values.count { it != 0 }
            return count > clue.value || count + unplaced < clue.value
        }

        /** Brett-Clue ohne Subjekt – pro Verdächtigem gibt es keine Kandidatenmenge. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> = emptySet()

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_persons_on_object,
            listOf(clue.value, ctx.objectNameOf(clue.other))
        )
    }

    /**
     * EMPTY_AREAS (Referenz: emptyRooms): Genau [MurdokuClue.value] Gebiete
     * enthalten am Ende keine einzige Person (auch kein Opfer).
     */
    object EmptyAreas : CluePredicate {

        private fun areas(ctx: EvalContext): Set<Int> = ctx.regions.distinct().toSet()

        private fun emptyAreas(ctx: EvalContext): Int {
            val occupied = HashSet<Int>()
            for (cell in ctx.values.indices) {
                if (ctx.values[cell] != 0) occupied.add(ctx.regions[cell])
            }
            return areas(ctx).count { it !in occupied }
        }

        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean =
            emptyAreas(ctx) == clue.value

        /**
         * Mengen-Clue: Belegte Gebiete bleiben belegt (Personen ziehen nie um) –
         * sind schon mehr Gebiete sicher belegt als erlaubt, kann die Leer-Zahl
         * nie mehr stimmen. Die umgekehrte Richtung (sicher leer) leitet die
         * Deduction-Regel her, nicht das Prädikat.
         */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val occupied = HashSet<Int>()
            for (cell in ctx.values.indices) {
                if (ctx.values[cell] != 0) occupied.add(ctx.regions[cell])
            }
            return occupied.size > areas(ctx).size - clue.value
        }

        /** Brett-Clue ohne Subjekt – pro Verdächtigem gibt es keine Kandidatenmenge. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> = emptySet()

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_empty_areas,
            listOf(clue.value)
        )
    }

    /**
     * EVERY_AREA_COUNT (Referenz: everyRoomCount): In JEDEM Gebiet stehen genau
     * [MurdokuClue.value] Personen (Opfer eingerechnet, Referenz solution.entries).
     */
    object EveryAreaCount : CluePredicate {

        private fun counts(ctx: EvalContext): Map<Int, Int> {
            val out = HashMap<Int, Int>()
            for (cell in ctx.values.indices) {
                if (ctx.values[cell] != 0) out.merge(ctx.regions[cell], 1, Int::plus)
            }
            return out
        }

        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean =
            ctx.regions.distinct().all { (counts(ctx)[it] ?: 0) == clue.value }

        /** Mengen-Clue: ein Gebiet über der Zahl kann nie mehr stimmen. */
        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean =
            counts(ctx).any { it.value > clue.value }

        /** Brett-Clue ohne Subjekt – pro Verdächtigem gibt es keine Kandidatenmenge. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> = emptySet()

        override fun display(clue: MurdokuClue, ctx: ClueTextContext) = ClueDisplay(
            R.string.murdoku_clue_every_area_count, listOf(clue.value)
        )
    }

    /** Abkürzung für Board-Clue-Texte ohne Personennamen (Referenz: boardClues sind global). */
    internal fun isBoardClueType(type: MurdokuClueType): Boolean =
        type == MurdokuClueType.PERSONS_ON_OBJECT || type == MurdokuClueType.EMPTY_AREAS ||
            type == MurdokuClueType.EVERY_AREA_COUNT

    /** Für zukünftige Mengen-Clues: Personen einer Region (Kompatibilitäts-Helfer). */
    internal fun personsOf(ctx: EvalContext, region: Int): List<Int> =
        personsInRegion(ctx.values, ctx.regions, region)
}
