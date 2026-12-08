package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.model.MurdokuObject

/**
 * Archetyp-Rezepte für die Möblierung (portiert aus dem Referenzprojekt murdoku).
 *
 * Jeder Raum wird anhand seines Namens einem Archetyp zugeordnet (bath, kitchen, bedroom, …).
 * Jedes Rezept besteht aus:
 *  - [features]: definierende Objekte, die zuerst platziert werden (z. B. Bett im Schlafzimmer)
 *  - [fill]: gewichtete Füll-Blöcke, die den Raum bis [targetFill] auffüllen
 *  - [carpet]: Anteil der Zellen, der mit Teppich (Ground-Layer) belegt wird
 *
 * Ziel-Füllgrade orientieren sich an den handgebauten Referenz-Leveln (~30–53 % der Zellen
 * tragen ein Top-Objekt, Teppich liegt darunter).
 */
internal object MurdokuFurnishingRecipes {

    /** Ein definierendes Objekt, das zuerst platziert wird. */
    data class Feature(
        val type: MurdokuObject,
        val style: Style,
        val min: Int,
        val max: Int
    ) {
        enum class Style { RACK, PAIR, SINGLE, CLUSTER }
    }

    /** Ein gewichteter Füll-Block. */
    sealed class FillBlock {
        abstract val type: MurdokuObject
        abstract val weight: Int

        /** Tisch-/Desk-Insel: `size` benachbarte Zellen, umringt von bis zu `chairMax` Stühlen. */
        data class Set(override val type: MurdokuObject, val sizeMin: Int, val sizeMax: Int, val chairMax: Int, override val weight: Int = 1) : FillBlock()
        /** Eine Reihe von N Objekten entlang einer Wand. */
        data class Rack(override val type: MurdokuObject, val lenMin: Int, val lenMax: Int, override val weight: Int = 1) : FillBlock()
        /** N Objekte derselben Sorte gruppiert. */
        data class Cluster(override val type: MurdokuObject, val nMin: Int, val nMax: Int, override val weight: Int = 1) : FillBlock()
        /** Einzelnes Item. */
        data class Item(override val type: MurdokuObject, override val weight: Int = 1) : FillBlock()
    }

    data class Recipe(
        val features: List<Feature>,
        val fill: List<FillBlock>,
        val targetFill: Double,
        val carpet: Double
    )

    enum class Archetype {
        BATH, LAUNDRY, KITCHEN, BEDROOM, CELL, LIVING, MUSIC, DINING, OFFICE, LIBRARY,
        AUDITORIUM, STORAGE, LOCKERROOM, SHOP_AISLE, SHOP_CHILLED, CHECKOUT, WORKSHOP,
        PARKING, GYM, GREENHOUSE, GARDEN, DECK, PASTURE, FOREST, CAMP, LAKE, BARN,
        ANIMAL_COW, ANIMAL_PIG, ANIMAL_HEN, ANIMAL_STABLE,
        THRONE, GREATHALL, CHAPEL, DUNGEON, ARMORY, CELLAR, CHAMBER, OLD_KITCHEN, BAILEY, WALLWALK,
        POOL, KIDPOOL, SUNLAWN, SAUNA, SLIDE_TOWER, MASSAGE, RELAX, PLAYGROUND, GALLERY,
        GENERIC_INDOOR, GENERIC_OUTDOOR
    }

    // Hilfsfunktionen für kompakte Rezept-Definitionen
    private fun ft(type: MurdokuObject, style: Feature.Style, min: Int, max: Int) = Feature(type, style, min, max)
    private fun set(type: MurdokuObject, sMin: Int, sMax: Int, chairMax: Int, w: Int = 1) = FillBlock.Set(type, sMin, sMax, chairMax, w)
    private fun rk(type: MurdokuObject, lMin: Int, lMax: Int, w: Int = 1) = FillBlock.Rack(type, lMin, lMax, w)
    private fun cl(type: MurdokuObject, nMin: Int, nMax: Int, w: Int = 1) = FillBlock.Cluster(type, nMin, nMax, w)
    private fun it(type: MurdokuObject, w: Int = 1) = FillBlock.Item(type, w)


    val RECIPES: Map<Archetype, Recipe> = mapOf(
        Archetype.BATH to Recipe(
            features = listOf(ft(MurdokuObject.PORTABLE_TOILET, Feature.Style.SINGLE, 1, 1), ft(MurdokuObject.TRASHCAN, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(rk(MurdokuObject.SHELF, 1, 2, 2), it(MurdokuObject.PLANT, 2), it(MurdokuObject.TRASHCAN, 1), set(MurdokuObject.TABLE, 1, 1, 1, 1), it(MurdokuObject.CHAIR, 1)),
            targetFill = 0.34, carpet = 0.18
        ),
        Archetype.LAUNDRY to Recipe(
            features = listOf(ft(MurdokuObject.BOX, Feature.Style.RACK, 2, 3)),
            fill = listOf(rk(MurdokuObject.SHELF, 2, 3, 3), set(MurdokuObject.TABLE, 1, 2, 2, 2), it(MurdokuObject.BOX, 2), it(MurdokuObject.CRATE, 1), it(MurdokuObject.CHAIR, 1)),
            targetFill = 0.46, carpet = 0.12
        ),
        Archetype.KITCHEN to Recipe(
            features = listOf(ft(MurdokuObject.SAFE, Feature.Style.SINGLE, 1, 1)),
            fill = listOf(set(MurdokuObject.TABLE, 1, 3, 2, 4), rk(MurdokuObject.SHELF, 1, 2, 2), it(MurdokuObject.CRATE, 2), it(MurdokuObject.TRASHCAN, 1), it(MurdokuObject.BOX, 1), it(MurdokuObject.SAFE, 1), it(MurdokuObject.PLANT, 1)),
            targetFill = 0.42, carpet = 0.06
        ),
        Archetype.BEDROOM to Recipe(
            features = listOf(ft(MurdokuObject.BED, Feature.Style.PAIR, 1, 2), ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 0, 1), ft(MurdokuObject.TV, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(it(MurdokuObject.SHELF, 2), set(MurdokuObject.TABLE, 1, 1, 1, 1), it(MurdokuObject.PLANT, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.44, carpet = 0.1
        ),
        Archetype.CELL to Recipe(
            features = listOf(ft(MurdokuObject.BED, Feature.Style.PAIR, 1, 1), ft(MurdokuObject.PORTABLE_TOILET, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(it(MurdokuObject.SHELF, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.4, carpet = 0.05
        ),
        Archetype.LIVING to Recipe(
            features = listOf(ft(MurdokuObject.TV, Feature.Style.SINGLE, 1, 1), ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(set(MurdokuObject.TABLE, 1, 2, 4, 3), it(MurdokuObject.SHELF, 2), it(MurdokuObject.PLANT, 2), it(MurdokuObject.CHAIR, 1), it(MurdokuObject.PIANO, 1), it(MurdokuObject.FIRE, 1)),
            targetFill = 0.42, carpet = 0.16
        ),
        Archetype.MUSIC to Recipe(
            features = listOf(ft(MurdokuObject.PIANO, Feature.Style.SINGLE, 1, 1), ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(rk(MurdokuObject.CHAIR, 2, 4, 4), set(MurdokuObject.TABLE, 1, 1, 2, 1), it(MurdokuObject.SHELF, 1), it(MurdokuObject.PLANT, 2), it(MurdokuObject.CHAIR, 1)),
            targetFill = 0.4, carpet = 0.16
        ),
        Archetype.DINING to Recipe(
            features = emptyList(),
            fill = listOf(set(MurdokuObject.TABLE, 1, 4, 6, 6), it(MurdokuObject.PLANT, 1), rk(MurdokuObject.SHELF, 0, 1, 1)),
            targetFill = 0.52, carpet = 0.1
        ),
        Archetype.OFFICE to Recipe(
            features = listOf(ft(MurdokuObject.OLD_REGISTER, Feature.Style.SINGLE, 1, 2)),
            fill = listOf(set(MurdokuObject.TABLE, 1, 2, 4, 2), rk(MurdokuObject.SHELF, 2, 3, 2), rk(MurdokuObject.LOCKER, 1, 2, 1), it(MurdokuObject.PLANT, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.5, carpet = 0.08
        ),
        Archetype.LIBRARY to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.SHELF, 3, 5, 5), set(MurdokuObject.TABLE, 1, 2, 4, 2), it(MurdokuObject.PLANT, 1)),
            targetFill = 0.5, carpet = 0.1
        ),
        Archetype.AUDITORIUM to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.CHAIR, 4, 7, 5), it(MurdokuObject.PLANT, 1)),
            targetFill = 0.45, carpet = 0.1
        ),
        Archetype.STORAGE to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.SHELF, 3, 5, 4), it(MurdokuObject.BOX, 3), it(MurdokuObject.CRATE, 3), rk(MurdokuObject.LOCKER, 1, 2, 1)),
            targetFill = 0.48, carpet = 0.0
        ),
        Archetype.LOCKERROOM to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.LOCKER, 3, 5, 4), rk(MurdokuObject.CHAIR, 2, 3, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.46, carpet = 0.1
        ),
        Archetype.SHOP_AISLE to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.SHELF, 3, 5, 5), it(MurdokuObject.CRATE, 2), it(MurdokuObject.BOX, 2), it(MurdokuObject.TRASHCAN, 1), set(MurdokuObject.TABLE, 1, 2, 0, 1)),
            targetFill = 0.46, carpet = 0.12
        ),
        Archetype.SHOP_CHILLED to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.SAFE, 3, 5, 5), it(MurdokuObject.CRATE, 2), it(MurdokuObject.BOX, 1)),
            targetFill = 0.48, carpet = 0.1
        ),
        Archetype.CHECKOUT to Recipe(
            features = listOf(ft(MurdokuObject.REGISTER, Feature.Style.SINGLE, 1, 3)),
            fill = listOf(rk(MurdokuObject.SHELF, 1, 2, 2), it(MurdokuObject.REGISTER, 2), set(MurdokuObject.TABLE, 1, 1, 1, 1), it(MurdokuObject.CRATE, 1), it(MurdokuObject.TRASHCAN, 1)),
            targetFill = 0.5, carpet = 0.08
        ),
        Archetype.WORKSHOP to Recipe(
            features = listOf(ft(MurdokuObject.CAR, Feature.Style.PAIR, 0, 1)),
            fill = listOf(rk(MurdokuObject.SHELF, 2, 3, 3), rk(MurdokuObject.LOCKER, 1, 2, 2), it(MurdokuObject.BOX, 2), it(MurdokuObject.CRATE, 2), it(MurdokuObject.OIL, 1), it(MurdokuObject.TRASHCAN, 1)),
            targetFill = 0.44, carpet = 0.0
        ),
        Archetype.PARKING to Recipe(
            features = listOf(ft(MurdokuObject.CAR, Feature.Style.PAIR, 3, 6)),
            fill = listOf(it(MurdokuObject.TRASHCAN, 2), it(MurdokuObject.RUBBLE, 2), it(MurdokuObject.BOULDER, 1)),
            targetFill = 0.42, carpet = 0.0
        ),
        Archetype.GYM to Recipe(
            features = listOf(ft(MurdokuObject.PUNCHING_BAG, Feature.Style.CLUSTER, 2, 4)),
            fill = listOf(rk(MurdokuObject.LOCKER, 1, 2, 2), it(MurdokuObject.PUNCHING_BAG, 2), set(MurdokuObject.TABLE, 1, 1, 1, 1), it(MurdokuObject.BOX, 1), it(MurdokuObject.DUMBBELL, 2)),
            targetFill = 0.34, carpet = 0.18
        ),
        Archetype.GREENHOUSE to Recipe(
            features = emptyList(),
            fill = listOf(cl(MurdokuObject.PLANT, 3, 5, 5), cl(MurdokuObject.SHRUB, 2, 4, 3), rk(MurdokuObject.SHELF, 1, 2, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.5, carpet = 0.0
        ),
        Archetype.GARDEN to Recipe(
            features = listOf(ft(MurdokuObject.TREE, Feature.Style.CLUSTER, 1, 3), ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 0, 1), ft(MurdokuObject.FIRE, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(cl(MurdokuObject.SHRUB, 2, 4, 3), cl(MurdokuObject.PLANT, 2, 3, 2), it(MurdokuObject.TREE, 2), it(MurdokuObject.BOULDER, 2), it(MurdokuObject.RUBBLE, 1), it(MurdokuObject.SHRUB, 2), it(MurdokuObject.OIL, 2), it(MurdokuObject.HAMMOCK, 1)),
            targetFill = 0.3, carpet = 0.0
        ),
        Archetype.DECK to Recipe(
            features = listOf(ft(MurdokuObject.FIRE, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(set(MurdokuObject.TABLE, 1, 2, 4, 4), cl(MurdokuObject.PLANT, 2, 3, 3), it(MurdokuObject.PLANT, 2), it(MurdokuObject.CHAIR, 1), it(MurdokuObject.HAMMOCK, 1), it(MurdokuObject.SHRUB, 1), it(MurdokuObject.LAMPOST, 1)),
            targetFill = 0.34, carpet = 0.0
        ),
        Archetype.PASTURE to Recipe(
            features = listOf(ft(MurdokuObject.BEAR, Feature.Style.CLUSTER, 0, 1), ft(MurdokuObject.HORSE, Feature.Style.CLUSTER, 0, 1), ft(MurdokuObject.SACK, Feature.Style.CLUSTER, 0, 2)),
            fill = listOf(cl(MurdokuObject.PIG, 2, 3, 2), it(MurdokuObject.SACK, 3), it(MurdokuObject.TREE, 2), it(MurdokuObject.SHRUB, 2), it(MurdokuObject.OIL, 2), it(MurdokuObject.BOULDER, 1)),
            targetFill = 0.3, carpet = 0.0
        ),
        Archetype.BARN to Recipe(
            features = listOf(ft(MurdokuObject.SACK, Feature.Style.CLUSTER, 2, 3), ft(MurdokuObject.CARRIAGE, Feature.Style.PAIR, 0, 1)),
            fill = listOf(it(MurdokuObject.SACK, 3), it(MurdokuObject.CRATE, 2), it(MurdokuObject.BARREL, 1), it(MurdokuObject.BOX, 1), it(MurdokuObject.OIL, 1)),
            targetFill = 0.44, carpet = 0.0
        ),
        Archetype.FOREST to Recipe(
            features = listOf(ft(MurdokuObject.TREE, Feature.Style.CLUSTER, 2, 4), ft(MurdokuObject.PYROFIRE, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(cl(MurdokuObject.TREE, 2, 4, 4), cl(MurdokuObject.SHRUB, 2, 4, 3), it(MurdokuObject.BOULDER, 2), it(MurdokuObject.OIL, 1), it(MurdokuObject.RUBBLE, 1), it(MurdokuObject.BEAR, 1), it(MurdokuObject.HAMMOCK, 1)),
            targetFill = 0.34, carpet = 0.0
        ),
        Archetype.CAMP to Recipe(
            features = listOf(ft(MurdokuObject.PYROFIRE, Feature.Style.SINGLE, 0, 1), ft(MurdokuObject.TREE, Feature.Style.SINGLE, 1, 2), ft(MurdokuObject.SACK, Feature.Style.CLUSTER, 0, 2)),
            fill = listOf(it(MurdokuObject.FIRE, 1), set(MurdokuObject.TABLE, 1, 1, 4, 2), it(MurdokuObject.CHAIR, 1), it(MurdokuObject.SACK, 2), it(MurdokuObject.HAMMOCK, 1), it(MurdokuObject.CRATE, 2), it(MurdokuObject.BOX, 1), it(MurdokuObject.TRASHCAN, 1), cl(MurdokuObject.SHRUB, 1, 3, 2), it(MurdokuObject.OIL, 1), it(MurdokuObject.BEAR, 1)),
            targetFill = 0.34, carpet = 0.0
        ),
        Archetype.LAKE to Recipe(
            features = listOf(ft(MurdokuObject.BOAT, Feature.Style.PAIR, 0, 1), ft(MurdokuObject.LILY_PAD, Feature.Style.CLUSTER, 1, 3)),
            fill = listOf(cl(MurdokuObject.LILY_PAD, 2, 4, 5), it(MurdokuObject.OIL, 1), it(MurdokuObject.SHARK, 1)),
            targetFill = 0.22, carpet = 0.0
        ),
        Archetype.ANIMAL_COW to Recipe(
            features = listOf(ft(MurdokuObject.BEAR, Feature.Style.CLUSTER, 2, 3)),
            fill = listOf(it(MurdokuObject.PIG, 3), it(MurdokuObject.SACK, 2), it(MurdokuObject.CRATE, 2), it(MurdokuObject.OIL, 2), it(MurdokuObject.SHRUB, 1)),
            targetFill = 0.44, carpet = 0.0
        ),
        Archetype.ANIMAL_PIG to Recipe(
            features = listOf(ft(MurdokuObject.PIG, Feature.Style.CLUSTER, 3, 5)),
            fill = listOf(it(MurdokuObject.PIG, 3), it(MurdokuObject.SACK, 1), it(MurdokuObject.CRATE, 2), it(MurdokuObject.OIL, 2)),
            targetFill = 0.42, carpet = 0.0
        ),
        Archetype.ANIMAL_HEN to Recipe(
            features = listOf(ft(MurdokuObject.CAT, Feature.Style.CLUSTER, 3, 5)),
            fill = listOf(it(MurdokuObject.CAT, 3), it(MurdokuObject.SACK, 1), it(MurdokuObject.CRATE, 2), it(MurdokuObject.SHRUB, 1)),
            targetFill = 0.44, carpet = 0.0
        ),
        Archetype.ANIMAL_STABLE to Recipe(
            features = listOf(ft(MurdokuObject.HORSE, Feature.Style.CLUSTER, 2, 4), ft(MurdokuObject.CARRIAGE, Feature.Style.PAIR, 0, 1)),
            fill = listOf(it(MurdokuObject.HORSE, 2), it(MurdokuObject.SACK, 2), it(MurdokuObject.CRATE, 2), it(MurdokuObject.OIL, 1)),
            targetFill = 0.44, carpet = 0.0
        ),
        Archetype.THRONE to Recipe(
            features = listOf(ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 1, 1)),
            fill = listOf(it(MurdokuObject.STATUE, 3), it(MurdokuObject.PLANT, 1), it(MurdokuObject.LAMPOST, 2)),
            targetFill = 0.3, carpet = 0.22
        ),
        Archetype.GREATHALL to Recipe(
            features = listOf(ft(MurdokuObject.FIRE, Feature.Style.SINGLE, 1, 1)),
            fill = listOf(set(MurdokuObject.TABLE, 2, 4, 6, 5), it(MurdokuObject.LAMPOST, 2), it(MurdokuObject.STATUE, 1)),
            targetFill = 0.5, carpet = 0.08
        ),
        Archetype.CHAPEL to Recipe(
            features = listOf(ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 1, 1), ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 1, 2)),
            fill = listOf(rk(MurdokuObject.CHAIR, 3, 5, 5), it(MurdokuObject.LAMPOST, 2), it(MurdokuObject.PLANT, 1)),
            targetFill = 0.42, carpet = 0.06
        ),
        Archetype.DUNGEON to Recipe(
            features = listOf(ft(MurdokuObject.SACK, Feature.Style.CLUSTER, 1, 2)),
            fill = listOf(it(MurdokuObject.BARREL, 2), it(MurdokuObject.RUBBLE, 2), it(MurdokuObject.CRATE, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.4, carpet = 0.0
        ),
        Archetype.ARMORY to Recipe(
            features = listOf(ft(MurdokuObject.LOCKER, Feature.Style.RACK, 2, 3)),
            fill = listOf(rk(MurdokuObject.LOCKER, 1, 2, 2), it(MurdokuObject.CRATE, 2), it(MurdokuObject.BOX, 1), it(MurdokuObject.ROPE, 2)),
            targetFill = 0.46, carpet = 0.0
        ),
        Archetype.CELLAR to Recipe(
            features = listOf(ft(MurdokuObject.BARREL, Feature.Style.CLUSTER, 2, 4)),
            fill = listOf(it(MurdokuObject.BARREL, 3), rk(MurdokuObject.SHELF, 1, 2, 2), it(MurdokuObject.CRATE, 2), it(MurdokuObject.BOX, 1)),
            targetFill = 0.46, carpet = 0.0
        ),
        Archetype.CHAMBER to Recipe(
            features = listOf(ft(MurdokuObject.BED, Feature.Style.PAIR, 1, 1), ft(MurdokuObject.FIRE, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(it(MurdokuObject.LAMPOST, 2), it(MurdokuObject.SHELF, 1), set(MurdokuObject.TABLE, 1, 1, 1, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.4, carpet = 0.14
        ),
        Archetype.OLD_KITCHEN to Recipe(
            features = listOf(ft(MurdokuObject.FIRE, Feature.Style.SINGLE, 1, 1)),
            fill = listOf(set(MurdokuObject.TABLE, 1, 3, 2, 3), it(MurdokuObject.BARREL, 2), it(MurdokuObject.CRATE, 2), rk(MurdokuObject.SHELF, 1, 2, 1), it(MurdokuObject.BOX, 1)),
            targetFill = 0.42, carpet = 0.0
        ),
        Archetype.BAILEY to Recipe(
            features = listOf(ft(MurdokuObject.TREE, Feature.Style.SINGLE, 0, 1), ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 0, 1), ft(MurdokuObject.CARRIAGE, Feature.Style.PAIR, 0, 1)),
            fill = listOf(it(MurdokuObject.BARREL, 2), it(MurdokuObject.CRATE, 1), it(MurdokuObject.SACK, 1), it(MurdokuObject.BOULDER, 1), it(MurdokuObject.SHRUB, 1), it(MurdokuObject.RUBBLE, 1)),
            targetFill = 0.26, carpet = 0.0
        ),
        Archetype.WALLWALK to Recipe(
            features = emptyList(),
            fill = listOf(it(MurdokuObject.BARREL, 1), it(MurdokuObject.CRATE, 1), it(MurdokuObject.RUBBLE, 1), it(MurdokuObject.BOULDER, 1)),
            targetFill = 0.18, carpet = 0.0
        ),
        Archetype.POOL to Recipe(
            features = emptyList(),
            fill = listOf(it(MurdokuObject.LILY_PAD, 1), it(MurdokuObject.BOAT, 1)),
            targetFill = 0.05, carpet = 0.0
        ),
        Archetype.KIDPOOL to Recipe(
            features = emptyList(),
            fill = emptyList(),
            targetFill = 0.02, carpet = 0.0
        ),
        Archetype.SUNLAWN to Recipe(
            features = listOf(ft(MurdokuObject.HAMMOCK, Feature.Style.SINGLE, 1, 2), ft(MurdokuObject.BOULDER, Feature.Style.CLUSTER, 0, 1)),
            fill = listOf(cl(MurdokuObject.HAMMOCK, 2, 3, 4), it(MurdokuObject.HAMMOCK, 2), it(MurdokuObject.SHRUB, 1), it(MurdokuObject.TREE, 1), it(MurdokuObject.TRASHCAN, 1)),
            targetFill = 0.34, carpet = 0.0
        ),
        Archetype.SAUNA to Recipe(
            features = emptyList(),
            fill = listOf(rk(MurdokuObject.CHAIR, 2, 4, 4), it(MurdokuObject.LAMPOST, 1), it(MurdokuObject.PLANT, 1)),
            targetFill = 0.36, carpet = 0.0
        ),
        Archetype.SLIDE_TOWER to Recipe(
            features = listOf(ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 1, 2)),
            fill = listOf(it(MurdokuObject.STATUE, 1), rk(MurdokuObject.CHAIR, 1, 2, 1), it(MurdokuObject.TRASHCAN, 1), it(MurdokuObject.SHRUB, 1)),
            targetFill = 0.3, carpet = 0.0
        ),
        Archetype.MASSAGE to Recipe(
            features = listOf(ft(MurdokuObject.BED, Feature.Style.PAIR, 1, 1), ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 0, 2)),
            fill = listOf(it(MurdokuObject.PLANT, 2), it(MurdokuObject.LAMPOST, 1), rk(MurdokuObject.SHELF, 1, 1, 1), set(MurdokuObject.TABLE, 1, 1, 0, 1)),
            targetFill = 0.36, carpet = 0.15
        ),
        Archetype.RELAX to Recipe(
            features = listOf(ft(MurdokuObject.HAMMOCK, Feature.Style.CLUSTER, 2, 3), ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(it(MurdokuObject.HAMMOCK, 2), it(MurdokuObject.PLANT, 2), it(MurdokuObject.LAMPOST, 1), set(MurdokuObject.TABLE, 1, 1, 0, 1)),
            targetFill = 0.36, carpet = 0.2
        ),
        Archetype.PLAYGROUND to Recipe(
            features = listOf(ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 1, 1)),
            fill = listOf(it(MurdokuObject.STATUE, 1), cl(MurdokuObject.SHRUB, 1, 3, 2), it(MurdokuObject.TREE, 1), it(MurdokuObject.CHAIR, 1), it(MurdokuObject.TRASHCAN, 1), it(MurdokuObject.OIL, 1)),
            targetFill = 0.26, carpet = 0.0
        ),
        Archetype.GALLERY to Recipe(
            features = listOf(ft(MurdokuObject.PAINTING, Feature.Style.SINGLE, 1, 3), ft(MurdokuObject.STATUE, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(it(MurdokuObject.PAINTING, 2), it(MurdokuObject.STATUE, 2), it(MurdokuObject.PLANT, 2), it(MurdokuObject.SHELF, 1)),
            targetFill = 0.34, carpet = 0.12
        ),
        Archetype.GENERIC_INDOOR to Recipe(
            features = listOf(ft(MurdokuObject.LAMPOST, Feature.Style.SINGLE, 0, 1)),
            fill = listOf(set(MurdokuObject.TABLE, 1, 2, 4, 2), rk(MurdokuObject.SHELF, 1, 2, 2), it(MurdokuObject.PLANT, 1), it(MurdokuObject.BOX, 1), it(MurdokuObject.CHAIR, 1)),
            targetFill = 0.4, carpet = 0.2
        ),
        Archetype.GENERIC_OUTDOOR to Recipe(
            features = listOf(ft(MurdokuObject.TREE, Feature.Style.CLUSTER, 1, 3)),
            fill = listOf(cl(MurdokuObject.SHRUB, 2, 4, 2), it(MurdokuObject.TREE, 2), it(MurdokuObject.BOULDER, 2), it(MurdokuObject.RUBBLE, 1), it(MurdokuObject.SHRUB, 2)),
            targetFill = 0.38, carpet = 0.0
        )
    )

    /** Explizites Mapping Raumnamen (klein, ohne Präfix) → Archetyp. */
    private val ARCHETYPE_OF: Map<String, Archetype> = mapOf(
        "badezimmer" to Archetype.BATH, "bad" to Archetype.BATH, "gästebad" to Archetype.BATH, "wc" to Archetype.BATH, "dusche" to Archetype.BATH, "showers" to Archetype.BATH,
        "waschküche" to Archetype.LAUNDRY, "hauswirtschaftsraum" to Archetype.LAUNDRY, "laundry" to Archetype.LAUNDRY,
        "küche" to Archetype.KITCHEN, "speisekammer" to Archetype.KITCHEN, "spülküche" to Archetype.KITCHEN, "vorbereitungsraum" to Archetype.KITCHEN, "molkerei" to Archetype.KITCHEN, "burgküche" to Archetype.OLD_KITCHEN,
        "schlafzimmer" to Archetype.BEDROOM, "gästezimmer" to Archetype.BEDROOM, "kinderzimmer" to Archetype.BEDROOM, "kinderzimmer 1" to Archetype.BEDROOM, "kinderzimmer 2" to Archetype.BEDROOM, "hütte" to Archetype.BEDROOM,
        "zelle 1" to Archetype.CELL, "zelle 2" to Archetype.CELL,
        "wohnzimmer" to Archetype.LIVING, "lounge" to Archetype.LIVING, "empfang" to Archetype.LIVING, "foyer" to Archetype.LIVING, "flur" to Archetype.LIVING, "pausenraum" to Archetype.LIVING, "wartebereich" to Archetype.LIVING, "bar" to Archetype.DINING, "bauernhaus" to Archetype.LIVING, "spielzimmer" to Archetype.LIVING, "ballsaal" to Archetype.LIVING, "wintergarten" to Archetype.LIVING,
        "musikzimmer" to Archetype.MUSIC,
        "esszimmer" to Archetype.DINING, "speisesaal" to Archetype.DINING, "cafeteria" to Archetype.DINING,
        "arbeitszimmer" to Archetype.OFFICE, "büro" to Archetype.OFFICE, "großraumbüro" to Archetype.OFFICE, "chefbüro" to Archetype.OFFICE, "besprechungsraum" to Archetype.OFFICE, "sekretariat" to Archetype.OFFICE, "direktor" to Archetype.OFFICE, "labor" to Archetype.OFFICE, "kriminaltechnik" to Archetype.OFFICE, "verhörraum" to Archetype.OFFICE, "untersuchungszimmer" to Archetype.OFFICE, "op" to Archetype.OFFICE, "röntgen" to Archetype.OFFICE, "klassenzimmer" to Archetype.OFFICE, "lehrerzimmer" to Archetype.OFFICE, "serverraum" to Archetype.OFFICE, "kopierraum" to Archetype.OFFICE, "druckraum" to Archetype.OFFICE,
        "bibliothek" to Archetype.LIBRARY,
        "aula" to Archetype.AUDITORIUM,
        "lager" to Archetype.STORAGE, "abstellraum" to Archetype.STORAGE, "keller" to Archetype.STORAGE, "dachboden" to Archetype.STORAGE, "archiv" to Archetype.STORAGE, "asservatenkammer" to Archetype.STORAGE, "teilelager" to Archetype.STORAGE, "reifenlager" to Archetype.STORAGE, "schuppen" to Archetype.STORAGE,
        "weinkeller" to Archetype.CELLAR,
        "garderobe" to Archetype.LOCKERROOM,
        "waffenkammer" to Archetype.ARMORY, "torhaus" to Archetype.ARMORY,
        "snacks" to Archetype.SHOP_AISLE, "getränke" to Archetype.SHOP_AISLE, "metzgerei" to Archetype.SHOP_AISLE, "obst" to Archetype.SHOP_AISLE, "gemüse" to Archetype.SHOP_AISLE, "käse" to Archetype.SHOP_AISLE, "bäckerei" to Archetype.SHOP_AISLE, "spielzeug" to Archetype.SHOP_AISLE, "drogerie" to Archetype.SHOP_AISLE, "kiosk" to Archetype.SHOP_AISLE,
        "kühlregal" to Archetype.SHOP_CHILLED, "tiefkühl" to Archetype.SHOP_CHILLED, "kühlraum" to Archetype.SHOP_CHILLED,
        "kasse" to Archetype.CHECKOUT,
        "werkstatt" to Archetype.WORKSHOP, "garage" to Archetype.WORKSHOP, "montage" to Archetype.WORKSHOP, "lackiererei" to Archetype.WORKSHOP, "prüfstand" to Archetype.WORKSHOP, "waschhalle" to Archetype.WORKSHOP, "tankstelle" to Archetype.WORKSHOP,
        "parkplatz" to Archetype.PARKING,
        "turnhalle" to Archetype.GYM,
        "gewächshaus" to Archetype.GREENHOUSE,
        "hof" to Archetype.GARDEN, "garten" to Archetype.GARDEN, "feld" to Archetype.GARDEN, "teich" to Archetype.GARDEN, "pausenhof" to Archetype.PLAYGROUND,
        "balkon" to Archetype.DECK, "terrasse" to Archetype.DECK, "veranda" to Archetype.DECK,
        "weide" to Archetype.PASTURE,
        "kuhstall" to Archetype.ANIMAL_COW, "schweinestall" to Archetype.ANIMAL_PIG, "hühnerstall" to Archetype.ANIMAL_HEN, "pferdestall" to Archetype.ANIMAL_STABLE, "scheune" to Archetype.BARN,
        "wald" to Archetype.FOREST, "lichtung" to Archetype.FOREST,
        "zeltplatz 1" to Archetype.CAMP, "zeltplatz 2" to Archetype.CAMP, "lagerfeuer" to Archetype.CAMP, "picknickplatz" to Archetype.CAMP,
        "see" to Archetype.LAKE, "steg" to Archetype.LAKE, "burggraben" to Archetype.LAKE,
        "thronsaal" to Archetype.THRONE, "rittersaal" to Archetype.GREATHALL, "kapelle" to Archetype.CHAPEL, "verlies" to Archetype.DUNGEON,
        "turmzimmer" to Archetype.CHAMBER, "kammer" to Archetype.CHAMBER, "zinnen" to Archetype.WALLWALK, "innenhof" to Archetype.BAILEY,
        "hauptbecken" to Archetype.POOL, "kinderbecken" to Archetype.KIDPOOL, "liegewiese" to Archetype.SUNLAWN, "sauna" to Archetype.SAUNA, "dampfbad" to Archetype.SAUNA,
        "rutschturm" to Archetype.SLIDE_TOWER, "massageraum" to Archetype.MASSAGE, "ruheraum" to Archetype.RELAX,
        "spielplatz" to Archetype.PLAYGROUND,
        "eingangshalle" to Archetype.GALLERY, "hauptausstellung" to Archetype.GALLERY, "sonderausstellung" to Archetype.GALLERY
    )

    /** Keyword-Fallback für nicht explizit gemappte Raumnamen. */
    fun keywordArchetype(nameLower: String, outside: Boolean): Archetype {
        fun has(vararg words: String) = words.any { nameLower.contains(it) }
        if (has("kuh", "cow")) return Archetype.ANIMAL_COW
        if (has("schwein", "pig")) return Archetype.ANIMAL_PIG
        if (has("huhn", "hähn", "hen", "chick")) return Archetype.ANIMAL_HEN
        if (has("pferd", "stall", "horse", "stable")) return Archetype.ANIMAL_STABLE
        if (has("scheune", "heu", "barn", "hay")) return Archetype.BARN
        if (outside) {
            if (has("park")) return Archetype.PARKING
            if (has("weide", "wiese", "pasture", "meadow")) return Archetype.PASTURE
            if (has("terrasse", "balkon", "patio", "deck", "veranda", "porch")) return Archetype.DECK
            return Archetype.GARDEN
        }
        if (has("bad", "toilet", "wc", "dusche", "shower", "bath")) return Archetype.BATH
        if (has("wasch", "laundr", "utility")) return Archetype.LAUNDRY
        if (has("küche", "kitchen", "pantry", "spül", "molkerei", "dairy")) return Archetype.KITCHEN
        if (has("schlaf", "bett", "bed", "zimmer", "room", "suite", "ward", "gast")) return Archetype.BEDROOM
        if (has("lager", "abstell", "keller", "dachboden", "archiv", "storage", "store", "stock", "shed")) return Archetype.STORAGE
        if (has("werkstatt", "garage", "montage", "lackier", "prüf", "wasch", "tank", "repair", "craft")) return Archetype.WORKSHOP
        if (has("essen", "dining", "restaurant", "cafe", "bar", "speise", "cafeteria")) return Archetype.DINING
        if (has("büro", "office", "study", "besprech", "meeting", "server", "labor", "class", "lehrer", "direktor", "sekretariat", "verhör", "untersuch", "röntgen", "op")) return Archetype.OFFICE
        if (has("wohn", "living", "lounge", "lobby", "foyer", "flur", "empfang", "warte", "pausen", "spielzimmer", "bauernhaus")) return Archetype.LIVING
        if (has("bibliothek", "library", "archiv")) return Archetype.LIBRARY
        if (has("aula", "auditorium", "assembly")) return Archetype.AUDITORIUM
        if (has("turnhalle", "gym", "fitness")) return Archetype.GYM
        if (has("gewächshaus", "greenhouse")) return Archetype.GREENHOUSE
        if (has("galerie", "gallery", "ausstellung", "museum", "eingangshalle")) return Archetype.GALLERY
        if (has("kasse", "checkout", "till")) return Archetype.CHECKOUT
        if (has("kühl", "chilled", "frozen", "cold", "tiefkühl")) return Archetype.SHOP_CHILLED
        if (has("regal", "aisle", "snack", "getränke", "obst", "gemüse", "käse", "bäckerei", "spielzeug", "drogerie", "metzgerei")) return Archetype.SHOP_AISLE
        if (has("weinkeller", "cellar")) return Archetype.CELLAR
        if (has("waffen", "armory", "armor")) return Archetype.ARMORY
        if (has("thron", "throne")) return Archetype.THRONE
        if (has("kapelle", "chapel", "church")) return Archetype.CHAPEL
        if (has("verlies", "dungeon")) return Archetype.DUNGEON
        if (has("sauna", "steam")) return Archetype.SAUNA
        if (has("pool", "becken")) return Archetype.POOL
        if (has("spielplatz", "playground")) return Archetype.PLAYGROUND
        if (has("wald", "forest", "lichtung")) return Archetype.FOREST
        if (has("zelt", "camp", "lagerfeuer", "picknick")) return Archetype.CAMP
        if (has("see", "lake", "steg", "jetty", "graben", "moat")) return Archetype.LAKE
        if (has("masseur", "massage", "relax", "ruheraum")) return Archetype.MASSAGE
        if (has("rutsche", "slide")) return Archetype.SLIDE_TOWER
        if (has("liegewiese", "lawn", "sonnenwiese")) return Archetype.SUNLAWN
        return if (outside) Archetype.GENERIC_OUTDOOR else Archetype.GENERIC_INDOOR
    }

    /** Archetyp eines Raums anhand seines Namens und ob er outdoor ist. */
    fun archetypeOf(roomName: String, outside: Boolean): Archetype {
        // trim() härtet gegen führende/nachstehende Leerzeichen in Theme-Raumnamen (Issue #52)
        val key = roomName.trim().lowercase().removePrefix("room.")
        return ARCHETYPE_OF[key] ?: keywordArchetype(key, outside)
    }

    /** Alle Objekttypen, die ein Rezept platzieren kann (für Theme-Default-Kits). */
    fun recipeTypes(recipe: Recipe): Set<MurdokuObject> {
        val types = mutableSetOf<MurdokuObject>()
        for (f in recipe.features) types.add(f.type)
        for (b in recipe.fill) {
            types.add(b.type)
            if (b is FillBlock.Set) types.add(MurdokuObject.CHAIR)
        }
        if (recipe.carpet > 0) types.add(MurdokuObject.CARPET)
        return types
    }

    /** Natürliches Objekt-Palette für eine Menge Raumnamen (z. B. Theme-Vorauswahl). */
    fun kitFor(roomNames: List<String>, outdoorNames: List<String>): Set<MurdokuObject> {
        val outdoor = outdoorNames.map { it.lowercase() }.toSet()
        val types = mutableSetOf<MurdokuObject>()
        for (name in roomNames) {
            val arch = archetypeOf(name, outdoor.contains(name.lowercase()))
            types.addAll(recipeTypes(RECIPES[arch] ?: RECIPES.getValue(Archetype.GENERIC_INDOOR)))
        }
        return types
    }
}
