package de.example.sudoku.logic.murdoku.generator

/**
 * Ein Farbkonzept für generierte Murdoku-Level, extrahiert aus den Asset-JSONs
 * (siehe [MurdokuColorSchemes]). Farben sind 0xRRGGBB.
 * Beim Generieren werden die Listen zyklisch auf die Gebiete abgebildet.
 */
data class MurdokuColorScheme(
    val name: String,
    /** Raum-Füllfarben (regionFillColors). */
    val fillColors: List<Long>,
    /** Raum-Kantenfarben (regionEdgeColors). */
    val edgeColors: List<Long>,
    /** Textur-Musterfarben (regionTextureColors), -1 = keine. */
    val textureColors: List<Long>,
    /** Boden-Textur pro Raum (regionFloorTypes). */
    val floorTypes: List<Int>,
    /** Objektfarben: Objekttyp (ordinal+1) → (Basis, Overlay). */
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap()
) {
    /** Bildet die Konzept-Listen zyklisch auf [count] Gebiete ab; leere Liste ⇒ Standard (leer bzw. -1). */
    fun fillsFor(count: Int): List<Long> =
        if (fillColors.isEmpty()) emptyList() else List(count) { i -> fillColors[i % fillColors.size] }
    fun edgesFor(count: Int): List<Long> =
        if (edgeColors.isEmpty()) emptyList() else List(count) { i -> edgeColors[i % edgeColors.size] }
    fun texturesFor(count: Int): List<Long> =
        if (textureColors.isEmpty()) List(count) { -1L } else List(count) { i -> textureColors[i % textureColors.size] }
    fun floorsFor(count: Int): List<Int> =
        if (floorTypes.isEmpty()) emptyList() else List(count) { i -> floorTypes[i % floorTypes.size] }
}
