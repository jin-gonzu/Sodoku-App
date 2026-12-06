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
    val regionNames: List<Int>
) {
    /** Wandelt das generierte Level in das allgemeine Level-Format der App um. */
    fun toBundled(): BundledMurdokuLevel = BundledMurdokuLevel(
        title = title,
        size = size,
        regions = regions,
        regionNames = regionNames,
        objects = objects,
        names = names,
        clueTexts = emptyList(),
        structuredClues = clues,
        bundledGivens = givens,
        bundledSolution = solution,
        bundledVictimCell = victimCell,
        bundledVictimPerson = victimPerson,
        difficulty = difficulty
    )

    companion object {
        const val SCHEMA = 1
    }
}
