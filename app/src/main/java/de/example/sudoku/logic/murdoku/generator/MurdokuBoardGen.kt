package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuGeometry

/**
 * Erzeugt das Board-Layout eines Murdoku-Levels: Gebiets-Partition und
 * Personen-Platzierung (Lösung). Reine Logik, kein Android-Bezug.
 */
internal object MurdokuBoardGen {

    /** Mindestgröße eines Gebiets, damit es eine Person aufnehmen kann.
     *  Skaliert mit der Brettgröße (bei 16×16 sonst zu viele Mikro-Räume). */
    private fun minRegionSize(size: Int): Int = when {
        size <= 7 -> 3
        size <= 10 -> 4
        size <= 13 -> 5
        else -> 6
    }

    /**
     * Partitioniert das size×size-Gitter in zusammenhängende Gebiete:
     * Zufalls-Saaten wachsen über eine Frontier, zu kleine Gebiete werden
     * in ein Nachbargebiet eingegliedert. Ergebnis: regions[cell] in 0..k-1.
     */
    fun generateRegions(size: Int, roomCount: Int, rng: MurdokuRng): IntArray {
        val n = size * size
        val region = IntArray(n) { -1 }
        val seeds = rng.shuffled((0 until n).toList()).take(roomCount.coerceIn(1, n))
        val frontier = ArrayDeque<Pair<Int, Int>>() // (Zelle, Gebiet)
        seeds.forEachIndexed { room, cell ->
            region[cell] = room
            MurdokuGeometry.neighbors(cell, size, size).forEach { frontier.addLast(it to room) }
        }
        while (frontier.isNotEmpty()) {
            val idx = rng.nextInt(frontier.size)
            val (cell, room) = frontier.removeAt(idx)
            if (region[cell] >= 0) continue
            region[cell] = room
            MurdokuGeometry.neighbors(cell, size, size).forEach { if (region[it] < 0) frontier.addLast(it to room) }
        }
        // Alle Zellen sind über die Frontier abgedeckt; Safety-Netz falls ein Gebiet isoliert blieb:
        for (cell in 0 until n) {
            if (region[cell] < 0) {
                val nb = MurdokuGeometry.neighbors(cell, size, size).firstOrNull { region[it] >= 0 }
                region[cell] = nb?.let { region[it] } ?: 0
            }
        }
        mergeSmallRegions(region, size, minRegionSize(size))
        return remapContiguous(region)
    }

    /** Gegliedert werden Gebiete unter [MIN_REGION_SIZE] Zellen in ein zufälliges Nachbargebiet. */
    private fun mergeSmallRegions(region: IntArray, size: Int, minSize: Int) {
        val n = region.size
        var guard = 0
        while (guard++ < n) {
            val counts = region.asList().groupingBy { it }.eachCount()
            val small = counts.filter { it.value < minSize }.minByOrNull { it.value }?.key ?: break
            // Ein Nachbargebiet des kleinen Gebiets finden.
            var target = -1
            for (cell in 0 until n) {
                if (region[cell] != small) continue
                val nb = MurdokuGeometry.neighbors(cell, size, size).firstOrNull { region[it] != small && region[it] >= 0 }
                if (nb != null) {
                    target = region[nb]
                    break
                }
            }
            if (target < 0) break
            for (cell in 0 until n) if (region[cell] == small) region[cell] = target
        }
    }

    /** Benennt die Gebiete lückenlos 0..k-1 um. */
    private fun remapContiguous(region: IntArray): IntArray {
        val remap = HashMap<Int, Int>()
        for (cell in region.indices) {
            val old = region[cell]
            region[cell] = remap.getOrPut(old) { remap.size }
        }
        return region
    }

    /**
     * Platziert die Personen 1..size als Permutation (eine pro Zeile und Spalte).
     * Die Person [victimPerson] ist das Opfer; es wird so lange neu gewürfelt, bis
     * genau eine andere Person im Gebiet des Opfers steht (eindeutiger Täter).
     * Liefert values[cell] = Person oder null, wenn nach [attempts] Versuchen nichts passte.
     */
    fun placeSolution(
        size: Int,
        regions: IntArray,
        victimPerson: Int,
        rng: MurdokuRng,
        attempts: Int = 4000
    ): IntArray? {
        repeat(attempts) {
            val rows = rng.shuffled((0 until size).toList())
            val cols = rng.shuffled((0 until size).toList())
            val values = IntArray(size * size)
            for (p in 1..size) {
                values[rows[p - 1] * size + cols[p - 1]] = p
            }
            val victimCell = values.indexOf(victimPerson)
            val inVictimRegion = (1..size).count { p ->
                p != victimPerson && regions[values.indexOf(p)] == regions[victimCell]
            }
            if (inVictimRegion == 1) return values
        }
        return null
    }
}
