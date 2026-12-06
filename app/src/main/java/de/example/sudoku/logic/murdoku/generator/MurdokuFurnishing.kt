package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.generator.MurdokuFurnishingRecipes.Archetype
import de.example.sudoku.logic.murdoku.generator.MurdokuFurnishingRecipes.Feature
import de.example.sudoku.logic.murdoku.generator.MurdokuFurnishingRecipes.FillBlock
import de.example.sudoku.logic.murdoku.generator.MurdokuFurnishingRecipes.Recipe
import de.example.sudoku.model.MurdokuObject

/**
 * Semantische Raum-Möblierung (portiert aus dem Referenzprojekt murdoku):
 * entscheidet, WELCHE Objekte in einen Raum gehören, und arrangiert sie so,
 * dass ein Level sich "gebaut" und voll anfühlt — nicht zufällig und nicht leer.
 *
 * Jeder Raum wird einem Archetyp zugeordnet (Bad, Küche, Schlafzimmer, …) und per
 * Rezept möbliert: definierende Features zuerst, dann gewichtete Füll-Blöcke
 * (Tisch+Stuhl-Sets, Regalreihen, Cluster), die den Raum bis zum Ziel-Füllgrad
 * (~30–53 % der Zellen) packen — passend zu den handgebauten Referenz-Leveln.
 *
 * Layering: Teppich liegt auf der Ground-Ebene (wird zu CARPET in objects), alles
 * andere auf der Top-Ebene. Personen-Zellen sind heilig: nie Blocker, aber begehbare
 * Objekte (Stuhl, Bett, Teppich) dürfen dort stehen.
 *
 * Ergebnis: objects[cell] = MurdokuObject.ordinal + 1 (0 = leer), wobei CARPET
 * als Ground-Layer unter begehbaren Objekten stehen kann (die Top-Zelle bleibt dann
 * das begehbare Objekt, der Teppich ist implizit — siehe MurdokuBoard für Layer-Logik).
 */
internal object MurdokuFurnishing {

    /** Objekte, die sich häufen dürfen (Kisten, Haufen). */
    private val PILE_TYPES: Set<MurdokuObject> = setOf(
        MurdokuObject.BOX, MurdokuObject.CRATE, MurdokuObject.RUBBLE, MurdokuObject.OIL,
        MurdokuObject.SACK, MurdokuObject.PRESENT, MurdokuObject.BARREL
    )

    /** Per-Raum-Cap für dekorative Einzelitems. */
    private val ITEM_CAP: Map<MurdokuObject, Int> = mapOf(
        MurdokuObject.LAMPOST to 1, MurdokuObject.TV to 1, MurdokuObject.PLANT to 3,
        MurdokuObject.STATUE to 4, MurdokuObject.PYROFIRE to 1, MurdokuObject.FIRE to 1,
        MurdokuObject.HAMMOCK to 2, MurdokuObject.DUMBBELL to 2
    )

    /** 2-Zellen-Objekte (Bett, Auto, Boot, Kutsche). */
    private val MULTI_CELL: Set<MurdokuObject> = setOf(
        MurdokuObject.BED, MurdokuObject.BED_TOP, MurdokuObject.CAR, MurdokuObject.BOAT, MurdokuObject.CARRIAGE
    )

    /** Ergebnis der Möblierung: Top-Objekte + separate Teppich-Ebene. */
    data class FurnishResult(
        val objects: IntArray,
        val carpetCells: BooleanArray
    )

    /**
     * Möbliert das gesamte Brett raumweise.
     *
     * @param width Board-Breite
     * @param height Board-Höhe
     * @param regions regions[cell] = Raum-ID (0-basiert)
     * @param roomNames Liste der Raumnamen (Index = Raum-ID)
     * @param outdoorRooms Menge der Outdoor-Raumnamen
     * @param solutionCells Zellen der Personen in der Lösung (heilig)
     * @param allow erlaubte Objekttypen (Theme-Kit oder Default)
     * @param rng Zufallsgenerator
     */
    fun furnish(
        width: Int,
        height: Int,
        regions: IntArray,
        roomNames: List<String>,
        outdoorRooms: Set<String>,
        solutionCells: Set<Int>,
        allow: Set<MurdokuObject>,
        rng: MurdokuRng
    ): FurnishResult {
        val n = width * height
        val top = IntArray(n) // 0 = leer, sonst MurdokuObject.ordinal + 1
        val carpet = BooleanArray(n)

        // Zellen pro Raum gruppieren
        val byRoom = mutableMapOf<Int, MutableList<Int>>()
        for (cell in 0 until n) {
            byRoom.getOrPut(regions[cell]) { mutableListOf() }.add(cell)
        }

        for ((roomId, cells) in byRoom) {
            val roomName = roomNames.getOrElse(roomId) { "" }
            val outside = outdoorRooms.contains(roomName.lowercase()) ||
                outdoorRooms.contains(roomName)
            val archetype = MurdokuFurnishingRecipes.archetypeOf(roomName, outside)
            val recipe = MurdokuFurnishingRecipes.RECIPES[archetype]
                ?: MurdokuFurnishingRecipes.RECIPES.getValue(Archetype.GENERIC_INDOOR)
            furnishOneRoom(
                cells, width, height, roomId, regions, top, carpet,
                solutionCells, allow, recipe, outside, rng
            )
        }

        return FurnishResult(top, carpet)
    }

    private fun furnishOneRoom(
        cells: List<Int>,
        width: Int,
        height: Int,
        roomId: Int,
        regions: IntArray,
        top: IntArray,
        carpet: BooleanArray,
        peopleCells: Set<Int>,
        allow: Set<MurdokuObject>,
        recipe: Recipe,
        isOutdoor: Boolean,
        rng: MurdokuRng
    ) {
        val n = width * height
        val roomSet = cells.toSet()

        fun rowOf(cell: Int) = cell / width
        fun colOf(cell: Int) = cell % width
        fun inRoom(cell: Int) = cell in roomSet
        fun topEmpty(cell: Int) = top[cell] == 0
        // Blocker nie auf Personen-Zelle; begehbare Objekte schon
        fun canBlock(cell: Int) = inRoom(cell) && topEmpty(cell) && cell !in peopleCells
        fun canOcc(cell: Int) = inRoom(cell) && topEmpty(cell)
        fun predFor(type: MurdokuObject): (Int) -> Boolean =
            if (type.walkable) ::canOcc else ::canBlock

        val placed = mutableMapOf<MurdokuObject, Int>()
        fun place(type: MurdokuObject, cell: Int) {
            top[cell] = type.ordinal + 1
            placed[type] = (placed[type] ?: 0) + 1
        }

        fun neighbors4(cell: Int): List<Int> {
            val r = rowOf(cell); val c = colOf(cell)
            val out = mutableListOf<Int>()
            if (r > 0) out.add(cell - width)
            if (r < height - 1) out.add(cell + width)
            if (c > 0) out.add(cell - 1)
            if (c < width - 1) out.add(cell + 1)
            return out
        }

        fun wallScore(cell: Int): Int = 4 - neighbors4(cell).count { inRoom(it) }

        fun adjType(cell: Int, type: MurdokuObject): Int =
            neighbors4(cell).count { top[it] == type.ordinal + 1 }

        fun crowd(cell: Int, rad: Int = 1): Int {
            val r0 = rowOf(cell); val c0 = colOf(cell)
            var count = 0
            for (dr in -rad..rad) for (dc in -rad..rad) {
                if (dr == 0 && dc == 0) continue
                val r = r0 + dr; val c = c0 + dc
                if (r < 0 || r >= height || c < 0 || c >= width) continue
                val nb = r * width + c
                if (inRoom(nb) && !topEmpty(nb)) count++
            }
            return count
        }

        fun pickBest(cands: List<Int>, score: (Int) -> Double): Int? {
            if (cands.isEmpty()) return null
            var best = Double.NEGATIVE_INFINITY
            var bucket = mutableListOf<Int>()
            for (c in cands) {
                val s = score(c)
                if (s > best) { best = s; bucket = mutableListOf(c) }
                else if (s == best) bucket.add(c)
            }
            return rng.pick(bucket)
        }

        fun countRange(min: Int, max: Int): Int =
            if (max <= min) min else min + rng.nextInt(max - min + 1)

        // --- Platzierungsfunktionen ---

        fun placeRack(type: MurdokuObject, count: Int): Int {
            if (count <= 0 || type !in allow) return 0
            val pred = predFor(type)
            val runs = mutableListOf<List<Int>>()
            fun collect(line: List<Int>) {
                var run = mutableListOf<Int>()
                for (cell in line) {
                    if (pred(cell)) run.add(cell)
                    else { if (run.isNotEmpty()) runs.add(run); run = mutableListOf() }
                }
                if (run.isNotEmpty()) runs.add(run)
            }
            val rows = cells.map { rowOf(it) }.distinct()
            val cols = cells.map { colOf(it) }.distinct()
            for (r in rows) collect(cols.map { c -> r * width + c }.sorted())
            for (c in cols) collect(rows.map { r -> r * width + c }.sorted())
            if (runs.isEmpty()) return 0

            fun runScore(run: List<Int>): Double {
                val wall = if (run.any { wallScore(it) > 0 }) 1000.0 else 0.0
                val avgCrowd = run.map { crowd(it, 1) }.average()
                return wall - avgCrowd * 12 + minOf(run.size, count) * 8.0 - run.size
            }
            var best = runs[0]
            for (run in runs) if (runScore(run) > runScore(best)) best = run
            if (wallScore(best.last()) > wallScore(best.first())) best = best.reversed()
            var placedCount = 0
            for (i in 0 until minOf(count, best.size)) {
                if (pred(best[i])) { place(type, best[i]); placedCount++ }
            }
            return placedCount
        }

        fun placePair(type: MurdokuObject, count: Int): Int {
            if (count <= 0 || type !in allow) return 0
            val horizontal = rng.chance(0.5)
            val delta = if (horizontal) 1 else width
            var placedCount = 0
            for (cell in rng.shuffled(cells)) {
                if (placedCount >= count * 2) break
                val r = rowOf(cell); val c = colOf(cell)
                if (horizontal && c == width - 1) continue
                if (!horizontal && r == height - 1) continue
                val mate = cell + delta
                if (!inRoom(mate)) continue
                if (!canOcc(cell) || !canOcc(mate)) continue
                if (type == MurdokuObject.CAR && !isOutdoor) continue
                place(type, cell)
                place(type, mate)
                placedCount += 2
            }
            return placedCount
        }


        fun placeSingle(type: MurdokuObject): Int {
            if (type !in allow) return 0
            val cell = pickBest(cells.filter(predFor(type))) { c ->
                wallScore(c) * 4.0 - crowd(c, 1) * 2.0 + rng.nextDouble()
            } ?: return 0
            place(type, cell)
            return 1
        }

        fun placeCluster(type: MurdokuObject, count: Int): Int {
            if (count <= 0 || type !in allow) return 0
            val pred = predFor(type)
            val seed = pickBest(cells.filter(pred)) { c -> -crowd(c, 2) * 4.0 + rng.nextDouble() } ?: return 0
            val queue = ArrayDeque<Int>()
            val seen = mutableSetOf(seed)
            queue.add(seed)
            var placedCount = 0
            while (queue.isNotEmpty() && placedCount < count) {
                val cell = queue.removeFirst()
                if (pred(cell)) { place(type, cell); placedCount++ }
                for (nb in rng.shuffled(neighbors4(cell))) {
                    if (nb !in seen && inRoom(nb)) { seen.add(nb); queue.add(nb) }
                }
            }
            return placedCount
        }

        fun placeItem(type: MurdokuObject): Int {
            if (type !in allow) return 0
            val pred = predFor(type)
            val pile = type in PILE_TYPES
            val cell = pickBest(cells.filter(pred)) { c ->
                (if (pile) (if (adjType(c, type) == 1) 6.0 else 0.0) - crowd(c, 2) * 2.0
                 else wallScore(c) * 4.0 - adjType(c, type) * 5.0 - crowd(c, 1) * 2.0) + rng.nextDouble()
            } ?: return 0
            place(type, cell)
            return 1
        }

        fun placeSet(type: MurdokuObject, sizeMin: Int, sizeMax: Int, chairMax: Int): Int {
            if (type !in allow) return 0
            val anchor = pickBest(
                cells.filter { c -> canBlock(c) && neighbors4(c).any(::canOcc) }
            ) { c -> -crowd(c, 2) * 3.0 - wallScore(c) * 2.0 + rng.nextDouble() } ?: return 0
            val size = countRange(sizeMin, sizeMax)
            val island = mutableListOf(anchor)
            place(type, anchor)
            while (island.size < size) {
                val ext = island.flatMap { neighbors4(it) }
                    .filter { nb -> canBlock(nb) && nb !in island }
                if (ext.isEmpty()) break
                val nx = rng.pick(ext)
                place(type, nx)
                island.add(nx)
            }
            var placedCount = island.size
            // Stuhl-Ring um die Insel
            if (MurdokuObject.CHAIR in allow && chairMax > 0) {
                val perim = mutableSetOf<Int>()
                for (t in island) for (nb in neighbors4(t)) {
                    if (canOcc(nb) && nb !in island) perim.add(nb)
                }
                var chairs = 0
                for (cell in rng.shuffled(perim.toList())) {
                    if (chairs >= chairMax) break
                    if (canOcc(cell) && rng.chance(0.85)) { place(MurdokuObject.CHAIR, cell); chairs++; placedCount++ }
                }
            }
            return placedCount
        }

        // 1) Definierende Features
        for (feat in recipe.features) {
            val cnt = countRange(feat.min, feat.max)
            when (feat.style) {
                Feature.Style.RACK -> placeRack(feat.type, cnt)
                Feature.Style.PAIR -> placePair(feat.type, cnt)
                Feature.Style.SINGLE -> repeat(cnt) { placeSingle(feat.type) }
                Feature.Style.CLUSTER -> placeCluster(feat.type, cnt)
            }
        }

        // 2) Füll-Blöcke bis Ziel-Füllgrad
        fun pickFill(): FillBlock? {
            val avail = recipe.fill.filter { b ->
                b.type in allow && !(b is FillBlock.Item && (placed[b.type] ?: 0) >= (ITEM_CAP[b.type] ?: Int.MAX_VALUE))
            }
            if (avail.isEmpty()) return null
            var x = rng.nextDouble() * avail.sumOf { it.weight }
            for (b in avail) { x -= b.weight; if (x <= 0) return b }
            return avail.last()
        }

        fun placeFill(b: FillBlock): Int = when (b) {
            is FillBlock.Set -> placeSet(b.type, b.sizeMin, b.sizeMax, b.chairMax)
            is FillBlock.Rack -> placeRack(b.type, countRange(b.lenMin, b.lenMax))
            is FillBlock.Cluster -> placeCluster(b.type, countRange(b.nMin, b.nMax))
            is FillBlock.Item -> placeItem(b.type)
        }

        var topCount = cells.count { !topEmpty(it) }
        val target = (recipe.targetFill * cells.size).toInt()
        var fails = 0
        while (topCount < target && fails < 25) {
            val block = pickFill() ?: break
            val p = placeFill(block)
            if (p > 0) { topCount += p; fails = 0 } else fails++
        }

        // 3) Teppich auf Ground-Layer — nie unter Blockern
        if (recipe.carpet > 0 && MurdokuObject.CARPET in allow) {
            val target2 = (recipe.carpet * cells.size).toInt()
            val seed = rng.pick(cells)
            val queue = ArrayDeque<Int>()
            val seen = mutableSetOf(seed)
            queue.add(seed)
            var laid = 0
            while (queue.isNotEmpty() && laid < target2) {
                val cell = queue.removeFirst()
                val topObj = top[cell]
                val carpetOk = topObj == 0 || MurdokuObject.entries.getOrElse(topObj - 1) { MurdokuObject.BOX }.walkable
                if (!carpet[cell] && carpetOk) { carpet[cell] = true; laid++ }
                for (nb in rng.shuffled(neighbors4(cell))) {
                    if (nb !in seen && inRoom(nb)) { seen.add(nb); queue.add(nb) }
                }
            }
        }
    }

    // --- Alte Hilfsfunktionen für Kompatibilität ---

    /** floor_type 10 = Gras, 7 = hohes Gras, 12 = Wasser, 21 = Ziegel. */
    const val FLOOR_GRASS = 10
    const val FLOOR_GRASS_TALL = 7
    const val FLOOR_WATER = 12
    const val FLOOR_BRICK = 21

    /**
     * Boden-Textur für ein Gebiet nach seinem Raumnamen.
     */
    fun floorForArea(areaName: String, schemeFloors: List<Int>, region: Int): Int {
        return when (areaName.lowercase()) {
            "garten", "hof", "feld", "weide", "wiese", "front yard", "pausenhof" -> FLOOR_GRASS
            "terrasse", "balkon", "veranda", "porch" -> FLOOR_BRICK
            "bad", "gästebad", "see", "teich", "pool", "hauptbecken", "kinderbecken", "burggraben", "dusche", "showers" -> FLOOR_WATER
            "küche", "speisekammer" -> 16
            "schlafzimmer", "gästezimmer", "kinderzimmer", "hütte", "kammer" -> 15
            "wohnzimmer", "bauernhaus", "flur" -> 18
            "arbeitszimmer", "büro", "bibliothek" -> 0
            "esszimmer", "speisesaal" -> 4
            "keller", "abstellraum", "lager" -> 24
            "garage", "werkstatt", "parkplatz" -> 6
            "dachboden" -> 3
            else -> if (schemeFloors.isEmpty()) 0 else schemeFloors[region % schemeFloors.size]
        }
    }
}
