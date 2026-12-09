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
    /** Teppich-Zellen (Ground-Layer): true = Teppich unter der Zelle. */
    val carpetCells: List<Boolean> = emptyList(),
    val givens: List<Int> = emptyList(),
    val solution: List<Int>,
    val victimCell: Int,
    val victimPerson: Int,
    val clues: List<MurdokuClue>,
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int>,
    /** Index pro Gebiet in R.array.murdoku_area_names. */
    val regionNames: List<Int>,
    /** Merkmale pro Person (Index person-1, gepackt via MurdokuTraits), leer = keine. */
    val attributes: List<Int> = emptyList(),
    /** Raumnamen als Freitext pro Gebiet (aus dem Theme), leer = Ressourcen-Namen. */
    val roomNames: List<String> = emptyList(),
    /** Theme-ID (z. B. "wohnung", "bauernhof"), leer = zufällig. */
    val themeId: String = "",
    /** Index des Farbkonzepts in [MurdokuColorSchemes.ALL]. */
    val colorSchemeIndex: Int = 0,
    /** Pro Zelle: Person auf dieser Zelle steht neben einem Fenster (Referenz: placeWindows). Leer = keine. */
    val windows: List<Boolean> = emptyList(),
    /** Pro Gebiet: Außenbereich (Referenz: Room.outside). Leer = alle innen. */
    val outsideRegions: List<Boolean> = emptyList(),
    /** Generator-Version, die das Level erzeugt hat (Konzept §11.1 Reproduzierbarkeit). */
    val generatorVersion: Int = GENERATOR_VERSION,
    /** Regel-Version der verwendeten Logik (Konzept §11.1). */
    val ruleVersion: Int = RULE_VERSION
) {
    /** Wandelt das generierte Level in das allgemeine Level-Format der App um. */
    fun toBundled(): BundledMurdokuLevel {
        val scheme = MurdokuColorSchemes.ALL.getOrElse(colorSchemeIndex) { MurdokuColorSchemes.DEFAULT }
        val regionCount = regions.max() + 1
        // Raumnamen: Freitext aus dem Theme, sonst Index in murdoku_area_names
        val bundledRoomNames: List<String> = if (roomNames.isNotEmpty()) {
            List(regionCount) { r -> roomNames.getOrElse(r) { "" } }
        } else emptyList()
        // Teppich: CARPET (ordinal+1) auf die carpetCells verteilen — die Top-Zelle
        // bleibt leer oder begehbar, der Teppich liegt darunter (Ground-Layer).
        val bundledObjects = objects.toMutableList()
        if (carpetCells.size == bundledObjects.size) {
            for (i in carpetCells.indices) {
                if (carpetCells[i] && bundledObjects[i] == 0) {
                    bundledObjects[i] = de.example.sudoku.model.MurdokuObject.CARPET.ordinal + 1
                }
            }
        }
        return BundledMurdokuLevel(
        title = title,
        size = size,
        regions = regions,
        regionNames = regionNames,
        objects = bundledObjects,
        names = names,
        attributes = attributes,
        // Opfer-Clue als Anzeigetext an der Opfer-Karte (logisch durch die Konstruktion wahr).
        clueTexts = MutableList(size) { "" }.also { if (victimPerson in 1..size) it[victimPerson - 1] = VICTIM_CLUE },
        structuredClues = clues,
        bundledGivens = givens,
        bundledSolution = solution,
        // Opfer-Person ist bekannt; die Position aus der Lösung bleibt Metadaten
        // (bundledVictimCell) – platziert wird das Opfer im Spiel vom Spieler (Issue #57).
        bundledVictimPerson = victimPerson,
        bundledVictimCell = victimCell,
        generated = true,
        generatedSeed = seed,
        difficulty = difficulty,
        roomNames = bundledRoomNames,
        // Boden-Textur folgt dem Raumnamen (Freitext oder Ressourcen-Name)
        regionFloorTypes = List(regionCount) { r ->
            val name = bundledRoomNames.getOrElse(r) { "" }
            if (name.isNotEmpty()) MurdokuFurnishing.floorForArea(name, scheme.floorTypes, r)
            else MurdokuFurnishing.floorForArea("", scheme.floorTypes, r)
        },
        regionFillColors = scheme.fillsFor(regionCount),
        regionEdgeColors = scheme.edgesFor(regionCount),
        regionTextureColors = scheme.texturesFor(regionCount),
        objectColors = scheme.objectColors,
        windows = windows,
        outsideRegions = outsideRegions
        )
    }

    companion object {
        const val SCHEMA = 1

        /** Clue-Text der Opfer-Karte in generierten Leveln. */
        const val VICTIM_CLUE = "War alleine mit dem Mörder"

        /** Aktuelle Generator-Version (Konzept §11.1: wird mit jedem Level gespeichert). */
        const val GENERATOR_VERSION = 2

        /** Aktuelle Regel-Version der Deduction/Clue-Logik. */
        const val RULE_VERSION = 1
    }
}
