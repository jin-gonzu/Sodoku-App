package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuObject

/**
 * Instanz-Begriff für Objekte (Issue #60): Zusammenhängende Zellen desselben
 * Mehrzellen-Typs bilden EINE Objekt-Instanz – ein 2-Zellen-Bett ist EIN Bett,
 * zwei nebeneinanderliegende Stühle sind ZWEI Stühle ("two chairs side by side
 * are two chairs, never the same chair").
 *
 * Referenz: LifeValuable/murdoku – MERGE_INSTANCE_TYPES (table, bed, car,
 * carpet, carriage). Die Verschmelzung gilt nur für diese Typen: Regale,
 * Stühle usw. bleiben zellenweise einzelne Instanzen.
 */
internal object MurdokuInstances {

    /** Objekte, deren zusammenhängende Zellen als EINE Instanz gelten. */
    private val MERGE_INSTANCE_TYPES: Set<MurdokuObject> = setOf(
        MurdokuObject.TABLE, MurdokuObject.BED, MurdokuObject.BED_TOP,
        MurdokuObject.CAR, MurdokuObject.CARPET, MurdokuObject.CARRIAGE
    )

    /** true, wenn [type] (ordinal+1) eine Instanz über mehrere Zellen bilden kann. */
    fun isMergeType(type: Int): Boolean =
        type in 1..MurdokuObject.entries.size && MurdokuObject.entries[type - 1] in MERGE_INSTANCE_TYPES

    /**
     * Merge-Schlüssel eines Typs (ordinal+1): BED_TOP ist die untere Sprite-Hälfte
     * eines vertikalen Betts und verschmilzt wie in der Referenz (dort ein Typ
     * „bed“) mit BED zu einer Instanz.
     */
    fun mergeKeyOf(type: Int): Int =
        if (type == MurdokuObject.BED_TOP.ordinal + 1) MurdokuObject.BED.ordinal + 1 else type

    /**
     * Instanz-ID pro Zelle (0 = kein Objekt, sonst 1..n): Zellen desselben
     * Mehrzellen-Typs, die orthogonal zusammenhängen, bekommen dieselbe ID;
     * einzellige Objekte bekommen jeweils eine eigene. Eine Instanz endet
     * an Gebietsgrenzen (Referenz: „an instance NEVER crosses a room border –
     * two adjacent table tiles in different rooms are TWO tables“).
     */
    fun instancesOf(objects: IntArray, width: Int, height: Int, regions: IntArray, ground: IntArray = IntArray(0)): IntArray {
        // Effektiver Typ einer Zelle: Top-Objekt vor Boden (Referenz Tile.occupiable;
        // der Boden ist praktisch nur CARPET, E3).
        fun typeAt(i: Int): Int =
            if (objects.getOrElse(i) { 0 } != 0) objects[i] else ground.getOrElse(i) { 0 }
        val n = objects.size
        val instances = IntArray(n)
        var nextId = 1
        for (start in 0 until n) {
            val type = typeAt(start)
            if (type == 0 || instances[start] != 0) continue
            if (!isMergeType(type)) {
                instances[start] = nextId++
                continue
            }
            // Breitensuche über zusammenhängende Zellen desselben Merge-Typs
            // im selben Gebiet wie die Startzelle.
            val queue = ArrayDeque<Int>()
            queue.add(start)
            instances[start] = nextId
            while (queue.isNotEmpty()) {
                val cell = queue.removeFirst()
                for (nb in MurdokuGeometry.neighbors(cell, width, height)) {
                    if (nb in 0 until n && instances[nb] == 0 &&
                        mergeKeyOf(typeAt(nb)) == mergeKeyOf(type) && regions[nb] == regions[start]
                    ) {
                        instances[nb] = nextId
                        queue.add(nb)
                    }
                }
            }
            nextId++
        }
        return instances
    }

    /** Alle Zellen einer Instanz ([id] = Instanz-ID aus [instancesOf]). */
    fun cellsOf(instances: IntArray, id: Int): List<Int> =
        (0 until instances.size).filter { instances[it] == id }

    /**
     * true, wenn [cell] neben der Instanz [id] liegt: orthogonale Nachbarschaft
     * zu einer ihrer Zellen UND dasselbe Gebiet („neben“ wie überall im Murdoku).
     * Steht [cell] selbst AUF der Instanz, ist es nicht „neben“ ihr
     * (Referenz: besideCells schließt die Instanz-Zellen aus).
     */
    fun besideInstanceOf(cell: Int, id: Int, instances: IntArray, width: Int, regions: IntArray): Boolean =
        instances[cell] != id &&
            cellsOf(instances, id).any { MurdokuGeometry.beside(cell, it, width, regions) }

    /**
     * Instanz-IDs, neben denen [cell] steht – nur Instanzen eines bestimmten Typs
     * ([type] = ordinal+1), wenn angegeben.
     */
    fun instancesBeside(
        cell: Int,
        objects: IntArray,
        instances: IntArray,
        width: Int,
        regions: IntArray,
        type: Int = 0,
        ground: IntArray = IntArray(0)
    ): Set<Int> {
        fun typeAt(i: Int): Int =
            if (objects.getOrElse(i) { 0 } != 0) objects[i] else ground.getOrElse(i) { 0 }
        val out = mutableSetOf<Int>()
        for (id in 1..instances.maxOrNull()!!) {
            if (type != 0 && mergeKeyOf(typeAt(cellsOf(instances, id).first())) != mergeKeyOf(type)) continue
            if (besideInstanceOf(cell, id, instances, width, regions)) out.add(id)
        }
        return out
    }
}
