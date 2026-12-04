package de.example.sudoku.ui

import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState

/**
 * Mehrzellen-Objekt: zusammenhängender Lauf gleichartiger Objekt-Zellen.
 * Bounding-Box umspannt alle überdeckten Zellen; das Sprite wird über
 * die Zellgrenzen hinweg gezeichnet.
 */
internal data class ObjectGroup(
    val type: Int,
    val cells: List<Int>
) {
    fun rows(size: Int): IntRange {
        val rs = cells.map { it / size }
        return rs.min()..rs.max()
    }

    fun cols(size: Int): IntRange {
        val cs = cells.map { it % size }
        return cs.min()..cs.max()
    }

    /** Bounding-Box als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
    fun bounds(size: Int): FloatArray {
        val rr = rows(size); val cc = cols(size)
        return floatArrayOf(
            cc.first / size.toFloat(), rr.first / size.toFloat(),
            (cc.last + 1) / size.toFloat(), (rr.last + 1) / size.toFloat()
        )
    }
}

/**
 * Gruppiert die Objekt-Zellen zu zusammenhängenden Objekten:
 * Orthogonal verbundene Zellen mit demselben Typ gehören zu einem Objekt.
 * Einzellige Objekte ergeben eine Ein-Zellen-Gruppe und werden unverändert
 * in der Zelle selbst gezeichnet; Gruppen mit mehr als einer Zelle zeichnet
 * das Board als ein Sprite über alle Zellen hinweg.
 */
private fun objectGroups(objects: List<Int>, size: Int): List<ObjectGroup> {
    if (objects.isEmpty() || size <= 0) return emptyList()
    val visited = BooleanArray(objects.size)
    val groups = mutableListOf<ObjectGroup>()

    fun collect(start: Int): List<Int> {
        val type = objects[start]
        val cells = mutableListOf<Int>()
        val stack = ArrayDeque<Int>()
        stack.addLast(start)
        visited[start] = true
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            cells.add(i)
            val r = i / size
            val c = i % size
            val neighbours = listOfNotNull(
                if (r > 0) i - size else null,
                if (r < size - 1) i + size else null,
                if (c > 0) i - 1 else null,
                if (c < size - 1) i + 1 else null
            )
            for (nb in neighbours) {
                if (!visited[nb] && objects[nb] == type) {
                    visited[nb] = true
                    stack.addLast(nb)
                }
            }
        }
        return cells
    }

    for (i in objects.indices) {
        if (objects[i] != 0 && !visited[i]) groups.add(ObjectGroup(objects[i], collect(i)))
    }
    return groups
}

/** Mehrzellen-Gruppen des Boards (Teppiche und über mehrere Zellen reichende Objekte). */
internal fun murdokuMultiGroups(state: MurdokuState): List<ObjectGroup> {
    val groups = objectGroups(state.objects, state.size)
    return groups.filter { g ->
        g.type == MurdokuObject.CARPET.ordinal + 1 ||
            (g.cells.size > 1 && MurdokuObject.entries[g.type - 1].maxCells > 1)
    }
}

/** Eine Objekt-Ebene in Zeichenreihenfolge: Teppiche, Mehrzellen-Objekte, Ein-Zellen-Objekte (+ deren Hintergründe). */
internal sealed interface ObjectLayer {
    data class Multi(val group: ObjectGroup) : ObjectLayer
    /** Bett-Hintergrund (murdoku_obj_bed_background.png) – liegt im Original unter dem Bett-Sprite. */
    data class BedBackground(val group: ObjectGroup) : ObjectLayer
    /** Hintergrund eines Ein-Zellen-Objekts (murdoku_obj_*_background.png) – liegt unter dem Basis-Sprite. */
    data class Background(val cell: Int) : ObjectLayer
    data class Single(val cell: Int) : ObjectLayer

    /** Bounding-Box als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
    fun bounds(size: Int): FloatArray = when (this) {
        is Multi -> group.bounds(size)
        is BedBackground -> group.bounds(size)
        is Single -> {
            val r = cell / size; val c = cell % size
            floatArrayOf(
                c / size.toFloat(), r / size.toFloat(),
                (c + 1) / size.toFloat(), (r + 1) / size.toFloat()
            )
        }
        is Background -> {
            val r = cell / size; val c = cell % size
            floatArrayOf(
                c / size.toFloat(), r / size.toFloat(),
                (c + 1) / size.toFloat(), (r + 1) / size.toFloat()
            )
        }
    }
}

/** Alle Objekt-Ebenen in genau der Reihenfolge, in der das Board sie zeichnet. */
internal fun murdokuObjectLayers(state: MurdokuState): List<ObjectLayer> {
    val multi = murdokuMultiGroups(state)
    val multiCells = multi.flatMap { it.cells }.toSet()
    val n = state.size
    val singles = (0 until n * n).filter { state.objects.getOrElse(it) { 0 } != 0 && it !in multiCells }
    val carpets = multi.filter { it.type == MurdokuObject.CARPET.ordinal + 1 }.map { ObjectLayer.Multi(it) }
    // Das Bett hat zwei Ebenen: zuerst der Hintergrund (bed_background), dann das Basis-Sprite darüber.
    val others = multi.filter { it.type != MurdokuObject.CARPET.ordinal + 1 }.flatMap { g ->
        if (g.type == MurdokuObject.BED.ordinal + 1) listOf(ObjectLayer.BedBackground(g), ObjectLayer.Multi(g))
        else listOf(ObjectLayer.Multi(g))
    }
    // Ein-Zellen-Objekte mit Hintergrund-Sprite (plant_background/shrub_background/chair_background) haben ebenfalls
    // zwei Ebenen: zuerst der Hintergrund, dann das Basis-Sprite darüber – wie beim Bett.
    return carpets + others + singles.flatMap { cell ->
        val type = state.objects.getOrElse(cell) { 0 }
        if (type in singleObjectBackgrounds) listOf(ObjectLayer.Background(cell), ObjectLayer.Single(cell))
        else listOf(ObjectLayer.Single(cell))
    }
}
