package de.example.sudoku.logic.murdoku.solver

import de.example.sudoku.logic.murdoku.rules.CandidateSets
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Kandidatenzustand der Deduction Engine (Konzept §3.1).
 *
 * Enthält ausschließlich Informationen, die einem Spieler zur Verfügung stehen:
 * Spielfeldregeln, Gebiete, Objekte, Vorgaben, Clues, bisher platzierte Personen,
 * Markierungen und die bisher abgeleiteten Kandidatenmengen. Die gespeicherte
 * Lösung ist bewusst kein Feld – sie darf nur zur unabhängigen Verifikation
 * verwendet werden (Konzept §3.4).
 */
internal data class DeductionState(
    val size: Int,
    /** Breite des Bretts in Spalten (Default quadratisch = [size]); [size] bleibt Personenzahl. */
    val width: Int = size,
    /** Hoehe des Bretts in Zeilen (Default quadratisch = [size]). */
    val height: Int = size,
    val regions: IntArray,
    val victimCell: Int,
    /** Opfer-Person (0 = unbekannt). Im Generator-Kontext bekannt, bevor das Opfer platziert ist. */
    val victimPerson: Int = 0,
    val givens: IntArray,
    val clues: List<MurdokuClue>,
    val objects: IntArray,
    /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3; leer = keine Boden-Objekte). */
    val ground: IntArray = IntArray(0),
    val walkable: Set<Int>,
    /** Merkmale pro Person (Index = Person, gepackt via MurdokuTraits), leer = keine. */
    val attributes: IntArray = IntArray(0),
    /** Brett-Features (Fenster/Türen/Außen-Gebiete, Referenz: Board/Room.outside). */
    val features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
    /** Platzierte Personen: values[cell] = person (0 = leer). */
    val values: IntArray,
    /** candidates[person] = strukturelle Kandidatenmenge (Index 0..size). */
    val candidates: Array<MutableSet<Int>>,
    /** Spieler-Markierungen (Bitmaske pro Zelle), leer = keine. */
    val marks: List<Int>,
    /** 0 = Täter noch nicht eindeutig, sonst die Täter-Person. */
    val culpritIdentified: Int = 0
) {
    val cellCount: Int get() = width * height

    /** Bereits platzierte Personen. */
    fun isPlaced(person: Int): Boolean = person in 1..size && values.indexOf(person) >= 0

    /** Kandidatenbereich einer Person: strukturell möglich UND clue-feasible. */
    fun effectiveCandidatesOf(person: Int): List<Int> {
        if (isPlaced(person)) return emptyList()
        val blocked = CandidateSets.blockedCells(objects, cellCount, walkable, regions)
        return CandidateSets.effectiveCandidates(
            person, values, size, regions, victimCell, givens, clues, objects, blocked, marks,
            victimPerson = victimPerson,
            attributes = attributes,
            features = features,
            width = width,
            height = height,
            ground = ground
        )
    }

    /** Clue-Indizes der Person. */
    fun clueIndicesOf(person: Int): List<Int> =
        clues.withIndex().filter { it.value.suspect == person }.map { it.index }

    fun copyState(): DeductionState = DeductionState(
        size = size,
        width = width,
        height = height,
        regions = regions,
        victimCell = victimCell,
        victimPerson = victimPerson,
        givens = givens,
        clues = clues,
        objects = objects,
        ground = ground,
        walkable = walkable,
        attributes = attributes.copyOf(),
        features = features,
        values = values.copyOf(),
        candidates = Array(candidates.size) { i -> candidates[i].toMutableSet() },
        marks = marks,
        culpritIdentified = culpritIdentified
    )

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DeductionState) return false
        return size == other.size && width == other.width && height == other.height &&
            victimCell == other.victimCell &&
            victimPerson == other.victimPerson &&
            regions.contentEquals(other.regions) && givens.contentEquals(other.givens) &&
            clues == other.clues && objects.contentEquals(other.objects) &&
            ground.contentEquals(other.ground) &&
            walkable == other.walkable && attributes.contentEquals(other.attributes) &&
            values.contentEquals(other.values) &&
            candidates.contentEquals(other.candidates) && marks == other.marks &&
            culpritIdentified == other.culpritIdentified
    }

    override fun hashCode(): Int {
        // Alle an equals beteiligten Felder (Issue #49): Ein Hash über eine
        // Teilmenge würde ungleiche Zustände systematisch kollidieren lassen.
        var h = size
        h = 31 * h + width
        h = 31 * h + height
        h = 31 * h + victimCell
        h = 31 * h + victimPerson
        h = 31 * h + regions.contentHashCode()
        h = 31 * h + givens.contentHashCode()
        h = 31 * h + clues.hashCode()
        h = 31 * h + objects.contentHashCode()
        h = 31 * h + ground.contentHashCode()
        h = 31 * h + walkable.hashCode()
        h = 31 * h + attributes.contentHashCode()
        h = 31 * h + values.contentHashCode()
        h = 31 * h + candidates.contentHashCode()
        h = 31 * h + marks.hashCode()
        h = 31 * h + culpritIdentified
        return h
    }
}
