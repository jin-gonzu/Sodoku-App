package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.model.MurdokuClue
import kotlinx.serialization.Serializable

/**
 * Ein zur Laufzeit generiertes Murdoku-Level. Wird als JSON gespeichert
 * (siehe [GeneratedLevelStore]), damit generierte Fälle wiederverwendet
 * und in der Level-Liste angezeigt werden können.
 */
@Serializable
data class GeneratedMurdokuLevel(
    val schema: Int = SCHEMA,
    val title: String,
    val size: Int,
    val seed: Long,
    val difficulty: String,
    val regions: List<Int>,
    val objects: List<Int> = emptyList(),
    val givens: List<Int> = emptyList(),
    val solution: List<Int>,
    val victimCell: Int,
    val victimPerson: Int,
    val clues: List<MurdokuClue>,
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int>,
    /** Index pro Gebiet in R.array.murdoku_area_names. */
    val regionNames: List<Int>,
    /** Index des Farbkonzepts in [MurdokuColorSchemes.ALL]. */
    val colorSchemeIndex: Int = 0
) {
    /** Wandelt das generierte Level in das allgemeine Level-Format der App um. */
    fun toBundled(): BundledMurdokuLevel {
        val scheme = MurdokuColorSchemes.ALL.getOrElse(colorSchemeIndex) { MurdokuColorSchemes.DEFAULT }
        val regionCount = regions.max() + 1
        return BundledMurdokuLevel(
        title = title,
        size = size,
        regions = regions,
        regionNames = regionNames,
        objects = objects,
        names = names,
        // Opfer-Clue als Anzeigetext an der Opfer-Karte (logisch durch die Konstruktion wahr).
        clueTexts = MutableList(size) { "" }.also { if (victimPerson in 1..size) it[victimPerson - 1] = VICTIM_CLUE },
        structuredClues = clues,
        bundledGivens = givens,
        bundledSolution = solution,
        // Opfer-Person ist bekannt, die Position setzt der Spieler (victimCell startet -1).
        bundledVictimPerson = victimPerson,
        generated = true,
        generatedSeed = seed,
        difficulty = difficulty,
        // Boden-Textur folgt dem Raumnamen (Garten → Gras, Terrasse → kein Gras, Bad → Wasser)
        regionFloorTypes = List(regionCount) { r ->
            MurdokuFurnishing.floorForArea(regionNames.getOrElse(r) { -1 }, scheme.floorTypes, r)
        },
        regionFillColors = scheme.fillsFor(regionCount),
        regionEdgeColors = scheme.edgesFor(regionCount),
        regionTextureColors = scheme.texturesFor(regionCount),
        objectColors = scheme.objectColors
        )
    }

    companion object {
        const val SCHEMA = 1

        /** Clue-Text der Opfer-Karte in generierten Leveln. */
        const val VICTIM_CLUE = "War alleine mit dem Mörder"
    }
}
