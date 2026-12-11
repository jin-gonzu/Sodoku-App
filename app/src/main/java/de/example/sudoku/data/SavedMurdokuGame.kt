package de.example.sudoku.data

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.VOID_REGION
import de.example.sudoku.model.splitGroundLayer
import de.example.sudoku.model.walkableCellsOf
import kotlinx.serialization.Serializable

/** Ein Undo-Schritt (Referenz storage.ts: die komplette Undo-Historie wird persistiert). */
@Serializable
data class SavedMurdokuUndo(
    val values: List<Int>,
    val marks: List<Int>,
    val notes: List<Int>,
    val selectedCell: Int,
    val selectedPerson: Int,
    val victimCell: Int,
    val victimPerson: Int
)

/** Serialisierbarer Murdoku-Spielstand (eigenes Spiel, eigene Schlüssel). */
@Serializable
data class SavedMurdokuGame(
    val difficulty: Difficulty = Difficulty.EASY,
    val size: Int,
    /** Breite des Bretts in Spalten (E2); -1 = alter Spielstand = quadratisch ([size]). */
    val width: Int = -1,
    /** Hoehe des Bretts in Zeilen (E2); -1 = alter Spielstand = quadratisch ([size]). */
    val height: Int = -1,
    val regions: List<Int>,
    val victimCell: Int,
    val victimPerson: Int,
    val givens: List<Int>,
    val clues: List<MurdokuClue>,
    /** Top-Objekt pro Feld (0 = keins; Referenz Tile.top); fehlt die Liste (alter Spielstand), gibt es keine Objekte. */
    val objects: List<Int> = emptyList(),
    /** Boden-Objekt pro Feld (0 = keins; Referenz Tile.ground, praktisch nur CARPET); alt = leer. */
    val ground: List<Int> = emptyList(),
    /** Zellen mit begehbarem Objekt; fehlt die Liste, ist nichts begehbar. */
    val walkable: List<Int> = emptyList(),
    val solution: List<Int>,
    val values: List<Int>,
    /** ✕-Markierungen: Bitmaske pro Feld (Bit p-1 = Person p ausgeschlossen). */
    val marks: List<Int> = emptyList(),
    /** Notizen: Bitmaske pro Feld (Bit p-1 = kleiner Buchstabe der Person p); leer = keine Notizen. */
    val notes: List<Int> = emptyList(),
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int> = emptyList(),
    /** Index pro Region in R.array.murdoku_area_names. */
    val regionNames: List<Int> = emptyList(),
    val selectedCell: Int = -1,
    val selectedPerson: Int = 1,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val elapsed: Int = 0,
    /** Titel eines festen Levels (leer bei generierten Fällen). */
    val levelTitle: String = "",
    /** Stabile Level-ID für den pro-Level-Spielstand-Schlüssel. */
    val levelId: String = "",
    /** Original-Clues als Freitext pro Person (Index person-1). */
    val customClueTexts: List<String> = emptyList(),
    /** Originale Lösungsschritte als Freitext. */
    val solutionHints: List<String> = emptyList(),
    /** Visuelle JSON-Angaben (abwärtskompatibel, leer = Standard). */
    val regionFloorTypes: List<Int> = emptyList(),
    val regionFillColors: List<Long> = emptyList(),
    val regionEdgeColors: List<Long> = emptyList(),
    val regionTextureColors: List<Long> = emptyList(),
    val carpetFrames: List<Int> = emptyList(),
    val objectFrames: List<Int> = emptyList(),
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap(),
    val personNames: List<String> = emptyList(),
    val roomNames: List<String> = emptyList(),
    val roomLabelPositions: Map<Int, Pair<Float, Float>> = emptyMap(),
    /** Komplette Undo-Historie (Referenz: pro Level persistiert, überlebt Reload). */
    val undo: List<SavedMurdokuUndo> = emptyList()
) {
    /** Wirft bei beschädigten Daten eine Exception – der Aufrufer fängt sie ab. */
    fun toState(): MurdokuState {
        // Rechteckige Bretter (E2): -1 = alter Spielstand -> quadratisch.
        val w = if (width > 0) width else size
        val h = if (height > 0) height else size
        val cells = w * h
        // Generator und Generate-Dialog erlauben 4..16 (MurdokuGenerator/MurdokuGenerateDefaults) –
        // alles Schmalere hier verwirft Spielstände still beim App-Start (Issue #32).
        require(size in 4..16)
        require(regions.size == cells && givens.size == cells && solution.size == cells && values.size == cells)
        require(objects.isEmpty() || objects.size == cells)
        require(objects.all { it in 0..MurdokuObject.entries.size })
        require(ground.isEmpty() || ground.size == cells)
        require(ground.all { it in 0..MurdokuObject.entries.size })
        // VOID_REGION (-1) ist erlaubt (Zelle ohne Raum, E2).
        require(regions.all { it >= VOID_REGION })
        require(walkable.all { it in 0 until cells })
        require(marks.isEmpty() || marks.size == cells)
        require(notes.isEmpty() || notes.size == cells)
        require((givens + solution + values + marks + notes).all { it >= 0 })
        require((givens + solution + values).all { it in 0..size })
        // Opfer: -1 = noch nicht positioniert (Asset-Level, Spieler platziert es);
        // generierte Level haben es als Vorgabe fest am Tatort (victimCell >= 0).
        require(victimCell in -1 until cells && victimPerson in -1..size)
        // Brett-Clues (suspect = 0) gelten brettweit und gehören zu keinem Verdächtigen.
        require(clues.all { it.isBoardClue || (it.suspect in 1..size && it.suspect != victimPerson) })
        require(names.isEmpty() || names.size == size)
        require(regionNames.isEmpty() || regionNames.all { it >= 0 })
        require(selectedCell in -1 until cells)
        require(selectedPerson in 1..size)
        // Migration alter Spielstände (vor E3): Der Teppich lag noch in objects
        // gemischt – auf die zwei Ebenen trennen (CARPET gehört auf den Boden).
        val (topObjects, groundObjects) = if (ground.isEmpty() && objects.isNotEmpty()) {
            splitGroundLayer(objects)
        } else {
            (if (objects.isEmpty()) List(cells) { 0 } else objects) to
                (if (ground.isEmpty()) List(cells) { 0 } else ground)
        }
        return MurdokuState(
            difficulty = difficulty,
            size = size,
            width = w,
            height = h,
            regions = regions,
            regionNames = regionNames,
            victimCell = victimCell,
            victimPerson = victimPerson,
            givens = givens,
            clues = clues,
            objects = topObjects,
            ground = groundObjects,
            // Alte Spielstände haben walkable leer persistiert – aus den Objekten neu
            // ableiten (Void-Zellen sind nie begehbar, Referenz isOccupiable).
            walkable = walkable.ifEmpty { walkableCellsOf(objects = topObjects, ground = groundObjects, regions = regions) },
            solution = solution,
            values = values,
            marks = if (marks.isEmpty()) List(cells) { 0 } else marks,
            notes = if (notes.isEmpty()) List(cells) { 0 } else notes,
            names = names,
            selectedCell = selectedCell,
            selectedPerson = selectedPerson,
            mistakes = mistakes,
            hints = hints,
            undoDepth = 0,
            isLoading = false,
            message = MurdokuMessage.Resumed,
            levelTitle = levelTitle,
            levelId = levelId,
            customClueTexts = customClueTexts,
            solutionHints = solutionHints,
            regionFloorTypes = regionFloorTypes,
            regionFillColors = regionFillColors,
            regionEdgeColors = regionEdgeColors,
            regionTextureColors = regionTextureColors,
            carpetFrames = carpetFrames,
            objectFrames = objectFrames,
            objectColors = objectColors,
            personNames = personNames,
            roomNames = roomNames,
            roomLabelPositions = roomLabelPositions
        )
    }

    companion object {
        fun from(s: MurdokuState, elapsed: Int, undo: List<SavedMurdokuUndo> = emptyList()) = SavedMurdokuGame(
            difficulty = s.difficulty,
            size = s.size,
            width = s.width,
            height = s.height,
            regions = s.regions,
            victimCell = s.victimCell,
            victimPerson = s.victimPerson,
            givens = s.givens,
            clues = s.clues,
            objects = s.objects,
            ground = s.ground,
            walkable = s.walkable,
            solution = s.solution,
            values = s.values,
            marks = s.marks,
            notes = s.notes,
            names = s.names,
            regionNames = s.regionNames,
            selectedCell = s.selectedCell,
            selectedPerson = s.selectedPerson,
            mistakes = s.mistakes,
            hints = s.hints,
            elapsed = elapsed,
            levelTitle = s.levelTitle,
            levelId = s.levelId,
            customClueTexts = s.customClueTexts,
            solutionHints = s.solutionHints,
            regionFloorTypes = s.regionFloorTypes,
            regionFillColors = s.regionFillColors,
            regionEdgeColors = s.regionEdgeColors,
            regionTextureColors = s.regionTextureColors,
            carpetFrames = s.carpetFrames,
            objectFrames = s.objectFrames,
            objectColors = s.objectColors,
            personNames = s.personNames,
            roomNames = s.roomNames,
            undo = undo
        )
    }
}
