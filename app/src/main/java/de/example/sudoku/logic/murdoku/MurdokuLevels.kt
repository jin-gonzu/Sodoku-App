package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.VOID_REGION
import de.example.sudoku.model.walkableCellsOf

/**
 * Ein Murdoku-Level, per JSON-Import geladen (1:1-Schema von murdoku.com, siehe [MurdokuLevelJson]).
 * Rechteckige Bretter: [width] x [height] Zellen (E2, Referenz Board.ts);
 * [size] bleibt die Personenzahl (bei Asset-Leveln min(width, height)),
 * quadratische Level haben width = height = size.
 * Enthält nur Layout und Optik – die Spiellogik (Vorgaben, Clues, Lösung, Opfer)
 * wird nicht aus der JSON gelesen, sondern per Murdoku-Generator erzeugt.
 * Alle Listen sind zeilen-major (Index = Zeile * size + Spalte), Personen laufen 1..size.
 */
/** Stabile Level-ID für pro-Level-Persistenz und Gelöst-Stempel (WP33/34). */
fun BundledMurdokuLevel.levelId(): String =
    customLevelId.ifEmpty { if (generatedSeed >= 0) "gen:$generatedSeed:$size" else "bundled:$title" }

data class BundledMurdokuLevel(
    val title: String,
    val size: Int,
    /** Breite des Bretts in Spalten (Default quadratisch = [size]). */
    val width: Int = size,
    /** Hoehe des Bretts in Zeilen (Default quadratisch = [size]). */
    val height: Int = size,
    val regions: List<Int>,
    /** Index pro Region (0..max) in R.array.murdoku_area_names. */
    val regionNames: List<Int>,
    /** Top-Objekt pro Feld (0 = keins, sonst MurdokuObject.ordinal + 1; Referenz Tile.top). */
    val objects: List<Int>,
    /** Boden-Objekt pro Feld (0 = keins; Referenz Tile.ground, praktisch nur CARPET). */
    val ground: List<Int> = emptyList(),
    /** Frame-Variante pro Zelle (carpet_objects_frame), -1 = keine; siehe Mapping im Board. */
    val carpetFrames: List<Int> = emptyList(),
    /** Frame-Variante pro Objekt-Zelle (room_objects_frame), -1 = keine; wählt die Kachel des Tisches. */
    val objectFrames: List<Int> = emptyList(),
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int>,
    /** Merkmale pro Person (Index person-1, gepackt via MurdokuTraits), leer = keine. */
    val attributes: List<Int> = emptyList(),
    /** Original-Clues als Freitext pro Person (Index person-1), 1:1 von der Quelle übernommen. */
    val clueTexts: List<String>,
    /** Originale Lösungsschritte als Freitext (player hints der Quelle). */
    val solutionHints: List<String> = emptyList(),
    /* --- Spiellogik für generierte Level (leer bei JSON-Import aus Assets) --- */
    /** Strukturierte Clues (generierte Level); nicht leer ⇒ Vorrang vor [clueTexts]. */
    val structuredClues: List<MurdokuClue> = emptyList(),
    /** Vorgaben pro Feld (generierte Level), leer = keine. */
    val bundledGivens: List<Int> = emptyList(),
    /** Lösung pro Feld (generierte Level), leer = unbekannt. */
    val bundledSolution: List<Int> = emptyList(),
    /** Opfer-Person (generierte Level), -1 = keine. */
    val bundledVictimPerson: Int = -1,
    /**
     * Opfer-Zelle (generierte Level), -1 = unbekannt. Bekannt ⇒ das Opfer liegt ab
     * Spielstart fest am Tatort (Vorgabe, wie im Original) und wird nicht vom Spieler
     * platziert. Nur mit dieser Festlegung prüft die Validierung (Issue #28, Opfer per
     * Vorgabe fixiert) dasselbe Modell, das der Spieler sieht – Mehrdeutigkeiten durch
     * ein woanders platziertes Opfer kann es dann nicht geben.
     */
    val bundledVictimCell: Int = -1,
    /** true = selbst generiertes Level (JSON im App-Speicher), false = mitgeliefertes Asset-Level. */
    val generated: Boolean = false,
    /* --- Brett-Features (Referenz: Fenster/Türen-Kanten, Room.outside) --- */
    /** Pro Zelle: Person auf dieser Zelle steht neben einem Fenster. Leer = keine Fenster. */
    val windows: List<Boolean> = emptyList(),
    /** Pro Zelle: Person auf dieser Zelle steht neben einer Tür (zweiseitig). Leer = keine Türen. */
    val doors: List<Boolean> = emptyList(),
    /** Pro Gebiet: Außenbereich (Referenz Room.outside). Leer = alle Gebiete innen. */
    val outsideRegions: List<Boolean> = emptyList(),
    /** Seed des generierten Levels (nur wenn [generated]), sonst -1 – Dateischlüssel fürs Löschen. */
    val generatedSeed: Long = -1,
    /* --- Visuelle Angaben (optional, z. B. aus JSON-Level-Import) --- */
    /** Boden-Textur pro Region (Index in die Textur-Liste des Boards), leer = Standard-Mapping. */
    val regionFloorTypes: List<Int> = emptyList(),
    /** Eigene Personen-Namen (Index person-1), z. B. aus JSON-Leveln; leer = Ressourcen-Namen. */
    val personNames: List<String> = emptyList(),
    /** Eigene Raum-Namen (Index = Raum-ID), z. B. aus JSON-Leveln; leer = Ressourcen-Namen. */
    val roomNames: List<String> = emptyList(),
    /** Label-Position pro Raum (Index = Raum-ID) als Anteil des Boards (0..1), aus JSON-xpos/ypos normiert. */
    val roomLabelPositions: Map<Int, Pair<Float, Float>> = emptyMap(),
    /** Flächenfarbe pro Raum als 0xRRGGBB, leer = Standard-Tönung. */
    val regionFillColors: List<Long> = emptyList(),
    /** Rand-/Linienfarbe pro Raum als 0xRRGGBB, leer = Standard. */
    val regionEdgeColors: List<Long> = emptyList(),
    /** Textur-Musterfarbe pro Raum (room_texture_color, 0xRRGGBB), -1 = keine; leer = Standard. */
    val regionTextureColors: List<Long> = emptyList(),
    /** Objekt-Farben aus der JSON: Objekttyp (ordinal + 1) → (Ebene 0, Ebene 1) als 0xRRGGBB. */
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap(),
    /** Schwierigkeit aus dem Asset-Unterordner (very-easy/easy/medium/hard/expert/uncategorized). */
    val difficulty: String = UNCATEGORIZED,
    /**
     * Optionaler Autor des Levels (Referenz LevelJson.author, „Ein Fall von …“).
     * Der Geheim-Autor ([MurdokuLevelCatalog.HIDDEN_AUTHOR]) ist in der Level-Liste
     * versteckt, bis der Spieler ihn mit dem Geheim-Toggle freischaltet.
     */
    val author: String = "",
    /**
     * Eigene Level-ID (leer = Default über Titel/Seed). Tutorial-Level nutzen sie für
     * ihren eigenen Save-Slot („tutorial:…“), ohne die normalen Level-Slots zu berühren.
     */
    val customLevelId: String = ""
) {
    companion object {
        const val UNCATEGORIZED = "uncategorized"
        /** Reihenfolge der Schwierigkeitsstufen für Sortierung und Auswahl. */
        val DIFFICULTY_ORDER = listOf("very-easy", "easy", "medium", "hard", "expert", UNCATEGORIZED)
    }
}

/**
 * Validiert das Level gegen dasselbe Regel-Set wie SavedMurdokuGame.toState() (Issue #38):
 * Ein fehlerhaftes Asset-/Store-JSON muss hier mit einer klaren Exception scheitern,
 * statt einen MurdokuState mit inkonsistenten Listen zu erzeugen, der erst mitten
 * im Spiel oder Rendering als IndexOutOfBounds auffällt.
 *
 * JSON-Import-Level dürfen mehr Charaktere als die Grid-Größe führen
 * (personNames/clueTexts >= size, vgl. #50); names ist bei ihnen leer.
 */
fun BundledMurdokuLevel.requireValid() {
    require(size in 4..16) { "size muss in 4..16 liegen, war $size" }
    require(width in 4..16) { "width muss in 4..16 liegen, war $width" }
    require(height in 4..16) { "height muss in 4..16 liegen, war $height" }
    require(size <= minOf(width, height)) { "size (Personen) muss <= min(width, height) sein" }
    val cells = width * height
    require(regions.size == cells) { "regions braucht $cells Einträge, hat ${regions.size}" }
    require(objects.size == cells) { "objects braucht $cells Einträge, hat ${objects.size}" }
    require(ground.isEmpty() || ground.size == cells) { "ground braucht $cells Einträge, hat ${ground.size}" }
    // VOID_REGION (-1) ist erlaubt (Zelle ohne Raum); echte Räume laufen ab 0.
    require(regions.all { it >= VOID_REGION })
    require(objects.all { it in 0..MurdokuObject.entries.size })
    require(ground.all { it in 0..MurdokuObject.entries.size })
    require(names.isEmpty() || names.size == size)
    require(regionNames.all { it >= 0 })
    require(carpetFrames.isEmpty() || carpetFrames.size == cells)
    require(objectFrames.isEmpty() || objectFrames.size == cells)
    require(carpetFrames.all { it >= -1 } && objectFrames.all { it >= -1 })
    // Spiellogik (generierte Level): leer oder passend; falsche Längen wurden
    // vorher still durch Null-Listen ersetzt
    require(bundledGivens.isEmpty() || bundledGivens.size == cells)
    require(bundledSolution.isEmpty() || bundledSolution.size == cells)
    require((bundledGivens + bundledSolution).all { it in 0..size })
    require(bundledVictimPerson in -1..size)
    require(bundledVictimCell in -1 until cells)
    // Auf Void-Zellen steht niemand (weder Vorgabe noch Lösung).
    require(bundledGivens.indices.none { regions[it] == VOID_REGION && bundledGivens[it] != 0 })
    require(bundledSolution.indices.none { regions[it] == VOID_REGION && bundledSolution[it] != 0 })
    // Brett-Clues (suspect = 0, Referenz: boardClues) sind erlaubt – sie gelten brettweit.
    require(structuredClues.all { it.isBoardClue || (it.suspect in 1..size && it.suspect != bundledVictimPerson) })
    require(personNames.isEmpty() || personNames.size >= size)
    require(clueTexts.isEmpty() || clueTexts.size >= size)
}

/**
 * Baut den Spielzustand aus einem gebündelten Level: Layout und Optik 1:1 übernommen,
 * Brett leer (die JSON enthält keine Vorgaben/Lösung – die Spiellogik wird separat erzeugt).
 * Wirft bei inkonsistenten Daten (siehe [requireValid]).
 */
fun BundledMurdokuLevel.toState(): MurdokuState {
    requireValid()
    val cells = width * height
    // Bewegliches Opfer (Issue #57): Das Opfer wird wie jede normale Person vom
    // Spieler platziert (Opfer-Karte auswählbar) – keine Vorgabe am Tatort mehr.
    // Die bekannte Position aus den Leveldaten bleibt Metadaten ([BundledMurdokuLevel.bundledVictimCell]).
    val startGivens = if (bundledGivens.size == cells) bundledGivens.toMutableList() else MutableList(cells) { 0 }
    val startValues = MutableList(cells) { 0 }
    return MurdokuState(
    size = size,
    width = width,
    height = height,
    regions = regions,
    regionNames = regionNames,
    objects = objects,
    ground = ground,
    walkable = walkableCellsOf(objects = objects, ground = ground, regions = regions),
    carpetFrames = carpetFrames,
    objectFrames = objectFrames,
    givens = startGivens,
    solution = if (bundledSolution.size == cells) bundledSolution else List(cells) { 0 },
    values = startValues,
    victimCell = -1,
    victimPerson = bundledVictimPerson,
    attributes = attributes,
    clues = if (structuredClues.isNotEmpty()) {
        structuredClues
    } else {
        // Issue #50: Clues für Verdächtige außerhalb 1..size verwerfen – sie sind
        // nie erfüllbar (holds() liefert false) und machen das Level still
        // unabschließbar.
        MurdokuClueParser.parseAll(clueTexts, roomNames = roomNames, personNames = personNames)
            .filter { it.suspect in 1..size }
    },
    marks = List(cells) { 0 },
    notes = List(cells) { 0 },
    names = names,
    isLoading = false,
    message = MurdokuMessage.LevelLoaded(title),
    levelTitle = title,
    levelId = levelId(),
    customClueTexts = clueTexts,
    solutionHints = solutionHints,
    regionFloorTypes = regionFloorTypes,
    regionFillColors = regionFillColors,
    regionEdgeColors = regionEdgeColors,
    regionTextureColors = regionTextureColors,
    objectColors = objectColors,
    personNames = personNames,
    roomNames = roomNames,
    roomLabelPositions = roomLabelPositions,
    windows = windows,
    doors = doors,
    outsideRegions = outsideRegions
)
}
