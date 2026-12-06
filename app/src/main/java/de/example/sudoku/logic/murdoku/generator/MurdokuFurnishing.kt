package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.model.MurdokuObject

/**
 * Einfache Möblierung generierter Murdoku-Level: pro Gebiet 1–3 Objekte, deren Typ
 * zum Raumnamen passt. Nur 1-Zellen-Objekte (maxCells == 1), damit nichts überlappt.
 * Nicht begehbare Objekte dürfen nicht auf Lösungszellen stehen; begehbare
 * (Stuhl, …) schon – dort kann eine Person stehen (ON_OBJECT-Clues).
 */
internal object MurdokuFurnishing {

    /** Raumnamen in der Reihenfolge von R.array.murdoku_area_names. */
    private val AREA_NAMES = listOf(
        "Küche", "Schlafzimmer", "Wohnzimmer", "Arbeitszimmer", "Esszimmer", "Bad", "Flur",
        "Balkon", "Terrasse", "Garten", "Keller", "Garage", "Dachboden", "Bibliothek",
        "Musikzimmer", "Abstellraum", "Porch", "Front Yard", "Kitchen", "Dining Room", "Bedroom"
    )

    /** 1-Zellen-Objekte, die thematisch zum Raumnamen passen. */
    private fun poolFor(areaNameIndex: Int): List<MurdokuObject> {
        val name = AREA_NAMES.getOrElse(areaNameIndex) { "" }
        val pool = when (name) {
            "Schlafzimmer", "Bedroom" -> listOf(MurdokuObject.CHAIR, MurdokuObject.LAMPOST, MurdokuObject.PLANT, MurdokuObject.CLOCK)
            "Wohnzimmer" -> listOf(MurdokuObject.CHAIR, MurdokuObject.TV, MurdokuObject.PLANT, MurdokuObject.SHELF, MurdokuObject.PAINTING, MurdokuObject.FIRE)
            "Arbeitszimmer" -> listOf(MurdokuObject.SHELF, MurdokuObject.PLANT, MurdokuObject.CLOCK, MurdokuObject.EASEL, MurdokuObject.PAINTING)
            "Esszimmer", "Dining Room" -> listOf(MurdokuObject.CHAIR, MurdokuObject.PLANT, MurdokuObject.BARREL, MurdokuObject.CRATE)
            "Küche", "Kitchen" -> listOf(MurdokuObject.PLANT, MurdokuObject.BOX, MurdokuObject.CRATE, MurdokuObject.BARREL)
            "Bad" -> listOf(MurdokuObject.OIL, MurdokuObject.BOX, MurdokuObject.PLANT)
            "Flur" -> listOf(MurdokuObject.LAMPOST, MurdokuObject.BOX, MurdokuObject.PLANT)
            "Balkon", "Terrasse", "Garten", "Porch", "Front Yard" ->
                listOf(MurdokuObject.PLANT, MurdokuObject.SHRUB, MurdokuObject.TREE, MurdokuObject.FLOWERS, MurdokuObject.LAMPOST, MurdokuObject.BOULDER)
            "Keller" -> listOf(MurdokuObject.BARREL, MurdokuObject.BOX, MurdokuObject.CRATE, MurdokuObject.SAFE, MurdokuObject.LOCKER)
            "Garage" -> listOf(MurdokuObject.BARREL, MurdokuObject.CRATE, MurdokuObject.BOX, MurdokuObject.BICYCLE, MurdokuObject.DUMBBELL)
            "Dachboden" -> listOf(MurdokuObject.BOX, MurdokuObject.CRATE, MurdokuObject.OLD_REGISTER, MurdokuObject.CASKET)
            "Bibliothek" -> listOf(MurdokuObject.SHELF, MurdokuObject.PLANT, MurdokuObject.LAMPOST)
            "Musikzimmer" -> listOf(MurdokuObject.DRUMSET, MurdokuObject.PLANT, MurdokuObject.SHELF)
            "Abstellraum" -> listOf(MurdokuObject.BOX, MurdokuObject.CRATE, MurdokuObject.BARREL, MurdokuObject.LOCKER)
            else -> listOf(MurdokuObject.PLANT, MurdokuObject.BOX, MurdokuObject.CHAIR, MurdokuObject.SHELF, MurdokuObject.CRATE)
        }
        // Nur 1-Zellen-Objekte, damit keine Überlappung entsteht.
        return pool.filter { it.maxCells == 1 }
    }

    /**
     * Platziert Objekte auf dem Brett. [solutionCells] (Personen-Zellen der Lösung) meiden
     * nicht begehbare Objekte; begehbare Objekte dürfen auch dort stehen.
     * Ergebnis: objects[cell] = MurdokuObject.ordinal + 1 oder 0.
     */
    fun furnish(
        size: Int,
        regions: IntArray,
        regionNames: List<Int>,
        solutionCells: Set<Int>,
        rng: MurdokuRng
    ): IntArray {
        val n = size * size
        val objects = IntArray(n)
        for (region in regions.distinct()) {
            val cells = (0 until n).filter { regions[it] == region }
            if (cells.isEmpty()) continue
            val count = 1 + rng.nextInt(6) // 1..6 Objekte pro Gebiet
            val pool = poolFor(regionNames.getOrElse(region) { -1 })
            repeat(count) {
                val type = rng.pick(pool)
                val candidates = cells.filter { c ->
                    objects[c] == 0 && (type.walkable || c !in solutionCells)
                }
                if (candidates.isEmpty()) return@repeat
                objects[rng.pick(candidates)] = type.ordinal + 1
            }
        }
        return objects
    }
}
