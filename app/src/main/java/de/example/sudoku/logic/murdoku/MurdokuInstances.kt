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
     * Instanz-ID pro Zelle (0 = kein Objekt, sonst 1..n): Zellen desselben
     * Mehrzellen-Typs, die orthogonal zusammenhängen, bekommen dieselbe ID;
     * einzellige Objekte bekommen jeweils eine eigene. Zusammenhang folgt
     * ausschließlich dem Zelltyp – Gebietsgrenzen trennen keine Instanz.
     */
    fun instancesOf(objects: IntArray, size: Int): IntArray {
        val n = objects.size
        val instances = IntArray(n)
        var nextId = 1
        for (start in 0 until n) {
            val type = objects[start]
            if (type == 0 || instances[start] != 0) continue
            if (!isMergeType(type)) {
                instances[start] = nextId++
                continue
            }
            // Breitensuche über gleichartige Nachbarzellen
            val queue = ArrayDeque<Int>()
            queue.add(start)
            instances[start] = nextId
            while (queue.isNotEmpty()) {
                val cell = queue.removeFirst()
                for (nb in MurdokuGeometry.neighbors(cell, size)) {
                    if (nb in 0 until n && objects[nb] == type && instances[nb] == 0) {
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
     */
    fun besideInstanceOf(cell: Int, id: Int, instances: IntArray, size: Int, regions: IntArray): Boolean =
        cellsOf(instances, id).any { MurdokuGeometry.beside(cell, it, size, regions) }

    /**
     * Instanz-IDs, neben denen [cell] steht – nur Instanzen eines bestimmten Typs
     * ([type] = ordinal+1), wenn angegeben.
     */
    fun instancesBeside(
        cell: Int,
        objects: IntArray,
        instances: IntArray,
        size: Int,
        regions: IntArray,
        type: Int = 0
    ): Set<Int> {
        val out = mutableSetOf<Int>()
        for (id in 1..instances.maxOrNull()!!) {
            if (type != 0 && objects[cellsOf(instances, id).first()] != type) continue
            if (besideInstanceOf(cell, id, instances, size, regions)) out.add(id)
        }
        return out
    }
}
