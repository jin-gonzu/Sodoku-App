package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.MurdokuTraits.ATTR_GENDER
import de.example.sudoku.model.MurdokuTraits.GENDER_F
import de.example.sudoku.model.MurdokuTraits.GENDER_M
import de.example.sudoku.model.personLabel

/**
 * Merkmals-Clues (Referenz: attr-basierte Clues – directionFromAttr,
 * roomAttribute, roomCompanion, aloneWith, roomExists).
 * Ohne Merkmals-Daten ([EvalContext.attributesPresent] = false) sind sie
 * weder erfüllt noch definitiv verletzt (wie Objekt-Clues ohne Objekt-Daten).
 */
internal object TraitCluePredicates {

    private fun suspectCell(clue: MurdokuClue, ctx: EvalContext): Int = ctx.cellOf(clue.suspect)

    interface TraitPredicate : CluePredicate {
        override fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return ctx.attributesPresent && holdsTrait(clue, ctx, cell)
        }

        override fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean {
            val cell = suspectCell(clue, ctx)
            if (cell < 0) return false
            return ctx.attributesPresent && violatedTrait(clue, ctx, cell)
        }

        /** Ohne Merkmals-Daten schränkt der Clue nichts ein. */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> =
            if (!ctx.attributesPresent) ClueSemantics.openCells(clue, ctx) else super.candidateCells(clue, ctx)

        fun holdsTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
        fun violatedTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean
    }

    /**
     * DIRECTION_FROM_ATTR (Referenz: directionFromAttr) – der Verdächtige steht
     * in Richtung [MurdokuClue.value2] (8-Wege) von mindestens einer (other2 = 0)
     * oder jeder (other2 = 1) Person mit dem Merkmal. Das Opfer zählt mit.
     */
    object DirectionFromAttr : TraitPredicate {
        private fun matchers(clue: MurdokuClue, ctx: EvalContext): List<Int> =
            (1..ctx.size).filter { it != clue.suspect && MurdokuTraits.matches(ctx.traitsOf(it), clue.other, clue.value) }

        override fun holdsTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val matchers = matchers(clue, ctx)
            // Referenz: 'all' über leere Matcher-Menge ist vacuous true
            // (every()), 'some' (some()) ist false.
            if (matchers.isEmpty()) return clue.other2 == 1
            val inDir = { p: Int ->
                val pc = ctx.cellOf(p)
                pc >= 0 && ObjectCluePredicates.inDirection8(clue.value2, pc, cell, ctx.width)
            }
            return if (clue.other2 == 1) matchers.all { inDir(it) } else matchers.any { inDir(it) }
        }

        override fun violatedTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val matchers = matchers(clue, ctx)
            // Referenz: ohne Matcher nie definitiv verletzt ('all' ist erfüllt,
            // 'some' nur unerfüllbar – violatedBy verlangt matchers.length > 0).
            if (matchers.isEmpty()) return false
            val placed = matchers.map { it to ctx.cellOf(it) }.filter { it.second >= 0 }
            val inDir = { pc: Int -> ObjectCluePredicates.inDirection8(clue.value2, pc, cell, ctx.width) }
            return if (clue.other2 == 1) {
                // 'jeder': schon EIN platzierter Matcher ausserhalb der Richtung
                placed.any { !inDir(it.second) }
            } else {
                // 'einer': erst verletzt, wenn ALLE Matcher platziert sind und keiner passt
                placed.size == matchers.size && placed.none { inDir(it.second) }
            }
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val dir = ClueResArg(ObjectCluePredicates.dirNameRes(clue.value2))
            return if (clue.other == ATTR_GENDER) {
                val who = ClueResArg(
                    if (clue.other2 == 1) {
                        if (clue.value == GENDER_M) R.string.murdoku_gender_dat_all_m else R.string.murdoku_gender_dat_all_f
                    } else {
                        if (clue.value == GENDER_M) R.string.murdoku_gender_dat_sg_m else R.string.murdoku_gender_dat_sg_f
                    }
                )
                ClueDisplay(
                    if (clue.other2 == 1) R.string.murdoku_clue_dir_gender_all else R.string.murdoku_clue_dir_gender_some,
                    listOf(s, dir, who)
                )
            } else {
                val attr = ClueResArg(MurdokuTraits.dativPhraseRes(clue.other, clue.value))
                ClueDisplay(
                    if (clue.other2 == 1) R.string.murdoku_clue_dir_attr_all else R.string.murdoku_clue_dir_attr_some,
                    listOf(s, dir, attr)
                )
            }
        }
    }

    /**
     * ROOM_ATTRIBUTE (Referenz: roomAttribute) – [MurdokuClue.value2]: 0 = niemand,
     * 1 = mindestens eine, 2 = alle anderen Personen im Gebiet des Verdächtigen
     * tragen das Merkmal; [MurdokuClue.other2] = 1 schließt den Verdächtigen aus.
     */
    object RoomAttribute : TraitPredicate {
        private fun countMatching(clue: MurdokuClue, ctx: EvalContext, cell: Int, excludeSelf: Boolean): Int {
            val region = ctx.regions[cell]
            var count = 0
            for (p in 1..ctx.size) {
                if (excludeSelf && p == clue.suspect) continue
                val pc = ctx.cellOf(p)
                if (pc < 0 || ctx.regions[pc] != region) continue
                if (MurdokuTraits.matches(ctx.traitsOf(p), clue.other, clue.value)) count++
            }
            return count
        }

        private fun countOthers(clue: MurdokuClue, ctx: EvalContext, cell: Int, excludeSelf: Boolean): Int {
            val region = ctx.regions[cell]
            var count = 0
            for (p in 1..ctx.size) {
                if (excludeSelf && p == clue.suspect) continue
                val pc = ctx.cellOf(p)
                if (pc >= 0 && ctx.regions[pc] == region) count++
            }
            return count
        }

        override fun holdsTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val excludeSelf = clue.other2 == 1
            val matching = countMatching(clue, ctx, cell, excludeSelf)
            // 'some' mit Anzahl (Referenz: count, 0/1 = einfaches some):
            // value2 = 1 -> mindestens count, value2 = 3 -> GENAU count.
            val count = maxOf(1, clue.value3)
            return when (clue.value2) {
                0 -> matching == 0
                1 -> matching >= count
                3 -> matching == count
                else -> {
                    val others = countOthers(clue, ctx, cell, excludeSelf)
                    others > 0 && matching == others
                }
            }
        }

        override fun violatedTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            // Definitiv verletzt nur bei 'none' mit platziertem Merkmal-Träger im Gebiet
            if (clue.value2 != 0) return false
            return countMatching(clue, ctx, cell, clue.other2 == 1) > 0
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val count = maxOf(1, clue.value3)
            val counted = clue.value2 == 3 || (clue.value2 == 1 && clue.value3 >= 2)
            return if (clue.other == ATTR_GENDER) {
                // Gezählte Varianten mit Plural-Phrase (Referenz: whoOtherPl).
                val phrase = if (counted && count >= 2) {
                    ClueResArg(if (clue.value == GENDER_M) R.string.murdoku_gender_pl_m else R.string.murdoku_gender_pl_f)
                } else when (clue.value2) {
                    0 -> ClueResArg(if (clue.value == GENDER_M) R.string.murdoku_gender_none_m else R.string.murdoku_gender_none_f)
                    else -> ClueResArg(if (clue.value == GENDER_M) R.string.murdoku_gender_acc_m else R.string.murdoku_gender_acc_f)
                }
                val template = when {
                    clue.value2 == 0 -> R.string.murdoku_clue_room_attr_none_g
                    clue.value2 == 3 -> R.string.murdoku_clue_room_attr_some_exact
                    counted -> R.string.murdoku_clue_room_attr_some_min
                    clue.value2 == 1 -> R.string.murdoku_clue_room_attr_some_g
                    else -> R.string.murdoku_clue_room_attr_all_g
                }
                ClueDisplay(template, if (counted) listOf(s, count, phrase) else listOf(s, phrase))
            } else {
                val attr = ClueResArg(MurdokuTraits.accusativePhraseRes(clue.other, clue.value))
                val template = when {
                    clue.value2 == 0 -> R.string.murdoku_clue_room_attr_none
                    clue.value2 == 3 -> R.string.murdoku_clue_room_attr_some_exact
                    counted -> R.string.murdoku_clue_room_attr_some_min
                    clue.value2 == 1 -> R.string.murdoku_clue_room_attr_some
                    else -> R.string.murdoku_clue_room_attr_all
                }
                ClueDisplay(template, if (counted) listOf(s, count, attr) else listOf(s, attr))
            }
        }
    }

    /**
     * ROOM_COMPANION (Referenz: roomCompanion) – der Verdächtige teilt sein Gebiet
     * mit genau [MurdokuClue.value2] weiteren VERDÄCHTIGEN (Opfer zählt nie), und
     * alle tragen das Merkmal.
     */
    object RoomCompanion : TraitPredicate {
        override fun holdsTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val region = ctx.regions[cell]
            // genau value2 weitere VERDÄCHTIGE (Opfer zählt nie) im Raum, alle mit Merkmal
            val inRoom = (1..ctx.size).filter { p ->
                p != clue.suspect && p != ctx.victimPerson &&
                    ctx.cellOf(p).let { it >= 0 && ctx.regions[it] == region }
            }
            if (inRoom.size != clue.value2) return false
            return inRoom.all { MurdokuTraits.matches(ctx.traitsOf(it), clue.other, clue.value) }
        }

        override fun violatedTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val region = ctx.regions[cell]
            var count = 0
            for (p in 1..ctx.size) {
                if (p == clue.suspect || p == ctx.victimPerson) continue
                val pc = ctx.cellOf(p)
                if (pc < 0 || ctx.regions[pc] != region) continue
                count++
                if (!MurdokuTraits.matches(ctx.traitsOf(p), clue.other, clue.value)) return true
                if (count > clue.value2) return true
            }
            return count != clue.value2 && (1..ctx.size).all { p ->
                p == clue.suspect || p == ctx.victimPerson || ctx.cellOf(p) >= 0
            }
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            return if (clue.other == ATTR_GENDER) {
                val who = ClueResArg(
                    if (clue.value == GENDER_M) {
                        if (clue.value2 >= 2) R.string.murdoku_gender_dat_pl_m else R.string.murdoku_gender_dat_sg_m
                    } else {
                        if (clue.value2 >= 2) R.string.murdoku_gender_dat_pl_f else R.string.murdoku_gender_dat_sg_f
                    }
                )
                ClueDisplay(
                    if (clue.value2 >= 2) R.string.murdoku_clue_rc_gender_many else R.string.murdoku_clue_rc_gender_one,
                    listOf(s, clue.value2, who)
                )
            } else {
                val attr = ClueResArg(MurdokuTraits.accusativePhraseRes(clue.other, clue.value))
                ClueDisplay(
                    if (clue.value2 >= 2) R.string.murdoku_clue_rc_trait_many else R.string.murdoku_clue_rc_trait_one,
                    listOf(s, clue.value2, attr)
                )
            }
        }
    }

    /**
     * ALONE_WITH (Referenz: aloneWith) – der Verdächtige ist allein mit der
     * namentlichen Person [MurdokuClue.other] und genau [MurdokuClue.value2]
     * weiteren Personen, die alle das Merkmal ([MurdokuClue.other2]/
     * [MurdokuClue.value]) tragen; [MurdokuClue.value3] > 0 verlangt eine der
     * Merkmal-Personen in Richtung (1 = N, 2 = O, 3 = S, 4 = W) vom Verdächtigen.
     * Das Opfer steht nie in seinem Raum (Referenz-Voraussetzung).
     */
    object AloneWith : TraitPredicate {
        /** Zelle einer möglichen Begleitperson; Pseudo-Person 0 = fix platziertes Opfer (Fix-Modell). */
        private fun mateCellOf(p: Int, ctx: EvalContext): Int = if (p == 0) ctx.vc else ctx.cellOf(p)

        /**
         * Alle Personen im Raum außer dem Subjekt – Verdächtige UND Opfer
         * (Referenz: puzzle.allIds()). Das Opfer zählt als möglicher „extra“;
         * im Fix-Modell (victimPerson = 0) als Pseudo-Person 0 auf [EvalContext.vc].
         */
        private fun mates(clue: MurdokuClue, ctx: EvalContext, cell: Int): List<Int> {
            val region = ctx.regions[cell]
            val others = (1..ctx.size).filter { p ->
                p != clue.suspect && mateCellOf(p, ctx).let { it >= 0 && ctx.regions[it] == region }
            }.toMutableList()
            if (ctx.victimPerson == 0 && ctx.victimKnown && ctx.regions[ctx.vc] == region) others.add(0)
            return others
        }

        override fun holdsTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            val others = mates(clue, ctx, cell)
            if (others.size != clue.value2 + 1) return false
            if (clue.other !in others) return false
            val extras = others - clue.other
            if (extras.any { !MurdokuTraits.matches(ctx.traitsOf(it), clue.other2, clue.value) }) return false
            if (clue.value3 > 0) {
                val dir = clue.value3 - 1
                val anyDir = extras.any { p ->
                    val pc = mateCellOf(p, ctx)
                    pc >= 0 && ObjectCluePredicates.inDirection8(dir, cell, pc, ctx.width)
                }
                if (!anyDir) return false
            }
            return true
        }

        override fun violatedTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            // Namentliche Person platziert, aber in einem anderen Raum:
            // definitiv verletzt (Referenz violatedBy).
            if (clue.other != 0) {
                val oc = mateCellOf(clue.other, ctx)
                if (oc >= 0 && ctx.regions[oc] != ctx.regions[cell]) return true
            }
            val others = mates(clue, ctx, cell)
            if (others.size > clue.value2 + 1) return true
            // Eine platzierte Begleitperson ohne passendes Merkmal macht den
            // Clue definitiv verletzt (Referenz violatedBy).
            return others.any { it != clue.other && !MurdokuTraits.matches(ctx.traitsOf(it), clue.other2, clue.value) }
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val named = personLabel(clue.other, ctx.victimPerson)
            val dirSuffix = if (clue.value3 > 0) {
                ClueResArg(R.string.murdoku_alone_dir, listOf(ClueResArg(ObjectCluePredicates.dirNameRes(clue.value3 - 1))))
            } else {
                ClueResArg(R.string.murdoku_alone_dir_suffix)
            }
            return if (clue.other2 == ATTR_GENDER) {
                val who = ClueResArg(
                    if (clue.value == GENDER_M) R.string.murdoku_gender_dat_pl_m else R.string.murdoku_gender_dat_pl_f
                )
                ClueDisplay(R.string.murdoku_clue_aw_gender, listOf(s, named, clue.value2, who, dirSuffix))
            } else {
                val attr = ClueResArg(MurdokuTraits.accusativePhraseRes(clue.other2, clue.value))
                ClueDisplay(R.string.murdoku_clue_aw_trait, listOf(s, named, clue.value2, attr, dirSuffix))
            }
        }
    }

    /**
     * ROOM_EXISTS (Referenz: roomExists) – im Gebiet des Verdächtigen steht eine
     * ANDERE Person (nie der Verdächtige, nie das Opfer) auf/neben einem Objekt
     * oder in einer Ecke/am Rand. Who: namentlich ([MurdokuClue.other]),
     * Merkmal ([MurdokuClue.other2]/[MurdokuClue.value]) oder beliebig.
     * [MurdokuClue.value2]: 0 = auf Objekt, 1 = neben Objekt, 2 = Ecke, 3 = Rand.
     */
    object RoomExists : TraitPredicate {
        private fun othersInRoom(clue: MurdokuClue, ctx: EvalContext, cell: Int): List<Int> {
            val region = ctx.regions[cell]
            return (1..ctx.size).filter { p ->
                p != clue.suspect && p != ctx.victimPerson &&
                    ctx.cellOf(p).let { it >= 0 && ctx.regions[it] == region }
            }
        }

        private fun matchesWho(clue: MurdokuClue, ctx: EvalContext, p: Int): Boolean =
            // Referenz: eine namentliche Person ÜBERSCHREIBT das Merkmal
            // („person set → must be that suspect; else attribute; else anyone“).
            if (clue.other != 0) p == clue.other
            else clue.other2 == 0 || MurdokuTraits.matches(ctx.traitsOf(p), clue.other2, clue.value)

        /** [pc] = Zelle der geprueften Person. */
        private fun relationOk(clue: MurdokuClue, ctx: EvalContext, pc: Int): Boolean {
            if (pc !in ctx.objects.indices) return false
            return when (clue.value2) {
                0 -> ctx.hasObjectType(pc, clue.value3)
                1 -> ClueSemantics.besideObjectOfType(pc, clue.value3, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
                2 -> MurdokuGeometry.isCorner(pc, ctx.width, ctx.height, ctx.regions)
                3 -> MurdokuGeometry.isAtWall(pc, ctx.width, ctx.height, ctx.regions)
                // Referenz: RoomExistsClue.positionCells – Fenster/Tuer (Board-Features)
                4 -> ctx.features.hasWindow(pc)
                5 -> ctx.features.hasDoor(pc)
                else -> false
            }
        }

        /**
         * Referenz: RoomExistsClue.candidateCells – der Verdächtige kommt nur
         * in Gebieten infrage, die mindestens einen qualifizierenden Platz
         * bieten (auf/neben dem Objekt bzw. Ecke/Wand/Fenster/Tür).
         */
        override fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> {
            if (!ctx.objectsPresent) return super.candidateCells(clue, ctx)
            fun occupiable(c: Int) = ctx.topOrGroundAt(c).let { t ->
                t == 0 || MurdokuObject.entries[t - 1].walkable
            }
            val spots: List<Int> = when (clue.value2) {
                0 -> ctx.objects.indices.filter { ctx.hasObjectType(it, clue.value3) && occupiable(it) }
                1 -> ctx.objects.indices.filter {
                    occupiable(it) &&
                        ClueSemantics.besideObjectOfType(it, clue.value3, ctx.width, ctx.height, ctx.regions, ctx.objects, ctx.ground)
                }
                else -> ctx.objects.indices.filter { occupiable(it) && relationOk(clue, ctx, it) }
            }
            val rooms = spots.mapTo(HashSet()) { ctx.regions[it] }
            return ctx.objects.indices.filterTo(HashSet()) { occupiable(it) && ctx.regions[it] in rooms }
        }

        override fun fixedCandidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int>? =
            if (ctx.objectsPresent) candidateCells(clue, ctx) else null

        override fun holdsTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            if (clue.value2 <= 1 && clue.value3 <= 0) return false
            return othersInRoom(clue, ctx, cell).any { p ->
                matchesWho(clue, ctx, p) && relationOk(clue, ctx, ctx.cellOf(p))
            }
        }

        override fun violatedTrait(clue: MurdokuClue, ctx: EvalContext, cell: Int): Boolean {
            if (clue.value2 <= 1 && clue.value3 <= 0) return true
            // Definitiv erst, wenn jede andere Person platziert ist und keine passt
            val allPlaced = (1..ctx.size).all { p ->
                p == clue.suspect || p == ctx.victimPerson || ctx.cellOf(p) >= 0
            }
            if (!allPlaced) return false
            return (1..ctx.size).none { p ->
                p != clue.suspect && p != ctx.victimPerson &&
                    ctx.cellOf(p).let { it >= 0 && ctx.regions[it] == ctx.regions[cell] } &&
                    matchesWho(clue, ctx, p) && relationOk(clue, ctx, ctx.cellOf(p))
            }
        }

        override fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay {
            val s = personLabel(clue.suspect, ctx.victimPerson)
            val objectName = if (clue.value2 <= 1) ctx.objectNameOf(clue.value3) else ""
            val templates = when {
                clue.other != 0 -> listOf(
                    R.string.murdoku_clue_re_on_person, R.string.murdoku_clue_re_near_person,
                    R.string.murdoku_clue_re_corner_person, R.string.murdoku_clue_re_wall_person,
                    R.string.murdoku_clue_re_window_person, R.string.murdoku_clue_re_door_person
                )
                clue.other2 != 0 -> listOf(
                    R.string.murdoku_clue_re_on_attr, R.string.murdoku_clue_re_near_attr,
                    R.string.murdoku_clue_re_corner_attr, R.string.murdoku_clue_re_wall_attr,
                    R.string.murdoku_clue_re_window_attr, R.string.murdoku_clue_re_door_attr
                )
                else -> listOf(
                    R.string.murdoku_clue_re_on, R.string.murdoku_clue_re_near,
                    R.string.murdoku_clue_re_corner, R.string.murdoku_clue_re_wall,
                    R.string.murdoku_clue_re_window, R.string.murdoku_clue_re_door
                )
            }
            val template = templates[clue.value2.coerceIn(0, 5)]
            return when {
                clue.other != 0 -> ClueDisplay(template, listOf(s, 0, personLabel(clue.other, ctx.victimPerson), objectName))
                clue.other2 != 0 -> ClueDisplay(
                    template,
                    listOf(s, 0, ClueResArg(MurdokuTraits.dativPhraseRes(clue.other2, clue.value)), objectName)
                )
                else -> ClueDisplay(template, listOf(s, 0, objectName))
            }
        }
    }
}
