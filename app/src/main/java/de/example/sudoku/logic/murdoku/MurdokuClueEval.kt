package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Zentrale Auswertung aller Murdoku-Clues gegen eine (vollständige oder partielle) Belegung.
 * [holds] prüft eine vollständige Belegung, [violated] nur die definitive Verletzung bei
 * Teilbelegung (für Solver-Pruning und Prüfungen). Räumliche Semantik siehe [MurdokuClueType].
 */
internal object MurdokuClueEval {

    fun holds(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray = IntArray(0),
        personCell: IntArray? = null,
        victimPerson: Int = 0
    ): Boolean {
        fun cellOf(person: Int): Int = personCell?.get(person) ?: values.indexOf(person)
        val cell = cellOf(clue.suspect)
        if (cell < 0) return false
        // Bewegliches Opfer (Issue #57): victimPerson > 0 wertet opfer-relative Clues
        // gegen die AKTUELLE Opferzelle aus; unplatziert (-1) ist der Clue weder
        // erfüllt noch definitiv verletzt. victimPerson = 0 = altes Fix-Modell.
        val vc = if (victimPerson in 1..size) cellOf(victimPerson) else victimCell
        // Opfer noch nicht gesetzt: Opfer-Clues sind weder erfüllt noch definitiv verletzt.
        val victimKnown = vc in regions.indices
        return when (clue.type) {
            MurdokuClueType.ANY_OF -> clue.alternatives.isNotEmpty() &&
                clue.alternatives.any { holds(it, values, size, regions, victimCell, objects, personCell, victimPerson) }
            MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE -> objects.size == values.size &&
                !nextToObjectType(cell, clue, size, regions, objects)
            MurdokuClueType.NOT_CORNER -> !MurdokuGeometry.isCorner(cell, size)
            MurdokuClueType.IN_ROW -> MurdokuGeometry.rowOf(cell, size) == clue.value
            MurdokuClueType.IN_COL -> MurdokuGeometry.colOf(cell, size) == clue.value
            MurdokuClueType.TOP_ROW -> MurdokuGeometry.rowOf(cell, size) == 0
            MurdokuClueType.BOTTOM_ROW -> MurdokuGeometry.rowOf(cell, size) == size - 1
            MurdokuClueType.FIRST_COL -> MurdokuGeometry.colOf(cell, size) == 0
            MurdokuClueType.LAST_COL -> MurdokuGeometry.colOf(cell, size) == size - 1
            MurdokuClueType.IN_AREA -> regions[cell] == clue.other
            MurdokuClueType.NOT_IN_AREA -> regions[cell] != clue.other
            MurdokuClueType.SAME_AREA_AS -> {
                val o = cellOf(clue.other)
                o >= 0 && regions[cell] == regions[o]
            }
            MurdokuClueType.DIFF_AREA_FROM -> {
                val o = cellOf(clue.other)
                o >= 0 && regions[cell] != regions[o]
            }
            MurdokuClueType.NOT_AREA_OF_VICTIM -> victimKnown && regions[cell] != regions[vc]
            MurdokuClueType.NOT_IN_ROW_OF_VICTIM -> victimKnown &&
                MurdokuGeometry.rowOf(cell, size) != MurdokuGeometry.rowOf(vc, size)
            MurdokuClueType.NOT_IN_COL_OF_VICTIM -> victimKnown &&
                MurdokuGeometry.colOf(cell, size) != MurdokuGeometry.colOf(vc, size)
            MurdokuClueType.ALONE_IN_AREA -> personsInRegion(values, regions, regions[cell]).let { people ->
                people.count { it != clue.suspect } == 0
            }
            MurdokuClueType.ALONE_IN_AREA_WITH -> {
                val o = cellOf(clue.other)
                o >= 0 && regions[cell] == regions[o] &&
                    personsInRegion(values, regions, regions[cell]).size == 2
            }
            MurdokuClueType.NEXT_TO -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.beside(cell, o, size, regions)
            }
            MurdokuClueType.NEXT_TO_VICTIM -> victimKnown && MurdokuGeometry.beside(cell, vc, size, regions)
            MurdokuClueType.NOT_NEXT_TO_VICTIM -> victimKnown && !MurdokuGeometry.beside(cell, vc, size, regions)
            MurdokuClueType.NEXT_TO_OBJECT -> objects.size == values.size &&
                besideObjectOfType(cell, objects[clue.other], size, regions, objects)
            MurdokuClueType.NEXT_TO_OBJECT_TYPE -> objects.size == values.size &&
                nextToObjectType(cell, clue, size, regions, objects)
            MurdokuClueType.ON_OBJECT -> objects.size == values.size && objects[cell] == clue.other
            MurdokuClueType.NOT_ON_OBJECT -> objects.size == values.size && objects[cell] != clue.other
            MurdokuClueType.ALONE_ON_OBJECT -> objects.size == values.size &&
                objects[cell] == clue.other &&
                personsOnObjectType(values, objects, clue.other).count { it != clue.suspect } == 0
            MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE -> objects.size == values.size &&
                nextToObjectType(cell, clue, size, regions, objects) &&
                personsNextToObjectType(values, objects, clue, size, regions).count { it != clue.suspect } == 0
            MurdokuClueType.NORTH_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.rowOf(cell, size) < MurdokuGeometry.rowOf(o, size)
            }
            MurdokuClueType.SOUTH_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.rowOf(cell, size) > MurdokuGeometry.rowOf(o, size)
            }
            MurdokuClueType.EAST_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.colOf(cell, size) > MurdokuGeometry.colOf(o, size)
            }
            MurdokuClueType.WEST_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.colOf(cell, size) < MurdokuGeometry.colOf(o, size)
            }
            MurdokuClueType.EXACT_ROW_OFFSET -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.rowOf(cell, size) - MurdokuGeometry.rowOf(o, size) == clue.value
            }
            MurdokuClueType.EXACT_COL_OFFSET -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.colOf(cell, size) - MurdokuGeometry.colOf(o, size) == clue.value
            }
            MurdokuClueType.SAME_DIAGONAL -> {
                val o = cellOf(clue.other)
                if (o < 0) return false
                val dr = MurdokuGeometry.rowOf(cell, size) - MurdokuGeometry.rowOf(o, size)
                val dc = MurdokuGeometry.colOf(cell, size) - MurdokuGeometry.colOf(o, size)
                dr != 0 && dr * dr == dc * dc
            }
            MurdokuClueType.COUNT_IN_AREA -> {
                val count = personsInRegion(values, regions, clue.other).size
                count >= clue.value && (clue.value2 < 0 || count <= clue.value2)
            }
            MurdokuClueType.COUNT_OBJECT_IN_AREA ->
                objects.size == values.size &&
                    (0 until values.size).count { regions[it] == clue.other && objects[it] == clue.value } >= clue.value2.coerceAtLeast(1)
            MurdokuClueType.CORNER -> MurdokuGeometry.isCorner(cell, size)
            MurdokuClueType.EDGE -> MurdokuGeometry.isEdge(cell, size)
            MurdokuClueType.NEXT_TO_OBJECT_AT -> objects.size == values.size &&
                objects[clue.other] != 0 &&
                MurdokuGeometry.beside(cell, clue.other, size, regions)
            MurdokuClueType.NEXT_TO_EVERY_OBJECT -> objects.size == values.size &&
                besideEveryObjectOfType(cell, clue.other, size, regions, objects)
            MurdokuClueType.NEXT_TO_SAME_OBJECT_AS -> {
                val o = cellOf(clue.other)
                objects.size == values.size && o >= 0 &&
                    besideSameInstanceOf(cell, o, clue.value, size, regions, objects)
            }
        }
    }

    /**
     * true, wenn der Clue angesichts der Teilbelegung definitiv verletzt ist.
     * Ist der Verdächtige noch nicht platziert, kann nichts definitiv verletzt sein.
     * Ist die Bezugsperson noch nicht platziert, ist ein relationaler Clue ebenfalls
     * noch nicht verletzbar.
     */
    fun violated(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        victimCell: Int,
        objects: IntArray = IntArray(0),
        personCell: IntArray? = null,
        victimPerson: Int = 0
    ): Boolean {
        fun cellOf(person: Int): Int = personCell?.get(person) ?: values.indexOf(person)
        // Bewegliches Opfer (Issue #57): Auswertung gegen die aktuelle Opferzelle,
        // unplatziert (-1) = nicht definitiv verletzt. victimPerson = 0 = Fix-Modell.
        val vc = if (victimPerson in 1..size) cellOf(victimPerson) else victimCell
        // Disjunktionen sind verletzt, wenn ALLE Alternativen definitiv verletzt sind.
        if (clue.type == MurdokuClueType.ANY_OF) {
            return clue.alternatives.isNotEmpty() &&
                clue.alternatives.all { violated(it, values, size, regions, victimCell, objects, personCell, victimPerson) }
        }
        // Mengen-Clues hängen nicht von der eigenen Zelle des Verdächtigen ab und
        // können schon bei Teilbelegung definitiv verletzt sein.
        when (clue.type) {
            MurdokuClueType.COUNT_IN_AREA -> {
                val count = personsInRegion(values, regions, clue.other).size
                val placedTotal = values.count { it != 0 }
                val unplaced = size - placedTotal
                return (clue.value2 >= 0 && count > clue.value2) || (count + unplaced < clue.value)
            }
            MurdokuClueType.COUNT_OBJECT_IN_AREA ->
                return objects.size == values.size &&
                    (0 until values.size).count { regions[it] == clue.other && objects[it] == clue.value } < clue.value2.coerceAtLeast(1)
            // "Einzige Person neben Objekt-Typ": sobald eine ANDERE Person neben dem Objekt-Typ
            // steht, ist der Clue definitiv verletzt (egal, ob der Verdächtige schon steht);
            // steht der Verdächtige selbst nicht neben dem Objekt-Typ, ebenfalls verletzt.
            MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE -> {
                if (objects.size != values.size) return false
                if (personsNextToObjectType(values, objects, clue, size, regions).any { it != clue.suspect }) return true
                val c = cellOf(clue.suspect)
                return c >= 0 && !nextToObjectType(c, clue, size, regions, objects)
            }
            else -> {}
        }
        val cell = cellOf(clue.suspect)
        if (cell < 0) return false
        // Opfer noch nicht gesetzt: Opfer-Clues sind nicht definitiv verletzt.
        val victimKnown = vc in regions.indices
        return when (clue.type) {
            MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE -> objects.size == values.size &&
                nextToObjectType(cell, clue, size, regions, objects)
            MurdokuClueType.NOT_CORNER -> MurdokuGeometry.isCorner(cell, size)
            MurdokuClueType.IN_ROW -> MurdokuGeometry.rowOf(cell, size) != clue.value
            MurdokuClueType.IN_COL -> MurdokuGeometry.colOf(cell, size) != clue.value
            MurdokuClueType.TOP_ROW -> MurdokuGeometry.rowOf(cell, size) != 0
            MurdokuClueType.BOTTOM_ROW -> MurdokuGeometry.rowOf(cell, size) != size - 1
            MurdokuClueType.FIRST_COL -> MurdokuGeometry.colOf(cell, size) != 0
            MurdokuClueType.LAST_COL -> MurdokuGeometry.colOf(cell, size) != size - 1
            MurdokuClueType.IN_AREA -> regions[cell] != clue.other
            MurdokuClueType.NOT_IN_AREA -> regions[cell] == clue.other
            MurdokuClueType.SAME_AREA_AS -> {
                val o = cellOf(clue.other)
                o >= 0 && regions[cell] != regions[o]
            }
            MurdokuClueType.DIFF_AREA_FROM -> {
                val o = cellOf(clue.other)
                o >= 0 && regions[cell] == regions[o]
            }
            MurdokuClueType.NOT_AREA_OF_VICTIM -> victimKnown && regions[cell] == regions[vc]
            MurdokuClueType.NOT_IN_ROW_OF_VICTIM -> victimKnown &&
                MurdokuGeometry.rowOf(cell, size) == MurdokuGeometry.rowOf(vc, size)
            MurdokuClueType.NOT_IN_COL_OF_VICTIM -> victimKnown &&
                MurdokuGeometry.colOf(cell, size) == MurdokuGeometry.colOf(vc, size)
            MurdokuClueType.ALONE_IN_AREA ->
                personsInRegion(values, regions, regions[cell]).any { it != clue.suspect }
            MurdokuClueType.ALONE_IN_AREA_WITH -> {
                val o = cellOf(clue.other)
                (o >= 0 && regions[cell] != regions[o]) ||
                    personsInRegion(values, regions, regions[cell]).size > 2
            }
            MurdokuClueType.NEXT_TO -> {
                val o = cellOf(clue.other)
                o >= 0 && !MurdokuGeometry.beside(cell, o, size, regions)
            }
            MurdokuClueType.NEXT_TO_VICTIM -> victimKnown && !MurdokuGeometry.beside(cell, vc, size, regions)
            MurdokuClueType.NOT_NEXT_TO_VICTIM -> victimKnown && MurdokuGeometry.beside(cell, vc, size, regions)
            MurdokuClueType.NEXT_TO_OBJECT -> objects.size == values.size &&
                !besideObjectOfType(cell, objects[clue.other], size, regions, objects)
            MurdokuClueType.NEXT_TO_OBJECT_TYPE -> objects.size == values.size &&
                !nextToObjectType(cell, clue, size, regions, objects)
            MurdokuClueType.ON_OBJECT -> objects.size == values.size && objects[cell] != clue.other
            MurdokuClueType.NOT_ON_OBJECT -> objects.size == values.size && objects[cell] == clue.other
            MurdokuClueType.ALONE_ON_OBJECT -> objects.size == values.size &&
                (objects[cell] != clue.other ||
                    personsOnObjectType(values, objects, clue.other).any { it != clue.suspect })
            MurdokuClueType.NORTH_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.rowOf(cell, size) >= MurdokuGeometry.rowOf(o, size)
            }
            MurdokuClueType.SOUTH_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.rowOf(cell, size) <= MurdokuGeometry.rowOf(o, size)
            }
            MurdokuClueType.EAST_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.colOf(cell, size) <= MurdokuGeometry.colOf(o, size)
            }
            MurdokuClueType.WEST_OF -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.colOf(cell, size) >= MurdokuGeometry.colOf(o, size)
            }
            MurdokuClueType.EXACT_ROW_OFFSET -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.rowOf(cell, size) - MurdokuGeometry.rowOf(o, size) != clue.value
            }
            MurdokuClueType.EXACT_COL_OFFSET -> {
                val o = cellOf(clue.other)
                o >= 0 && MurdokuGeometry.colOf(cell, size) - MurdokuGeometry.colOf(o, size) != clue.value
            }
            MurdokuClueType.SAME_DIAGONAL -> {
                val o = cellOf(clue.other)
                if (o < 0) return false
                val dr = MurdokuGeometry.rowOf(cell, size) - MurdokuGeometry.rowOf(o, size)
                val dc = MurdokuGeometry.colOf(cell, size) - MurdokuGeometry.colOf(o, size)
                !(dr != 0 && dr * dr == dc * dc)
            }
            MurdokuClueType.COUNT_IN_AREA, MurdokuClueType.COUNT_OBJECT_IN_AREA,
            MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE,
            MurdokuClueType.ANY_OF ->
                false // oben bereits abgefangen
            MurdokuClueType.CORNER -> !MurdokuGeometry.isCorner(cell, size)
            MurdokuClueType.EDGE -> !MurdokuGeometry.isEdge(cell, size)
            MurdokuClueType.NEXT_TO_OBJECT_AT -> objects.size == values.size &&
                !MurdokuGeometry.beside(cell, clue.other, size, regions)
            MurdokuClueType.NEXT_TO_EVERY_OBJECT -> objects.size == values.size &&
                (0 until values.size).any { objects[it] == clue.other && !MurdokuGeometry.beside(cell, it, size, regions) }
            MurdokuClueType.NEXT_TO_SAME_OBJECT_AS -> {
                // Beide platziert, aber keine gemeinsame Instanz des Typs → definitiv verletzt.
                val o = cellOf(clue.other)
                objects.size == values.size && o >= 0 &&
                    !besideSameInstanceOf(cell, o, clue.value, size, regions, objects)
            }
        }
    }

    /** Alle platzierten Personen in einem Gebiet. */
    private fun personsInRegion(values: IntArray, regions: IntArray, region: Int): List<Int> =
        (0 until values.size).mapNotNull { if (regions[it] == region) values[it].takeIf { it != 0 } else null }

    /** Alle platzierten Personen auf Zellen mit Objekttyp [type]. */
    private fun personsOnObjectType(values: IntArray, objects: IntArray, type: Int): List<Int> =
        (0 until values.size).mapNotNull { if (objects[it] == type) values[it].takeIf { it != 0 } else null }

    /** Alle platzierten Personen, deren Zelle neben einem Objekt des Clue-Typs liegt (wie [nextToObjectType]). */
    private fun personsNextToObjectType(
        values: IntArray,
        objects: IntArray,
        clue: MurdokuClue,
        size: Int,
        regions: IntArray
    ): List<Int> =
        (0 until values.size).mapNotNull { c ->
            val p = values[c]
            if (p != 0 && nextToObjectType(c, clue, size, regions, objects)) p else null
        }

    /**
     * Person, deren Hinweis verletzt ist (für die Fehlermeldung): immer der Verdächtige
     * des Clues selbst – auch bei "einzige Person"-Clues (ALONE_ON_OBJECT,
     * ALONE_NEXT_TO_OBJECT_TYPE), wo eine andere Person den Verstoss verursacht hat.
     */
    fun offender(
        clue: MurdokuClue,
        values: IntArray,
        size: Int,
        regions: IntArray,
        objects: IntArray = IntArray(0)
    ): Int = clue.suspect

    /**
     * NEXT_TO_OBJECT_TYPE: Neben der Zelle [cell] liegt (orthogonal, dasselbe Gebiet)
     * ein Objekt, dessen Typ in {clue.other, clue.value} ist (value 0 = nur other).
     */
    private fun nextToObjectType(cell: Int, clue: MurdokuClue, size: Int, regions: IntArray, objects: IntArray): Boolean =
        besideObjectOfType(cell, clue.other, size, regions, objects) ||
            (clue.value != 0 && besideObjectOfType(cell, clue.value, size, regions, objects))

    /**
     * NEXT_TO_OBJECT – Typ-Semantik wie angezeigt („neben einem <Objektname>“): Neben der
     * Zelle [cell] liegt (orthogonal, dasselbe Gebiet) ein Objekt des Typs [type].
     * [MurdokuClue.other] referenziert dabei die konkrete Objekt-Zelle des Clues, gemeint
     * ist aber ihr TYP – bei mehreren Objekten desselben Typs ist jedes gleichberechtigt.
     * Die frühere zellangepinnte Auswertung lehnt Platzierungen ab, die der Hinweistext
     * zulässt, und lässt mehrdeutige Level durch die Validierung.
     */
    private fun besideObjectOfType(cell: Int, type: Int, size: Int, regions: IntArray, objects: IntArray): Boolean =
        MurdokuGeometry.neighbors(cell, size).any { nb ->
            objects[nb] != 0 && objects[nb] == type && regions[nb] == regions[cell]
        }

    /**
     * NEXT_TO_EVERY_OBJECT – Universal-Semantik („neben jedem <Objekt>“): Die Zelle [cell]
     * liegt neben JEDER Zelle mit Objekttyp [type] (orthogonal, dasselbe Gebiet).
     * Gibt es keine Instanz des Typs, ist der Clue nicht erfüllt (Schnittmenge leer
     * im uneingeschränkten Sinn – der Generator erzeugt ihn nur mit Instanzen).
     */
    private fun besideEveryObjectOfType(cell: Int, type: Int, size: Int, regions: IntArray, objects: IntArray): Boolean =
        (0 until objects.size).any { objects[it] == type } &&
            (0 until objects.size).all { objects[it] != type || MurdokuGeometry.beside(cell, it, size, regions) }

    /**
     * NEXT_TO_SAME_OBJECT_AS – Instanz-Semantik (Issue #60, „neben demselben <Objekt>
     * wie <Person>“): Es gibt eine Instanz des Typs [type], neben der BOTH [cellA]
     * und [cellB] orthogonal (und im selben Gebiet) stehen. Mehrzellen-Objekte
     * (Bett, Tisch, Auto, Teppich, Kutsche) sind dabei EINE Instanz – zwei Stühle
     * nebeneinander sind zwei Instanzen.
     */
    private fun besideSameInstanceOf(
        cellA: Int,
        cellB: Int,
        type: Int,
        size: Int,
        regions: IntArray,
        objects: IntArray
    ): Boolean {
        val instances = MurdokuInstances.instancesOf(objects, size)
        val besideA = MurdokuInstances.instancesBeside(cellA, objects, instances, size, regions, type)
        if (besideA.isEmpty()) return false
        val besideB = MurdokuInstances.instancesBeside(cellB, objects, instances, size, regions, type)
        return besideA.any { it in besideB }
    }
}
