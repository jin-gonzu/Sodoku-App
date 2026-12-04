package de.example.sudoku.model

import androidx.annotation.StringRes
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuHint
import de.example.sudoku.logic.murdoku.MurdokuRules
import kotlinx.serialization.Serializable

/**
 * Murdoku: Personen-IDs laufen von 1 bis size. Eine davon ist das Opfer
 * ([MurdokuState.victimPerson]), die übrigen sind Verdächtige.
 * Anzeige als Buchstabe: Das Opfer ist immer "O", die Verdächtigen bekommen
 * fortlaufend A, B, C, ... (das "O" wird ausgelassen).
 */
fun personLabel(person: Int, victimPerson: Int): String {
    if (person == victimPerson) return "O"
    var idx = person - 1
    // victimPerson < 1 = Opfer noch nicht gesetzt: niemand wird übersprungen, „O“ bleibt reserviert.
    if (victimPerson >= 1 && person > victimPerson) idx--
    var letter = 'A' + idx
    if (letter >= 'O') letter += 1
    return letter.toString()
}

/**
 * Objekte auf dem Tatort. [walkable] = das Feld kann trotzdem von einer Person
 * betreten werden (z. B. Bett, Stuhl) – solche Objekte blockieren nicht.
 *
 * Mehrzellen-Objekte: Ein Objekt kann über mehrere Zellen reichen. In den Daten
 * ([MurdokuState.objects]) belegt es dafür einfach alle überdeckten Zellen mit
 * seinem Typ (zusammenhängend orthogonal). [minCells]/[maxCells] beschreiben,
 * wie viele Zellen der Typ mindestens/maximal belegt – für die Darstellung und
 * später für den Generator. 1 = nur einzelzellig (Pflanze, Sessel, Strauch ...).
 */
@Serializable
enum class MurdokuObject(
    @StringRes val labelRes: Int,
    val drawableRes: Int,
    val walkable: Boolean,
    val minCells: Int = 1,
    val maxCells: Int = 1
) {
    // flexibel groß (1 oder mehr Zellen)
    TABLE(R.string.murdoku_obj_table, R.drawable.murdoku_obj_table_single, false, 1, 6),
    CHAIR(R.string.murdoku_obj_chair, R.drawable.murdoku_obj_chair, true, 1, 1),
    // immer 2 Zellen, horizontal oder vertikal je nach Platz
    BED(R.string.murdoku_obj_bed, R.drawable.murdoku_obj_bed, true, 2, 2),
    PLANT(R.string.murdoku_obj_plant, R.drawable.murdoku_obj_plant, false, 1, 1),
    LAMPOST(R.string.murdoku_obj_lamppost, R.drawable.murdoku_obj_lamppost, false, 1, 1),
    TV(R.string.murdoku_obj_tv, R.drawable.murdoku_obj_tv, false, 1, 1),
    LOCKER(R.string.murdoku_obj_locker, R.drawable.murdoku_obj_locker, false, 1, 1),
    SHELF(R.string.murdoku_obj_shelf, R.drawable.murdoku_obj_shelf, false, 1, 2),
    PIANO(R.string.murdoku_obj_piano, R.drawable.murdoku_obj_piano, false, 1, 2),
    SAFE(R.string.murdoku_obj_safe, R.drawable.murdoku_obj_safe, false, 1, 1),
    PAINTING(R.string.murdoku_obj_painting, R.drawable.murdoku_obj_painting, false, 1, 1),
    CLOCK(R.string.murdoku_obj_clock, R.drawable.murdoku_obj_grandfatherclock, false, 1, 1),
    FLOWERS(R.string.murdoku_obj_flowers, R.drawable.murdoku_obj_flowers, false, 1, 1),
    SHRUB(R.string.murdoku_obj_shrub, R.drawable.murdoku_obj_shrub, false, 1, 1),
    BARREL(R.string.murdoku_obj_barrel, R.drawable.murdoku_obj_barrel, false, 1, 1),
    CRATE(R.string.murdoku_obj_crate, R.drawable.murdoku_obj_crate, false, 1, 1),
    // hinten angefügt, damit die Ordinal-Werte (ordinal+1) bestehender Spielstände stabil bleiben
    BOX(R.string.murdoku_obj_box, R.drawable.murdoku_obj_crate, false, 1, 1),
    // flexibel groß (1 oder mehr Zellen, z. B. als zusammenhängender Teppich);
    // Sprite immer eine Teppich-Kachel (murdoku_obj_carpet_x), nie ein Fallback
    CARPET(R.string.murdoku_obj_carpet, R.drawable.murdoku_obj_carpet_0, true, 1, 9)
}

/**
 * Clue-Typen. Parameterbelegung:
 * - [MurdokuClue.other] = Bezugsperson (SAME_AREA_AS, DIFF_AREA_FROM, NEXT_TO, ALONE_IN_AREA_WITH,
 *   NORTH_OF..WEST_OF, EXACT_*_OFFSET, SAME_DIAGONAL), Objekt-Zelle (NEXT_TO_OBJECT),
 *   Objekttyp ordinal+1 (ON_OBJECT, COUNT_OBJECT_IN_AREA, NEXT_TO_OBJECT_TYPE),
 *   Region-ID (IN_AREA, NOT_IN_AREA, COUNT_IN_AREA)
 * - [MurdokuClue.value] = 0-basierte Zeile/Spalte (IN_ROW/IN_COL), signierter Offset (EXACT_*_OFFSET),
 *   Mindestanzahl Personen (COUNT_IN_AREA), Objekttyp ordinal+1 (COUNT_OBJECT_IN_AREA),
 *   zweiter Objekttyp ordinal+1 (NEXT_TO_OBJECT_TYPE, 0 = keiner)
 * - [MurdokuClue.value2] = Maximalanzahl Personen (COUNT_IN_AREA, -1 = keine Obergrenze),
 *   Mindestanzahl Objekte (COUNT_OBJECT_IN_AREA)
 *
 * Räumliche Begriffe: „neben“ (NEXT_TO*) = orthogonale Nachbarschaft UND dasselbe Gebiet.
 * NORTH_OF/SOUTH_OF/EAST_OF/WEST_OF = strikt oberhalb/unterhalb/links/rechts (beliebige Gegenachse).
 */
@Serializable
enum class MurdokuClueType {
    IN_ROW, IN_COL,
    TOP_ROW, BOTTOM_ROW, FIRST_COL, LAST_COL,
    IN_AREA, NOT_IN_AREA,
    SAME_AREA_AS, DIFF_AREA_FROM, NOT_AREA_OF_VICTIM,
    NOT_IN_ROW_OF_VICTIM, NOT_IN_COL_OF_VICTIM,
    ALONE_IN_AREA, ALONE_IN_AREA_WITH,
    NEXT_TO,
    NEXT_TO_VICTIM, NOT_NEXT_TO_VICTIM,
    NEXT_TO_OBJECT,
    /** Neben einem Objekt eines von bis zu zwei Typen (other/value = Objekttyp ordinal+1, value 0 = keiner). */
    NEXT_TO_OBJECT_TYPE,
    ON_OBJECT,
    NORTH_OF, SOUTH_OF, EAST_OF, WEST_OF,
    EXACT_ROW_OFFSET, EXACT_COL_OFFSET,
    SAME_DIAGONAL,
    COUNT_IN_AREA, COUNT_OBJECT_IN_AREA,
    CORNER, EDGE
}

@Serializable
data class MurdokuClue(
    val suspect: Int,
    val type: MurdokuClueType,
    val other: Int = 0,
    val value: Int = 0,
    val value2: Int = -1
)

sealed interface MurdokuMessage {

    val isError: Boolean get() = false

    data object Select : MurdokuMessage
    data object Generating : MurdokuMessage
    data class NewGame(val difficulty: Difficulty) : MurdokuMessage
    data class LevelLoaded(val title: String) : MurdokuMessage
    data class VictimSet(val person: Int) : MurdokuMessage
    data object Resumed : MurdokuMessage
    data class Placed(val person: Int) : MurdokuMessage
    data class Moved(val person: Int) : MurdokuMessage
    data object Removed : MurdokuMessage
    data class Marked(val person: Int) : MurdokuMessage
    data class Unmarked(val person: Int) : MurdokuMessage
    /** Notiz: kleiner Buchstabe der Person auf einem Feld (kurzer Tap). */
    data class NoteSet(val person: Int) : MurdokuMessage
    data class NoteRemoved(val person: Int) : MurdokuMessage
    data object CheckOk : MurdokuMessage
    data object ResetDone : MurdokuMessage
    data object UndoDone : MurdokuMessage
    data object NothingToUndo : MurdokuMessage
    data object Solved : MurdokuMessage

    data object Conflict : MurdokuMessage { override val isError: Boolean = true }
    data object WrongPerson : MurdokuMessage { override val isError: Boolean = true }
    data object CheckConflict : MurdokuMessage { override val isError: Boolean = true }
    data class CheckClue(val person: Int) : MurdokuMessage { override val isError: Boolean = true }
}

/**
 * Spielstand eines Murdoku-Rätsels. Das Brett hat [size] x [size] Felder;
 * [values] hält pro Feld eine Person (1..size) oder 0.
 * [marks] hält pro Feld eine Bitmaske (Bit p-1 = Person p ist dort ausgeschlossen, ✕).
 * [notes] hält pro Feld eine Bitmaske (Bit p-1 = Notiz: kleiner Buchstabe der Person p).
 * [names] / [regionNames] sind Indizes in R.array.murdoku_names bzw. R.array.murdoku_area_names.
 * [walkable] enthält die Zellen mit begehbarem Objekt.
 */
data class MurdokuState(
    val difficulty: Difficulty = Difficulty.EASY,
    val size: Int = 0,
    val regions: List<Int> = emptyList(),
    val regionNames: List<Int> = emptyList(),
    /**
     * Opfer-Zelle/-Person. Die Person ist stets bekannt; victimCell = -1 bedeutet
     * „noch nicht positioniert“ (bei Levels mit versteckter Opfer-Karte,
     * [victimHidden]): der User platziert das Opfer im Spiel selbst.
     */
    val victimCell: Int = -1,
    val victimPerson: Int = -1,
    /** true, wenn das Opfer nicht initial positioniert ist, sondern vom User platziert wird. */
    val victimHidden: Boolean = false,
    val givens: List<Int> = emptyList(),
    val clues: List<MurdokuClue> = emptyList(),
    /** Objekt pro Feld (0 = keins, sonst MurdokuObject.ordinal + 1). Nicht-begehbare Objekt-Felder sind blockiert. */
    val objects: List<Int> = emptyList(),
    /** Zellen mit Objekt, die trotzdem betreten werden dürfen. */
    val walkable: List<Int> = emptyList(),
    val carpetFrames: List<Int> = emptyList(),
    val solution: List<Int> = emptyList(),
    val values: List<Int> = emptyList(),
    /** Bitmaske pro Feld: Bit p-1 gesetzt = Person p darf dort nicht stehen (✕-Markierung). */
    val marks: List<Int> = emptyList(),
    /** Bitmaske pro Feld: Bit p-1 gesetzt = Notiz (kleiner Buchstabe) für Person p auf dem Feld. */
    val notes: List<Int> = emptyList(),
    /** Index pro Person (person-1) in R.array.murdoku_names. */
    val names: List<Int> = emptyList(),
    val selectedCell: Int = -1,
    val selectedPerson: Int = 1,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val undoDepth: Int = 0,
    val isLoading: Boolean = true,
    val message: MurdokuMessage = MurdokuMessage.Generating,
    val activeHint: MurdokuHint? = null,
    /** Titel eines festen (mitgelieferten) Levels, leer bei generierten Fällen. */
    val levelTitle: String = "",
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
    /** Objekt-Farben: Objekttyp (ordinal + 1) → (Ebene 0, Ebene 1) als 0xRRGGBB. */
    val objectColors: Map<Int, Pair<Long, Long>> = emptyMap()
) {
    val cellCount: Int get() = size * size

    /** Verdächtige = alle Personen außer dem Opfer (Opfer noch ungesetzt: alle). */
    val suspects: List<Int> get() = (1..size).filter { it != victimPerson }

    /** true, sobald Opfer-Zelle und -Person gesetzt sind. */
    val victimSet: Boolean get() = victimCell >= 0 && victimPerson in 1..size

    val walkableSet: Set<Int> get() = walkable.toSet()

    /** Zellen mit nicht-begehendem Objekt sind blockiert. */
    fun isBlocked(index: Int): Boolean = objectAt(index) != 0 && index !in walkableSet

    /** Zellen mit doppelter Person in einer Zeile oder Spalte. */
    val conflicts: Set<Int> by lazy(LazyThreadSafetyMode.NONE) {
        MurdokuRules.conflicts(values.toIntArray(), size)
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
        MurdokuRules.culprit(values.toIntArray(), size, regions.toIntArray(), victimCell)
    }

    /**
     * Gelöst = alle platziert, keine Konflikte und alle Clues erfüllt (eindeutige Lösung).
     * Bei Levels mit versteckter Opfer-Karte ([victimHidden]) zusätzlich: Opfer gesetzt.
     */
    val finished: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        !isLoading && allPlaced && conflicts.isEmpty() && cluesHold && (!victimHidden || victimSet)
    }

    val cluesHold: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        clues.all { MurdokuClueEval.holds(it, values.toIntArray(), size, regions.toIntArray(), victimCell, objects.toIntArray()) }
    }

    /** Definiert verletzter Clue (für Prüfen und Solver-Pruning). */
    fun firstViolatedClue(): MurdokuClue? =
        clues.firstOrNull { MurdokuClueEval.violated(it, values.toIntArray(), size, regions.toIntArray(), victimCell, objects.toIntArray()) }

    fun objectAt(index: Int): Int = objects.getOrElse(index) { 0 }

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
}
