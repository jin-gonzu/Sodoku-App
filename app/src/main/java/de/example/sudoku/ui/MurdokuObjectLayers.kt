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
private fun objectGroups(objects: List<Int>, width: Int, height: Int): List<ObjectGroup> {
    if (objects.isEmpty() || width <= 0 || height <= 0) return emptyList()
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
            val r = i / width
            val c = i % width
            val neighbours = listOfNotNull(
                if (r > 0) i - width else null,
                if (r < height - 1) i + width else null,
                if (c > 0) i - 1 else null,
                if (c < width - 1) i + 1 else null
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

/**
 * Mehrzellen-Gruppen des Boards: Teppiche (Boden-Ebene, Referenz Tile.ground –
 * auch unter einem Top-Objekt, E3) und über mehrere Zellen reichende Top-Objekte.
 */
internal fun murdokuMultiGroups(state: MurdokuState): List<ObjectGroup> {
    val carpetType = MurdokuObject.CARPET.ordinal + 1
    val top = objectGroups(state.objects, state.width, state.height)
        .filter { g -> g.type != carpetType && g.cells.size > 1 && MurdokuObject.entries[g.type - 1].maxCells > 1 }
    // Teppich-Gruppen aus der Boden-Ebene (auch einzellige, immer prozedural);
    // zusammenhängende Teppich-Zellen bilden EINE Gruppe, Top-Objekte stören nicht.
    val carpetSet = state.ground.withIndex().filter { it.value == carpetType }.map { it.index }.toSet()
    val carpet = mutableListOf<ObjectGroup>()
    val visited = mutableSetOf<Int>()
    for (start in carpetSet) {
        if (start in visited) continue
        val cells = mutableListOf<Int>()
        val stack = ArrayDeque<Int>()
        stack.addLast(start)
        visited.add(start)
        while (stack.isNotEmpty()) {
            val i = stack.removeLast()
            cells.add(i)
            val r = i / state.width
            val c = i % state.width
            val neighbours = listOfNotNull(
                if (r > 0) i - state.width else null,
                if (r < state.height - 1) i + state.width else null,
                if (c > 0) i - 1 else null,
                if (c < state.width - 1) i + 1 else null
            )
            for (nb in neighbours) {
                if (nb in carpetSet && nb !in visited) {
                    visited.add(nb)
                    stack.addLast(nb)
                }
            }
        }
        carpet.add(ObjectGroup(carpetType, cells))
    }
    return carpet + top
}

/** Eine Objekt-Ebene in Zeichenreihenfolge: Teppiche, Mehrzellen-Objekte, Ein-Zellen-Objekte (+ deren Hintergründe). */
internal sealed interface ObjectLayer {
    data class Multi(val group: ObjectGroup) : ObjectLayer
    /** Zweite Ebene (obj_*_02.png) eines Mehrzellen-Objekts (Bett: obj_bed_02/obj_bed_top_02, Auto: obj_car_02/obj_car_reverse_02) – wird NACH dem Basis-Sprite darüber gemalt. */
    data class MultiBackground(val group: ObjectGroup) : ObjectLayer
    /** Zweite Ebene eines Ein-Zellen-Objekts (obj_*_02.png) – wird NACH dem Basis-Sprite darüber gemalt. */
    data class Background(val cell: Int) : ObjectLayer
    data class Single(val cell: Int) : ObjectLayer

    /** Bounding-Box als Anteil des Boards: [x0, y0, x1, y1] in 0..1. */
    fun bounds(size: Int): FloatArray = when (this) {
        is Multi -> group.bounds(size)
        is MultiBackground -> group.bounds(size)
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
    val n = state.width * state.height
    val singles = (0 until n).filter { state.objects.getOrElse(it) { 0 } != 0 && it !in multiCells }
    val carpets = multi.filter { it.type == MurdokuObject.CARPET.ordinal + 1 }.map { ObjectLayer.Multi(it) }
    // Mehrzellen-Objekte mit zweiter Ebene (Bett, Auto) haben zwei Ebenen: zuerst das
    // Basis-Sprite, dann die obj_*_02-Ebene darüber.
    val others = multi.filter { it.type != MurdokuObject.CARPET.ordinal + 1 }.flatMap { g ->
        if (g.type in multiObjectBackgrounds) listOf(ObjectLayer.Multi(g), ObjectLayer.MultiBackground(g))
        else listOf(ObjectLayer.Multi(g))
    }
    // Ein-Zellen-Objekte mit zweiter Ebene (obj_plant_02/obj_shrub_02/obj_chair_02/...) haben ebenfalls
    // zwei Ebenen: zuerst das Basis-Sprite, dann die _02-Ebene darüber – wie beim Bett.
    return carpets + others + singles.flatMap { cell ->
        val type = state.objects.getOrElse(cell) { 0 }
        if (type in singleObjectBackgrounds) listOf(ObjectLayer.Single(cell), ObjectLayer.Background(cell))
        else listOf(ObjectLayer.Single(cell))
    }
}
