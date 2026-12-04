package de.example.sudoku.logic.murdoku

/**
 * Ein Murdoku-Level, per JSON-Import geladen (1:1-Schema von murdoku.com, siehe [MurdokuLevelJson]).
 * Enthält nur Layout und Optik – die Spiellogik (Vorgaben, Clues, Lösung, Opfer)
 * wird nicht aus der JSON gelesen, sondern per [MurdokuGenerator] erzeugt.
 * Alle Listen sind zeilen-major (Index = Zeile * size + Spalte), Personen laufen 1..size.
 */
data class BundledMurdokuLevel(
    val title: String,
    val size: Int,
    val regions: List<Int>,
    /** Index pro Region (0..max) in R.array.murdoku_area_names. */
    val regionNames: List<Int>,
    /** Objekt pro Feld (0 = keins, sonst MurdokuObject.ordinal + 1). */
    val objects: List<Int>,
    /** Frame-Variante pro Zelle (carpet_objects_frame), -1 = keine; siehe Mapping im Board. */
    val carpetFrames: List<Int> = emptyList(),
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int>,
    /** Original-Clues als Freitext pro Person (Index person-1), 1:1 von der Quelle übernommen. */
    val clueTexts: List<String>,
    /** Originale Lösungsschritte als Freitext (player hints der Quelle). */
    val solutionHints: List<String> = emptyList(),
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
    /** Objekt-Farben aus der JSON: Objekttyp (ordinal + 1) → (Ebene 0, Ebene 1) als 0xRRGGBB. */
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap()
)
