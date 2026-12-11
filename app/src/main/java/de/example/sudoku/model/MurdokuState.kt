package de.example.sudoku.model

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuHintAction
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.StagedHint

/**
 * Murdoku: Personen-IDs laufen von 1 bis size. Eine davon ist das Opfer
 * ([MurdokuState.victimPerson]), die übrigen sind Verdächtige.
 * Anzeige als Buchstabe: Das Opfer ist immer "V", die Verdächtigen bekommen
 * fortlaufend A, B, C, ... (das "V" wird ausgelassen).
 */
fun personLabel(person: Int, victimPerson: Int): String {
    if (person == victimPerson) return "V"
    var idx = person - 1
    // victimPerson < 1 = Opfer noch nicht gesetzt: niemand wird übersprungen, „V“ bleibt reserviert.
    if (victimPerson >= 1 && person > victimPerson) idx--
    var letter = 'A' + idx
    // „V“ bleibt fürs Opfer reserviert: Erst ab 22 Verdächtigen (size > 22, App-
    // Maximum ist 16) erreicht die Folge den Buchstaben V – Zukunftssicherung.
    if (letter >= 'V') letter += 1
    return letter.toString()
}

/**
 * Regions-ID einer Void-Zelle (Referenz: VOID_ROOM '.'): Die Zelle gehört zu
 * keinem Raum – sie ist nie betretbar, zählt für keinen Clue als Raum und wird
 * als nackter Brett-Hintergrund gerendert (kein Fill, kein Grid, keine Wand).
 * Echte Räume laufen ab 0 (murdoku.com: Raum-Code 0 ist ein echter Raum).
 */
const val VOID_REGION = -1

/**
 * Spielstand eines Murdoku-Rätsels. Das Brett hat [width] x [height] Felder
 * (rechteckige Layouts, E2; Default quadratisch [size] x [size]);
 * [values] hält pro Feld eine Person (1..size) oder 0. [size] ist die
 * PERSONENZAHL (Opfer + Verdächtige) — bei Asset-Leveln min(width, height).
 * [marks] hält pro Feld eine Bitmaske (Bit p-1 = Person p ist dort ausgeschlossen, ✕).
 * [notes] hält pro Feld eine Bitmaske (Bit p-1 = Notiz: kleiner Buchstabe der Person p).
 * [names] / [regionNames] sind Indizes in R.array.murdoku_names bzw. R.array.murdoku_area_names.
 * [walkable] enthält die Zellen mit begehbarem Objekt.
 */
data class MurdokuState(
    val difficulty: Difficulty = Difficulty.EASY,
    val size: Int = 0,
    /** Breite des Bretts in Spalten (Index = Zeile * width + Spalte); Default quadratisch = [size]. */
    val width: Int = size,
    /** Hoehe des Bretts in Zeilen; Default quadratisch = [size]. */
    val height: Int = size,
    val regions: List<Int> = emptyList(),
    val regionNames: List<Int> = emptyList(),
    /**
     * Opfer-Zelle/-Person. Die Person ist stets bekannt; victimCell = -1 bedeutet
     * „noch nicht positioniert“ – das Opfer wird immer vom User im Spiel platziert.
     */
    val victimCell: Int = -1,
    val victimPerson: Int = -1,
    val givens: List<Int> = emptyList(),
    val clues: List<MurdokuClue> = emptyList(),
    /** Objekt pro Feld (0 = keins, sonst MurdokuObject.ordinal + 1). Nicht-begehbare Objekt-Felder sind blockiert. */
    val objects: List<Int> = emptyList(),
    /** Zellen mit Objekt, die trotzdem betreten werden dürfen. */
    val walkable: List<Int> = emptyList(),
    val carpetFrames: List<Int> = emptyList(),
    /** Frame-Variante pro Objekt-Zelle (room_objects_frame), -1 = keine; wählt die Kachel des Tisches. */
    val objectFrames: List<Int> = emptyList(),
    val solution: List<Int> = emptyList(),
    val values: List<Int> = emptyList(),
    /** Bitmaske pro Feld: Bit p-1 gesetzt = Person p darf dort nicht stehen (✕-Markierung). */
    val marks: List<Int> = emptyList(),
    /** Bitmaske pro Feld: Bit p-1 gesetzt = Notiz (kleiner Buchstabe) für Person p auf dem Feld. */
    val notes: List<Int> = emptyList(),
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int> = emptyList(),
    /** Merkmale pro Person (Index person-1, gepackt via MurdokuTraits), leer = keine. */
    val attributes: List<Int> = emptyList(),
    val selectedCell: Int = -1,
    val selectedPerson: Int = 1,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val undoDepth: Int = 0,
    val isLoading: Boolean = true,
    val message: MurdokuMessage = MurdokuMessage.Generating,
    /**
     * Aktiver Hinweis (Referenz: active HintResult – bleibt mit seinem Highlight
     * stehen, bis er erledigt ist oder sich eine Platzierung ändert).
     */
    val activeHint: MurdokuHintAction? = null,
    /** Gestufter Hinweis (Stufe 1..5, Konzept §8.1), null = keiner aktiv. */
    val stagedHint: StagedHint? = null,
    /** Titel eines festen (mitgelieferten) Levels, leer bei generierten Fällen. */
    val levelTitle: String = "",
    /**
     * Stabile Level-ID für den pro-Level-Spielstand (Referenz storage.ts: pro Level-ID
     * persistiert). „bundled:<title>“ bzw. „gen:<seed>:<size>“.
     */
    val levelId: String = "",
    /** Original-Clues als Freitext pro Person (Index person-1), z. B. 1:1 von murdoku.com übernommen. */
    val customClueTexts: List<String> = emptyList(),
    /** Originale Lösungsschritte als Freitext (z. B. player hints von murdoku.com). */
    val solutionHints: List<String> = emptyList(),
    /* --- Visuelle Angaben (optional, aus JSON-Level-Import) --- */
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
    /** Objekt-Farben: Objekttyp (ordinal + 1) → (Ebene 0, Ebene 1) als 0xRRGGBB. */
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap(),
    /* --- Brett-Features (Referenz: Fenster/Türen-Kanten, Room.outside) --- */
    /** Pro Zelle: Person auf dieser Zelle steht neben einem Fenster. Leer = keine Fenster. */
    val windows: List<Boolean> = emptyList(),
    /** Pro Zelle: Person auf dieser Zelle steht neben einer Tür (zweiseitig). Leer = keine Türen. */
    val doors: List<Boolean> = emptyList(),
    /** Pro Gebiet: Außenbereich (Referenz Room.outside). Leer = alle Gebiete innen. */
    val outsideRegions: List<Boolean> = emptyList()
) {

    /** Brett-Features für die Clue-Auswertung (Referenz: Board windows/doors, Room.outside). */
    val boardFeatures: MurdokuBoardFeatures
        get() = MurdokuBoardFeatures(
            windows = windows.toBooleanArray(),
            doors = doors.toBooleanArray(),
            outsideRegions = outsideRegions.toBooleanArray()
        )

    val cellCount: Int get() = width * height

    /** Void-Zelle (kein Raum, Referenz VOID_ROOM): nie betretbar, kein Raum für Clues. */
    fun isVoid(index: Int): Boolean = regions.getOrElse(index) { VOID_REGION } == VOID_REGION

    /** Verdächtige = alle Personen außer dem Opfer (Opfer noch ungesetzt: alle). */
    val suspects: List<Int> get() = (1..size).filter { it != victimPerson }

    /** true, sobald Opfer-Zelle und -Person gesetzt sind. */
    val victimSet: Boolean get() = victimCell >= 0 && victimPerson in 1..size

    val walkableSet: Set<Int> get() = walkable.toSet()

    /** Zellen mit nicht-begehendem Objekt sind blockiert; Void-Zellen immer. */
    fun isBlocked(index: Int): Boolean = isVoid(index) || (objectAt(index) != 0 && index !in walkableSet)

    /** Zellen mit doppelter Person in einer Zeile oder Spalte. */
    val conflicts: Set<Int> by lazy(LazyThreadSafetyMode.NONE) {
        MurdokuRules.conflicts(values.toIntArray(), width, height)
    }

    /** Alle size Personen sind genau einmal platziert. */
    val allPlaced: Boolean get() {
        if (size <= 0) return false
        val placed = values.filter { it != 0 }
        return placed.size == size && placed.distinct().size == size
    }

    /** Gebiet des Opfers. */
    val victimRegion: Int get() = if (victimCell in regions.indices) regions[victimCell] else -1

    /**
     * Täter: die einzige Person außer dem Opfer, die im Gebiet des Opfers steht.
     * -1, solange das nicht eindeutig feststeht. Wird erst bei vollständiger
     * Belegung angezeigt, damit die Lösung nicht vorzeitig verraten wird.
     */
    val culprit: Int by lazy(LazyThreadSafetyMode.NONE) {
        MurdokuRules.culprit(values.toIntArray(), size, regions.toIntArray(), victimCell, victimPerson)
    }

    /**
     * Gelöst = alle platziert, keine Konflikte, alle Clues erfüllt UND eindeutiger
     * Täter: „Das Opfer war alleine mit dem Mörder“ – genau ein Verdächtiger im
     * Raum des (vom Spieler platzierten) Opfers – ist eine harte Regel (Issue #57).
     */
    val finished: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        !isLoading && allPlaced && conflicts.isEmpty() && cluesHold &&
            (victimPerson !in 1..size || (victimSet && culprit >= 0))
    }

    val cluesHold: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        clues.all {
            MurdokuClueEval.holds(
                it, values.toIntArray(), size, regions.toIntArray(), victimCell,
                objects.toIntArray(), victimPerson = victimPerson, attributes = traitsArray,
                features = boardFeatures, width = width, height = height
            )
        }
    }

    /** Merkmals-Array für die Auswertung (Index = Person, [0] unbenutzt). */
    val traitsArray: IntArray
        get() = IntArray(attributes.size + 1).also { arr -> for (i in attributes.indices) arr[i + 1] = attributes[i] }

    /** Definiert verletzter Clue (für Prüfen und Solver-Pruning). */
    fun firstViolatedClue(): MurdokuClue? =
        clues.firstOrNull {
            MurdokuClueEval.violated(
                it, values.toIntArray(), size, regions.toIntArray(), victimCell,
                objects.toIntArray(), victimPerson = victimPerson, attributes = traitsArray,
                features = boardFeatures, width = width, height = height
            )
        }

    /** Alle verletzten Clues samt meldender Person (immer der Verdächtige des Clues) für den Prüf-Dialog. */
    fun violations(): List<Pair<MurdokuClue, Int>> =
        clues.mapNotNull { clue ->
            val v = values.toIntArray()
            val r = regions.toIntArray()
            val o = objects.toIntArray()
            if (MurdokuClueEval.violated(clue, v, size, r, victimCell, o, victimPerson = victimPerson, features = boardFeatures, width = width, height = height)) {
                clue to MurdokuClueEval.offender(clue, v, size, r, o)
            } else null
        }

    /** Erster verletzter Clue samt meldender Person (immer der Verdächtige des Clues). */
    fun firstViolation(): Pair<MurdokuClue, Int>? = violations().firstOrNull()

    fun objectAt(index: Int): Int = objects.getOrElse(index) { 0 }

    /**
     * Nur generierte Level tragen eine vollständige Lösung. Asset-Level (murdoku.com-
     * Import) haben eine Null-Lösung – dort darf die Fehleranzeige nie gegen die
     * „Lösung“ prüfen (jede Platzierung wäre sonst „falsch“, Referenz prüft nie
     * gegen eine gespeicherte Lösung).
     */
    val hasSolution: Boolean
        get() = solution.size == cellCount && solution.any { it != 0 }

    /** true, wenn [person] auf [cell] laut Lösung falsch wäre (nur mit [hasSolution] prüfbar). */
    fun isSolutionMismatch(cell: Int, person: Int): Boolean =
        solution.getOrElse(cell) { 0 } != person

    fun isMarked(index: Int, person: Int): Boolean =
        (marks.getOrElse(index) { 0 } shr (person - 1)) and 1 == 1

    fun isNoted(index: Int, person: Int): Boolean =
        (notes.getOrElse(index) { 0 } shr (person - 1)) and 1 == 1

    fun canEdit(index: Int): Boolean =
        !isLoading && !finished && index in 0 until cellCount &&
            givens.getOrElse(index) { 0 } == 0 && !isBlocked(index)

    /** ✕-Markierungen sind auf allen nicht blockierten, nicht vorgegebenen, freien Feldern erlaubt. */
    fun canMark(index: Int): Boolean =
        !isLoading && !finished && index in 0 until cellCount &&
            givens.getOrElse(index) { 0 } == 0 && !isBlocked(index) &&
            values.getOrElse(index) { 0 } == 0

    /**
     * Automatisch gekreuzt (Referenz auto-cross): die Zelle teilt Zeile oder
     * Spalte mit einer platzierten Person – beim Entfernen der Figur verschwindet
     * das Kreuz wieder (nur die ANZEIGE folgt der Belegung, nichts gespeichert).
     */
    fun isAutoCrossed(index: Int): Boolean {
        if (width <= 0 || index !in 0 until cellCount) return false
        val r = index / width
        val c = index % width
        for (i in values.indices) {
            if (values[i] != 0 && (i / width == r || i % width == c)) return true
        }
        return false
    }

    /** Zellbasiertes ✕ (Referenz crosses): manuell gesetzt oder automatisch. */
    fun isCrossed(index: Int): Boolean =
        MurdokuRules.isCrossedCell(marks, index, size) || isAutoCrossed(index)

    /** Notizen sind auf gekreuzten Zellen verboten (Referenz: gekreuzte ausgeschlossen). */
    fun canNote(index: Int): Boolean = canMark(index) && !isCrossed(index)
}

/**
 * Zellen mit begehbarem Objekt (Bett, Stuhl, Teppich, Auto, Ölspur) – dort darf
 * eine Person stehen. Void-Zellen sind nie begehbar (Referenz Board: „occupiable
 * && roomId !== VOID_ROOM“), egal was auf ihnen steht.
 */
fun walkableCellsOf(objects: List<Int>, regions: List<Int> = emptyList()): List<Int> =
    objects.withIndex()
        .filter { (i, o) ->
            o != 0 &&
                (regions.isEmpty() || regions.getOrElse(i) { -2 } != VOID_REGION) &&
                MurdokuObject.entries[o - 1].walkable
        }
        .map { it.index }
