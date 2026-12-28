package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.logic.murdoku.MurdokuInstances
import de.example.sudoku.logic.murdoku.rules.ClueFamilies
import de.example.sudoku.logic.murdoku.rules.ClueFamily
import de.example.sudoku.model.Difficulty
import de.example.sudoku.logic.murdoku.clues.ClueSemantics
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.logic.murdoku.clues.ObjectCluePredicates
import de.example.sudoku.model.MurdokuClueType

/**
 * Erzeugt und wählt die Hinweise (Clues) eines Murdoku-Levels.
 * Vorgehen: pro Verdächtigem alle Clues, die in der Lösung wahr sind
 * (geprüft mit [MurdokuClueEval.holds]), dann je nach Schwierigkeit
 * einer davon auswählen.
 */
internal object MurdokuClueGen {

    // Single Source of Truth für Typ-Gruppen und Familien siehe [ClueFamilies] (Konzept §9.1)
    private val ABSOLUTE_TYPES get() = ClueFamilies.ABSOLUTE_TYPES
    private val RELATIONAL_SIMPLE get() = ClueFamilies.RELATIONAL_SIMPLE_TYPES
    private val RELATIONAL_HARD get() = ClueFamilies.RELATIONAL_HARD_TYPES
    private val COMPLEX_TYPES get() = ClueFamilies.COMPLEX_TYPES

    /**
     * Rang pro Clue-Typ fürs Pruning: höher = wird zuerst entfernt.
     * EASY/MEDIUM halten absolute/einfache Clues (werden zuletzt entfernt),
     * HARD/VERY_HARD halten komplexe Clues.
     */
    fun removalRank(difficulty: Difficulty): Map<MurdokuClueType, Int> {
        val (absRank, simpleRank, hardRank, complexRank) = when (difficulty) {
            Difficulty.EASY -> listOf(0, 1, 2, 3)
            Difficulty.MEDIUM -> listOf(0, 1, 2, 3)
            Difficulty.HARD -> listOf(3, 2, 1, 0)
            Difficulty.VERY_HARD -> listOf(3, 2, 1, 0)
        }
        return (ABSOLUTE_TYPES.map { it to absRank } +
            RELATIONAL_SIMPLE.map { it to simpleRank } +
            RELATIONAL_HARD.map { it to hardRank } +
            COMPLEX_TYPES.map { it to complexRank }).toMap()
    }

    /**
     * Alle Clues des Verdächtigen [suspect], die in der Lösung [solution] wahr sind.
     * [solution]: values[cell] = Person (1..size); [victimPerson] ist das Opfer.
     */
    fun candidatesFor(
        suspect: Int,
        solution: IntArray,
        size: Int,
        regions: IntArray,
        victimPerson: Int,
        objects: IntArray,
        rng: MurdokuRng,
        attributes: IntArray = IntArray(0),
        features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE
    ): List<MurdokuClue> {
        val cell = solution.indexOf(suspect)
        val victimCell = solution.indexOf(victimPerson)
        if (cell < 0 || victimCell < 0) return emptyList()
        val r = MurdokuGeometry.rowOf(cell, size)
        val c = MurdokuGeometry.colOf(cell, size)
        val myRegion = regions[cell]

        val raw = mutableListOf<MurdokuClue>()
        // Absolute Clues
        raw += MurdokuClue(suspect, MurdokuClueType.IN_ROW, value = r)
        raw += MurdokuClue(suspect, MurdokuClueType.IN_COL, value = c)
        if (r == 0) raw += MurdokuClue(suspect, MurdokuClueType.TOP_ROW)
        if (r == size - 1) raw += MurdokuClue(suspect, MurdokuClueType.BOTTOM_ROW)
        if (c == 0) raw += MurdokuClue(suspect, MurdokuClueType.FIRST_COL)
        if (c == size - 1) raw += MurdokuClue(suspect, MurdokuClueType.LAST_COL)
        raw += MurdokuClue(suspect, MurdokuClueType.IN_AREA, other = myRegion)
        // „(nicht) allein in Raum X“ als EIN Clue (Referenz: inRoom + occupancy)
        val inRoomCount = countInRegion(solution, regions, size, myRegion)
        raw += MurdokuClue(
            suspect, MurdokuClueType.IN_AREA, other = myRegion,
            value2 = if (inRoomCount == 1) 0 else 1
        )
        // „nicht allein im Raum“ (Referenz: notAlone) – ab 2 Personen im Gebiet (Opfer zählt)
        if (inRoomCount > 1) raw += MurdokuClue(suspect, MurdokuClueType.NOT_ALONE)
        for (region in regions.distinct()) {
            if (region != myRegion) raw += MurdokuClue(suspect, MurdokuClueType.NOT_IN_AREA, other = region)
        }
        if (MurdokuGeometry.isCorner(cell, size, size, regions)) raw += MurdokuClue(suspect, MurdokuClueType.CORNER)
        else raw += MurdokuClue(suspect, MurdokuClueType.NOT_CORNER)
        if (MurdokuGeometry.isAtWall(cell, size, size, regions)) raw += MurdokuClue(suspect, MurdokuClueType.EDGE)
        // Fenster/Türen (Referenz: nearWindow/uniqueNearWindow, nearDoor/uniqueNearDoor)
        if (features.hasWindow(cell)) {
            raw += MurdokuClue(suspect, MurdokuClueType.NEAR_WINDOW)
            raw += MurdokuClue(suspect, MurdokuClueType.UNIQUE_NEAR_WINDOW)
        }
        if (features.hasDoor(cell)) {
            raw += MurdokuClue(suspect, MurdokuClueType.NEAR_DOOR)
            raw += MurdokuClue(suspect, MurdokuClueType.UNIQUE_NEAR_DOOR)
        }
        // inside/outside nur, wenn das Brett Innen- UND Außen-Gebiete mischt (Referenz)
        val anyOutside = (0 until size * size).any { features.isOutsideRegion(regions[it]) }
        val anyInside = (0 until size * size).any { !features.isOutsideRegion(regions[it]) }
        if (anyOutside && anyInside) {
            val outside = features.isOutsideRegion(myRegion)
            raw += MurdokuClue(suspect, if (outside) MurdokuClueType.OUTSIDE else MurdokuClueType.INSIDE)
            raw += MurdokuClue(suspect, if (outside) MurdokuClueType.UNIQUE_OUTSIDE else MurdokuClueType.UNIQUE_INSIDE)
            for (other in 1..size) {
                if (other == suspect || other == victimPerson) continue
                val oc = solution.indexOf(other)
                if (oc < 0) continue
                if (features.isOutsideRegion(regions[oc]) != outside) {
                    raw += MurdokuClue(suspect, MurdokuClueType.INSIDE_XOR, other = other)
                }
            }
        }
        // Opfer-relative Clues (NEXT_TO_VICTIM/NOT_NEXT_TO_VICTIM/NOT_AREA_OF_VICTIM)
        // werden NICHT mehr angeboten – die Referenz kennt keine (das Opfer ist dort
        // eine sichtbare feste Groesse, keine Clue-Referenz). Die Praedikate bleiben
        // fuer gebuendelte Alt-Level im Modell.
        // NOT_IN_ROW_OF_VICTIM / NOT_IN_COL_OF_VICTIM weglassen: wegen „eine Person pro
        // Zeile/Spalte“ steht nie jemand in der Zeile/Spalte des Opfers – der Clue wäre
        // immer wahr und damit inhaltslos.

        // Relationale Clues gegen die übrigen Personen
        for (other in 1..size) {
            if (other == suspect || other == victimPerson) continue
            val oc = solution.indexOf(other)
            if (oc < 0) continue
            val or = MurdokuGeometry.rowOf(oc, size)
            val ocCol = MurdokuGeometry.colOf(oc, size)
            if (MurdokuGeometry.beside(cell, oc, size, regions)) raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO, other = other)
            if (regions[cell] == regions[oc]) raw += MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS, other = other)
            else raw += MurdokuClue(suspect, MurdokuClueType.DIFF_AREA_FROM, other = other)
            if (r < or) raw += MurdokuClue(suspect, MurdokuClueType.NORTH_OF, other = other)
            if (r > or) raw += MurdokuClue(suspect, MurdokuClueType.SOUTH_OF, other = other)
            if (c < ocCol) raw += MurdokuClue(suspect, MurdokuClueType.WEST_OF, other = other)
            if (c > ocCol) raw += MurdokuClue(suspect, MurdokuClueType.EAST_OF, other = other)
            // Diagonalen (Referenz: DIRS8 – der Wahrheits-Filter unten haelt die wahren)
            if (r < or && c > ocCol) raw += MurdokuClue(suspect, MurdokuClueType.NE_OF, other = other)
            if (r > or && c > ocCol) raw += MurdokuClue(suspect, MurdokuClueType.SE_OF, other = other)
            if (r > or && c < ocCol) raw += MurdokuClue(suspect, MurdokuClueType.SW_OF, other = other)
            if (r < or && c < ocCol) raw += MurdokuClue(suspect, MurdokuClueType.NW_OF, other = other)
            raw += MurdokuClue(suspect, MurdokuClueType.EXACT_ROW_OFFSET, other = other, value = r - or)
            raw += MurdokuClue(suspect, MurdokuClueType.EXACT_COL_OFFSET, other = other, value = c - ocCol)
            if (kotlin.math.abs(r - or) == kotlin.math.abs(c - ocCol)) {
                raw += MurdokuClue(suspect, MurdokuClueType.SAME_DIAGONAL, other = other)
            }
            if (regions[cell] == regions[oc] && countInRegion(solution, regions, size, myRegion) == 2) {
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA_WITH, other = other)
            }
        }
        if (countInRegion(solution, regions, size, myRegion) == 1) {
            raw += MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA, other = myRegion)
        }
        // Gebiets-Clues: exakte Personenzahl pro Gebiet
        for (region in regions.distinct()) {
            val count = countInRegion(solution, regions, size, region)
            raw += MurdokuClue(suspect, MurdokuClueType.COUNT_IN_AREA, other = region, value = count, value2 = count)
        }
        // Objekt-Clues – ausschliesslich TYBASIERT wie im Referenzprojekt
        // (candidatesFor: onObject, nearObject, nearObjectAny, sameLineAsObject,
        // directionFromObject). Niemals Koordinaten-Anker: Die Referenz lehnt
        // „(Z7/S6)“-Kachel-Anker ausdruecklich ab (Generator.ts: „a repeated
        // object would need a (Z7/S6) anchor coordinate, which reads badly“) –
        // NEXT_TO_OBJECT (Zell-Index) und NEXT_TO_OBJECT_AT (Anker mit Koordinate)
        // werden daher nicht mehr angeboten.
        if (objects.size == size * size) {
            val typeCount = HashMap<Int, Int>()
            for (t in objects) if (t != 0) typeCount[t] = (typeCount[t] ?: 0) + 1
            val myType = objects[cell]
            if (myType != 0) {
                raw += MurdokuClue(suspect, MurdokuClueType.ON_OBJECT, other = myType)
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_ON_OBJECT, other = myType)
            }
            // neben: Typ-Menge statt Zell-Schleife (nearObject je Typ, nicht je Kachel)
            val nearTypes = sortedSetOf<Int>()
            for (oc in 0 until size * size) {
                val t = objects[oc]
                if (t == 0) continue
                // „nicht auf X“ nur fuer begehbare Typen (Referenz: standableTypes –
                // nicht begehbare Objekte sind nie besetzt, der Clue waere leer).
                if (myType != t && MurdokuObject.entries[t - 1].walkable) {
                    raw += MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = t)
                }
                if (MurdokuGeometry.beside(cell, oc, size, regions)) nearTypes.add(t)
                else raw += MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = t)
            }
            for (t in nearTypes) {
                raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = t)
                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = t)
            }
            // nearObjectAny: Paare nebenstehender Typen (Referenz bietet jedes
            // Paar an; die volle Menge entfaellt – unser Praedikat kennt zwei Typen).
            val nearList = nearTypes.toList()
            for (i in nearList.indices) {
                for (j in i + 1 until nearList.size) {
                    raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = nearList[i], value = nearList[j])
                }
            }
            // Referenz: nearObjectAny mit der VOLLEN Menge ab 3 Typen
            if (nearList.size >= 3) {
                raw += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, types = nearList)
            }
            // sameRoomAsObject (Referenz): Gebiet des Verdaechtigen enthaelt den Typ;
            // alone-Variante nur, wenn sonst niemand (Opfer eingeschlossen) im Gebiet steht.
            // Negation fuer jeden Typ, der auf dem Brett vorkommt, aber NICHT im eigenen Gebiet.
            val roomTypes = sortedSetOf<Int>()
            val boardTypes = sortedSetOf<Int>()
            for (i in 0 until size * size) {
                val t = objects[i]
                if (t == 0) continue
                boardTypes.add(t)
                if (regions[i] == myRegion) roomTypes.add(t)
            }
            val aloneInRoom = countInRegion(solution, regions, size, myRegion) == 1
            for (t in roomTypes) {
                raw += MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS_OBJECT, other = t)
                if (aloneInRoom) raw += MurdokuClue(suspect, MurdokuClueType.SAME_AREA_AS_OBJECT, other = t, value2 = 1)
            }
            for (t in boardTypes) {
                if (t !in roomTypes) raw += MurdokuClue(suspect, MurdokuClueType.NOT_SAME_AREA_AS_OBJECT, other = t)
            }
            // sameLineAsObject + directionFromObject (Referenz) – degenerierte
            // Formen aussortieren: Eine Kandidatenmenge in EINER Zeile oder Spalte
            // ist ein getarnter Zeilen-/Spalten-Clue (Referenz: collapsesToLine).
            val victimCellIdx = solution.indexOf(victimPerson)
            fun collapsesToLine(clue: MurdokuClue): Boolean {
                val cells = MurdokuClueEval.candidateCells(
                    clue, solution, size, regions, victimCellIdx, objects,
                    personCell = null, victimPerson = victimPerson
                )
                if (cells.isEmpty()) return false
                val rows = cells.mapTo(mutableSetOf()) { MurdokuGeometry.rowOf(it, size) }
                val cols = cells.mapTo(mutableSetOf()) { MurdokuGeometry.colOf(it, size) }
                return rows.size == 1 || cols.size == 1
            }
            // Raum-Qualifier wie die Referenz: 'same'/'other' tragen bereits eine
            // Gebiets-Einschraenkung und sind nie eine bloße Linie; nur fuer 'any'
            // greift der collapsesToLine-Filter (Referenz: keep(room, json)).
            for ((t, count) in typeCount) {
                for (line in listOf(1, 2, 3)) {
                    for (qual in listOf(0, 1, 2)) {
                        val clue = MurdokuClue(suspect, MurdokuClueType.SAME_LINE_AS_OBJECT, other = t, value = line, other2 = qual)
                        if (qual != 0 || !collapsesToLine(clue)) raw += clue
                    }
                }
                // Negierte Formen (Referenz: not(sameLineAsObject)/not(directionFromObject)) –
                // NUR bei eindeutiger Instanz (Referenz-Regel gegen „(Z/S)“-Anker) und nur,
                // wenn der POSITIVE Clue nicht zu einer Linie kollabiert.
                if (count == 1) {
                    for (line in 1..3) {
                        val inner = MurdokuClue(suspect, MurdokuClueType.SAME_LINE_AS_OBJECT, other = t, value = line)
                        if (!collapsesToLine(inner)) {
                            raw += MurdokuClue(suspect, MurdokuClueType.NOT_SAME_LINE_AS_OBJECT, other = t, value = line)
                        }
                    }
                    for (dir in 0..7) {
                        val inner = MurdokuClue(suspect, MurdokuClueType.DIRECTION_FROM_OBJECT, other = t, value = dir)
                        if (!collapsesToLine(inner)) {
                            raw += MurdokuClue(suspect, MurdokuClueType.NOT_DIRECTION_FROM_OBJECT, other = t, value = dir)
                        }
                    }
                }
                // directionFromObject: EINDEUTIGE Instanz -> „von einem“ (Referenz:
                // ∃, weil ∃≡∀); mehrere Instanzen -> nur die ∀-Form „von jedem“.
                val every = count > 1
                for (dir in 0..7) {
                    for (qual in listOf(0, 1, 2)) {
                        val clue = MurdokuClue(
                            suspect, MurdokuClueType.DIRECTION_FROM_OBJECT, other = t, value = dir,
                            value2 = if (every) 1 else 0, other2 = qual
                        )
                        if (qual != 0 || !collapsesToLine(clue)) raw += clue
                    }
                }
                // „neben demselben Objekt wie …“ (Referenz: besideSameObject) – nur,
                // wenn der Verdächtige neben dem Typ steht (cellsNearObject: auf dem
                // Objekt gilt nicht als daneben). Jeder Mate (irgendjemand / namentlich /
                // Merkmal) ohne UND mit jeder der 8 Richtungen – der Wahrheits-Filter
                // behält nur die in der Lösung wahren.
                if (ClueSemantics.besideObjectOfType(cell, t, size, size, regions, objects)) {
                    val mateWhos = mutableListOf<MurdokuClue>()
                    mateWhos += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 0, other2 = 0, value = t)
                    for (mate in 1..size) {
                        if (mate == suspect || mate == victimPerson) continue
                        mateWhos += MurdokuClue(suspect, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = mate, value = t)
                    }
                    if (attributes.size == size + 1) {
                        val attrPairs = listOf(
                            MurdokuTraits.ATTR_GENDER to MurdokuTraits.GENDER_M,
                            MurdokuTraits.ATTR_GENDER to MurdokuTraits.GENDER_F,
                            MurdokuTraits.ATTR_BEARD to 1,
                            MurdokuTraits.ATTR_GLASSES to 1,
                            MurdokuTraits.ATTR_BALD to 1
                        )
                        for ((attr, value) in attrPairs) {
                            // usableTrait wie die Referenz: Gender immer; andere Merkmale
                            // nur, wenn ein VERDÄCHTIGER (nicht das Opfer) sie trägt.
                            val usable = attr == MurdokuTraits.ATTR_GENDER ||
                                (1..size).any { p ->
                                    p != victimPerson && MurdokuTraits.matches(attributes[p], attr, value)
                                }
                            if (usable) {
                                mateWhos += MurdokuClue(
                                    suspect, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
                                    other = 0, other2 = attr, value2 = value, value = t
                                )
                            }
                        }
                    }
                    for (mate in mateWhos) {
                        raw += mate
                        for (dir in 0..7) {
                            raw += mate.copy(value3 = dir + 1)
                        }
                    }
                }
            }
        }

        // --- Merkmals-Clues (Referenz: directionFromAttr, roomAttribute,
        // roomCompanion, aloneWith, roomExists) – nur mit Merkmals-Daten. ---
        if (attributes.size == size + 1) {
            // usableTrait wie die Referenz: Ein VERDÄCHTIGER muss das Merkmal tragen
            // (der Spieler sieht die Looks); bei Nicht-Gender-Merkmalen darf das
            // Opfer es NICHT tragen (dessen Looks sind versteckt).
            fun usable(attr: Int, value: Int): Boolean {
                val has = (1..size).any {
                    it != victimPerson && MurdokuTraits.matches(attributes[it], attr, value)
                }
                if (!has) return false
                return attr == MurdokuTraits.ATTR_GENDER ||
                    !MurdokuTraits.matches(attributes[victimPerson], attr, value)
            }

            val othersInRoom = (1..size).filter {
                it != suspect && it != victimPerson &&
                    solution.indexOf(it).let { sc -> sc >= 0 && regions[sc] == myRegion }
            }

            // directionFromAttr (Referenz: attrDirPairs – Gender und Boolesche; das
            // Opfer zählt als Matcher).
            val dirPairs = listOf(
                MurdokuTraits.ATTR_GENDER to MurdokuTraits.GENDER_M,
                MurdokuTraits.ATTR_GENDER to MurdokuTraits.GENDER_F,
                MurdokuTraits.ATTR_BEARD to 1,
                MurdokuTraits.ATTR_GLASSES to 1,
                MurdokuTraits.ATTR_BALD to 1
            )
            for ((attr, value) in dirPairs) {
                if (!usable(attr, value)) continue
                val matchers = (1..size)
                    .filter { it != suspect && MurdokuTraits.matches(attributes[it], attr, value) }
                if (matchers.isEmpty()) continue
                for (dir in 0..7) {
                    fun inDir(p: Int) = solution.indexOf(p).let { pc ->
                        pc >= 0 && ObjectCluePredicates.inDirection8(dir, pc, cell, size)
                    }
                    if (matchers.any { inDir(it) }) {
                        raw += MurdokuClue(suspect, MurdokuClueType.DIRECTION_FROM_ATTR, other = attr, value = value, value2 = dir, other2 = 0)
                    }
                    if (matchers.all { inDir(it) }) {
                        raw += MurdokuClue(suspect, MurdokuClueType.DIRECTION_FROM_ATTR, other = attr, value = value, value2 = dir, other2 = 1)
                    }
                }
            }

            // roomAttribute (Referenz: attrPairs + Haarfarben der Verdächtigen),
            // excludeSelf = 1 wie die Referenz („ein ANDERER …").
            val hairValues = (1..size)
                .filter { it != victimPerson }
                .map { MurdokuTraits.hairOf(attributes[it]) }
                .filter { it != 0 }
                .distinct()
            for ((attr, value) in dirPairs + hairValues.map { MurdokuTraits.ATTR_HAIR to it }) {
                if (!usable(attr, value)) continue
                for (q in listOf(0, 1, 2)) {
                    raw += MurdokuClue(suspect, MurdokuClueType.ROOM_ATTRIBUTE, other = attr, value = value, value2 = q, other2 = 1)
                }
            }

            // roomCompanion (Referenz): allein mit genau n weiteren VERDÄCHTIGEN,
            // alle mit dem Merkmal (Opfer zählt nie).
            if (othersInRoom.isNotEmpty()) {
                val n = othersInRoom.size
                val attrs = othersInRoom.map { attributes[it] }
                val g = MurdokuTraits.valueOf(attrs[0], MurdokuTraits.ATTR_GENDER)
                if (attrs.all { MurdokuTraits.valueOf(it, MurdokuTraits.ATTR_GENDER) == g }) {
                    raw += MurdokuClue(suspect, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_GENDER, value = g, value2 = n)
                }
                if (attrs.all { MurdokuTraits.hasBeard(it) }) {
                    raw += MurdokuClue(suspect, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BEARD, value = 1, value2 = n)
                }
                if (attrs.all { MurdokuTraits.hasGlasses(it) }) {
                    raw += MurdokuClue(suspect, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_GLASSES, value = 1, value2 = n)
                }
                if (attrs.all { MurdokuTraits.isBald(it) }) {
                    raw += MurdokuClue(suspect, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_BALD, value = 1, value2 = n)
                }
                val h = MurdokuTraits.hairOf(attrs[0])
                if (h != 0 && attrs.all { MurdokuTraits.hairOf(it) == h }) {
                    raw += MurdokuClue(suspect, MurdokuClueType.ROOM_COMPANION, other = MurdokuTraits.ATTR_HAIR, value = h, value2 = n)
                }
            }

            // aloneWith (Referenz): Opfer NICHT im Raum, >= 2 Raum-Genossen –
            // namentliche Person + Extras, die alle das Merkmal tragen; optional
            // eine der Extras in einer der 4 kardinalen Richtungen.
            if (regions[victimCell] != myRegion && othersInRoom.size >= 2) {
                for (named in othersInRoom) {
                    val extras = othersInRoom - named
                    if (extras.isEmpty()) continue
                    val eAttrs = extras.map { attributes[it] }
                    fun emitAloneWith(attr: Int, value: Int) {
                        raw += MurdokuClue(suspect, MurdokuClueType.ALONE_WITH, other = named, other2 = attr, value = value, value2 = extras.size, value3 = 0)
                        for (dir in 0..3) {
                            val anyDir = extras.any { e ->
                                solution.indexOf(e).let { ec -> ec >= 0 && ObjectCluePredicates.inDirection8(dir, cell, ec, size) }
                            }
                            if (anyDir) {
                                raw += MurdokuClue(suspect, MurdokuClueType.ALONE_WITH, other = named, other2 = attr, value = value, value2 = extras.size, value3 = dir + 1)
                            }
                        }
                    }
                    val eg = MurdokuTraits.valueOf(eAttrs[0], MurdokuTraits.ATTR_GENDER)
                    if (eAttrs.all { MurdokuTraits.valueOf(it, MurdokuTraits.ATTR_GENDER) == eg } && usable(MurdokuTraits.ATTR_GENDER, eg)) {
                        emitAloneWith(MurdokuTraits.ATTR_GENDER, eg)
                    }
                    if (eAttrs.all { MurdokuTraits.hasBeard(it) } && usable(MurdokuTraits.ATTR_BEARD, 1)) emitAloneWith(MurdokuTraits.ATTR_BEARD, 1)
                    if (eAttrs.all { MurdokuTraits.hasGlasses(it) } && usable(MurdokuTraits.ATTR_GLASSES, 1)) emitAloneWith(MurdokuTraits.ATTR_GLASSES, 1)
                    if (eAttrs.all { MurdokuTraits.isBald(it) } && usable(MurdokuTraits.ATTR_BALD, 1)) emitAloneWith(MurdokuTraits.ATTR_BALD, 1)
                    val eh = MurdokuTraits.hairOf(eAttrs[0])
                    if (eh != 0 && eAttrs.all { MurdokuTraits.hairOf(it) == eh } && usable(MurdokuTraits.ATTR_HAIR, eh)) {
                        emitAloneWith(MurdokuTraits.ATTR_HAIR, eh)
                    }
                }
            }

            // roomExists (Referenz): im Gebiet stand jemand (egal / namentlich / mit
            // Merkmal) auf/neben einem Objekt oder in einer Ecke/am Rand.
            for (other in othersInRoom) {
                val oc2 = solution.indexOf(other)
                if (oc2 < 0) continue
                val onType = objects[oc2]
                val nearTypes2 = sortedSetOf<Int>()
                for (nb in MurdokuGeometry.neighbors(oc2, size, size)) {
                    val t = objects[nb]
                    if (t != 0 && t != onType && regions[nb] == regions[oc2]) nearTypes2.add(t)
                }
                val places = mutableListOf<Pair<Int, Int>>() // (Relation, Objekttyp)
                if (onType != 0 && MurdokuObject.entries[onType - 1].walkable) places.add(0 to onType)
                for (t in nearTypes2) places.add(1 to t)
                if (MurdokuGeometry.isCorner(oc2, size, size, regions)) places.add(2 to 0)
                if (MurdokuGeometry.isAtWall(oc2, size, size, regions)) places.add(3 to 0)
                // Referenz-Generator: posList enthaelt auch Fenster/Tuer-Positionen
                if (features.hasWindow(oc2)) places.add(4 to 0)
                if (features.hasDoor(oc2)) places.add(5 to 0)
                if (places.isEmpty()) continue
                val attrOf = attributes[other]
                val whos = mutableListOf<Triple<Int, Int, Int>>() // (Person, Merkmal, Wert)
                whos.add(Triple(0, 0, 0)) // irgendjemand
                whos.add(Triple(0, MurdokuTraits.ATTR_GENDER, MurdokuTraits.valueOf(attrOf, MurdokuTraits.ATTR_GENDER)))
                if (MurdokuTraits.hasBeard(attrOf)) whos.add(Triple(0, MurdokuTraits.ATTR_BEARD, 1))
                if (MurdokuTraits.hasGlasses(attrOf)) whos.add(Triple(0, MurdokuTraits.ATTR_GLASSES, 1))
                if (MurdokuTraits.isBald(attrOf)) whos.add(Triple(0, MurdokuTraits.ATTR_BALD, 1))
                val oh = MurdokuTraits.hairOf(attrOf)
                if (oh != 0) whos.add(Triple(0, MurdokuTraits.ATTR_HAIR, oh))
                whos.add(Triple(other, 0, 0)) // die namentliche Person
                for ((whoPerson, attr, value) in whos) {
                    for ((relation, objType) in places) {
                        raw += MurdokuClue(
                            suspect, MurdokuClueType.ROOM_EXISTS,
                            other = whoPerson, other2 = attr, value = value,
                            value2 = relation, value3 = objType
                        )
                    }
                }
            }
        }

        // Nur Clues behalten, die in der Lösung tatsächlich wahr sind.
        return raw.filter {
            MurdokuClueEval.holds(
                it, solution, size, regions, victimCell, objects,
                victimPerson = victimPerson, attributes = attributes, features = features
            )
        }.let { valid ->
            // ANY_OF-Verknüpfung zweier gültiger Clues (für sehr schwere Level)
            if (valid.size >= 2) {
                val a = rng.pick(valid)
                val b = rng.pick(valid - a)
                valid + MurdokuClue(suspect, MurdokuClueType.ANY_OF, alternatives = listOf(a, b))
            } else valid
        }
    }

    private fun countInRegion(solution: IntArray, regions: IntArray, size: Int, region: Int): Int =
        (1..size).count { p -> solution.indexOf(p).let { it >= 0 && regions[it] == region } }

    /** Clue-Typen, die eine Achse exakt festlegen (Zeile oder Spalte) – „Line-Clues“. */
    val LINE_TYPES: Set<MurdokuClueType> get() = ClueFamilies.LINE_TYPES

    /** Clue-Typen, die eine Achse exakt pinnen (inkl. exakter Offset relativ zu einer Person). */
    val EXACT_AXIS_TYPES: Set<MurdokuClueType> get() = ClueFamilies.EXACT_AXIS_TYPES

    /**
     * Easy-Palette (analog EASY_ALLOWED_TYPES im Referenzprojekt): einfache,
     * für sich allein verständliche Clue-Typen – keine Richtungs-Offsets, keine
     * Diagonalen, keine Gebiets-Zählungen, keine ANY_OF-Verknüpfungen.
     * Objektseitig wie die Referenz: onObject, uniqueOnObject, nearObject und
     * deren Negationen, plus die Brett-Feature-Clues der Referenz (nearWindow,
     * uniqueNearWindow, nearDoor, inside, outside).
     */
    val EASY_ALLOWED_TYPES: Set<MurdokuClueType> =
        (ClueFamilies.ABSOLUTE_TYPES + ClueFamilies.RELATIONAL_SIMPLE_TYPES -
            MurdokuClueType.NEXT_TO_SAME_OBJECT_AS - MurdokuClueType.NOT_ALONE) + setOf(
            MurdokuClueType.ON_OBJECT, MurdokuClueType.ALONE_ON_OBJECT,
            MurdokuClueType.NOT_ON_OBJECT,
            MurdokuClueType.NEXT_TO_OBJECT_TYPE,
            MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE,
            MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE,
            // Referenz-Easy-Satz: Fenster/Türen/innen-außen (sofern vom Brett angeboten)
            MurdokuClueType.NEAR_WINDOW, MurdokuClueType.UNIQUE_NEAR_WINDOW,
            MurdokuClueType.NEAR_DOOR, MurdokuClueType.INSIDE, MurdokuClueType.OUTSIDE
        )

    /**
     * Blatt-Typen eines Clues (Referenz leafTypes): AND_OF flach, NOT_OF entpackt.
     */
    fun leafTypes(clue: MurdokuClue): List<MurdokuClueType> = ClueFamilies.leafTypes(clue)

    /** Referenz cappedFamilies: "line"/"direction" zusammenfassen, sonst Typname. */
    fun cappedFamilyOf(type: MurdokuClueType): String = ClueFamilies.cappedFamilyOf(type)

    /** Referenz familyCap: line/direction -> 1, sonst 2. */
    fun familyCapOf(family: String): Int = ClueFamilies.familyCapOf(family)

    /** Feine Familien-Zaehlung (Referenz famCounts) ueber die Blatt-Typen. */
    fun fineFamilyCounts(clues: List<MurdokuClue>): Map<String, Int> =
        ClueFamilies.fineFamilyCounts(clues)

    /** Ordnet einen Clue-Typ seiner Familie zu. */
    fun familyOf(type: MurdokuClueType): ClueFamily = ClueFamilies.familyOf(type)

    /** Zählt, wie oft jede Familie im Clue-Set vorkommt. */
    fun familyCounts(clues: List<MurdokuClue>): Map<ClueFamily, Int> = ClueFamilies.familyCounts(clues)

    /** true, wenn keine Familie öfter als [familyCapFor] vorkommt. */
    fun familyCapOk(clues: List<MurdokuClue>, suspectCount: Int): Boolean =
        ClueFamilies.familyCapOk(clues, suspectCount)

}
