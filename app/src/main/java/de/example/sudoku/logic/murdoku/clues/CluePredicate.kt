package de.example.sudoku.logic.murdoku.clues

import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.MurdokuGeometry
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Prädikat-Architektur (Issue #58): Jeder Clue-Typ ist ein Prädikat
 * ([CluePredicate]) mit genau EINER Implementierung seiner Semantik –
 * `holds` (vollständige Belegung), `violated` (definitive Verletzung bei
 * Teilbelegung), `candidateCells` (Kandidatenzellen des Verdächtigen) und
 * `display` (Anzeigetext). Anzeige ([MurdokuClueText]), Spielprüfung, Deduction,
 * Constraint-Solver und Validierung leiten sich ALLE aus demselben Prädikat ab –
 * Semantik und Anzeige können konzeptionell nicht mehr auseinanderlaufen
 * (die gemeldete Fehlerklasse „angezeigt: Typname, geprüft: konkrete Zelle“ ist
 * konstruktiv ausgeschlossen: ein neuer Clue-Typ ohne display kompiliert nicht,
 * weil [CluePredicates.of] erschöpfend ist).
 *
 * Das Serialisierungsformat ([de.example.sudoku.model.MurdokuClue], Enum-basiert)
 * bleibt unverändert – die Registry ist der Mapper Prädikat ⇄ Datenklasse.
 */

/**
 * Auswertungskontext eines Clues gegen eine (vollständige oder partielle) Belegung.
 * [personCell] beschleunigt die Personensuche (Index Person → Zelle, -1 = unplatziert);
 * ist es null, wird [EvalContext.values] durchsucht.
 */
internal class EvalContext(
    val values: IntArray,
    val size: Int,
    val regions: IntArray,
    /** Breite des Bretts in Spalten (Index = Zeile * width + Spalte); Default quadratisch = [size]. */
    val width: Int = size,
    /** Hoehe des Bretts in Zeilen; Default quadratisch = [size]. */
    val height: Int = size,
    /** Fixe Opferzelle des Levels (Fix-Modell, victimPerson = 0). */
    val victimCell: Int,
    val objects: IntArray,
    /** Merkmale pro Person (Index = Person, gepackt via MurdokuTraits); leer = keine Merkmals-Daten. */
    val attributes: IntArray = IntArray(0),
    val personCell: IntArray?,
    /** Bewegliches Opfer (Issue #57): > 0 wertet opfer-relative Clues gegen die aktuelle Opferzelle aus. */
    val victimPerson: Int,
    /** Brett-Features (Fenster/Türen/Außen-Gebiete, Referenz: Board windows/doors + Room.outside). */
    val features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
    /**
     * Boden-Ebene pro Zelle (Referenz Tile.ground, E3): praktisch nur CARPET –
     * ein Objekt ÜBER einem Teppich verwirft den Teppich nicht. Leer = kein
     * Boden-Objekt (alte Daten); [objects] bleibt die Top-Ebene.
     */
    val ground: IntArray = IntArray(0)
) {
    fun cellOf(person: Int): Int = personCell?.get(person) ?: values.indexOf(person)

    /** Referenz Tile.hasObjectType: der Typ liegt auf der Top- ODER der Ground-Ebene. */
    fun hasObjectType(cell: Int, type: Int): Boolean =
        objects.getOrElse(cell) { 0 } == type || ground.getOrElse(cell) { 0 } == type

    /** Oberstes Objekt der Zelle: Top vor Boden (Referenz Tile.occupiable). */
    fun topOrGroundAt(cell: Int): Int {
        val top = objects.getOrElse(cell) { 0 }
        return if (top != 0) top else ground.getOrElse(cell) { 0 }
    }

    /** Liegt die Zelle in einem Außen-Gebiet (Referenz: Board.isOutside)? */
    fun isOutside(cell: Int): Boolean =
        cell in regions.indices && features.isOutsideRegion(regions[cell])

    /** Effektive Opferzelle: aktuelle Platzierung (bewegliches Opfer) oder fixe Zelle. */
    val vc: Int get() = if (victimPerson in 1..size) cellOf(victimPerson) else victimCell

    /** Opfer bekannt (platziert bzw. im Fix-Modell gültig)? */
    val victimKnown: Boolean get() = vc in regions.indices

    val cellCount: Int get() = values.size

    /** Opfer-Clues sind ohne bekannte Opferzelle weder erfüllt noch verletzt (vgl. [CluePredicate.holds]). */
    val objectsPresent: Boolean get() = objects.size == values.size
    /** Merkmals-Daten vorhanden (für Trait-Clues)? */
    val attributesPresent: Boolean get() = attributes.isNotEmpty()
    /** Merkmals-Int der Person (0 = unbekannt). */
    fun traitsOf(person: Int): Int = attributes.getOrElse(person) { 0 }
}

/** Anzeigekontext: löst Objekt-/Raumnamen auf (UI: Android-Ressourcen, Tests: Klartext). */
internal interface ClueTextContext {
    val size: Int
    /** Breite des Bretts in Spalten (fuer Koordinat-Anzeigen); Default quadratisch = [size]. */
    val width: Int get() = size
    /** Opfer-Person für die Buchstaben-Symbole (A, B, C …, V), -1 = unbekannt. */
    val victimPerson: Int
    /** Objekte des Levels (Index = Zelle, 0 = keins, sonst ordinal+1). */
    val objects: List<Int>
    /** Anzeigename eines Objekttyps ([MurdokuClue.other]/[MurdokuClue.value] = ordinal+1). */
    fun objectNameOf(type: Int): String
    /** Anzeigename eines Gebiets (Region-ID). */
    fun areaNameOf(region: Int): String
}

/** String-Ressource als Anzeige-Argument (Richtung, Raum-Qualifier, Merkmale) –
 * von der UI per stringResource aufgeloest, in Tests als Platzhalter. */
internal class ClueResArg(val res: Int, val args: List<Any> = emptyList()) {
    /** Alle Argumente dieser Ressource inkl. der verschachtelten (fuer Tests). */
    val flatArgs: List<Any> get() = args.flatMap { if (it is ClueResArg) it.flatArgs else listOf(it) }
}

/**
 * Anzeige eines Clues: Vorlage aus den String-Ressourcen + aufgelöste Argumente,
 * ein fertiger Text ([raw]) oder eine Disjunktion ([alternatives], mit „ oder “
 * verbunden). Namen (Personen/Objekte/Räume) werden über [ClueTextContext]
 * synchron aufgelöst; die Vorlage selbst rendert die UI (stringResource).
 */
internal class ClueDisplay(
    val templateRes: Int = 0,
    val args: List<Any> = emptyList(),
    val raw: String? = null,
    val alternatives: List<ClueDisplay> = emptyList(),
    /** Verbinder der Alternativen (0 = Standard fuer ANY_OF). */
    val alternativesJoinerRes: Int = 0,
    /** Praefix-Template ueber dem Alternativen-Text (0 = keins; Referenz: clue.not). */
    val alternativesPrefixRes: Int = 0
)

/**
 * EINE Semantik-Stelle pro Clue-Typ. [holds] prüft eine vollständige Belegung,
 * [violated] nur die definitive Verletzung bei Teilbelegung (Solver-Pruning und
 * Prüfungen), [candidateCells] liefert die Zellen, auf denen der Verdächtige
 * stehen kann, ohne den Clue definitiv zu verletzen (Kandidatenmengen-Arithmetik
 * für Constraint-Solver und Deduction Engine).
 */
internal interface CluePredicate {

    fun holds(clue: MurdokuClue, ctx: EvalContext): Boolean

    fun violated(clue: MurdokuClue, ctx: EvalContext): Boolean

    /**
     * Kandidatenzellen des Verdächtigen unter der aktuellen (Teil-)Belegung:
     * alle Zellen, auf denen eine Trial-Belegung den Clue nicht definitiv
     * verletzt. Standard-Implementierung über [violated] – absolute Clues
     * filtern damit statisch, relationale bleiben so lange offen, bis die
     * Bezugsperson steht. Kann pro Typeffizient überschrieben werden.
     */
    /**
     * Referenz: Clue.candidateCells - strukturell berechenbare Kandidatenmenge,
     * unabhaengig von der Belegung, oder null, wenn der Clue kein solches Pruning
     * erlaubt (Referenz-Default bei relationalen/sozialen/Uniqueness-Clues).
     * Absolute Clues (Referenz: UnaryClue) liefern immer eine Menge;
     * Composite-Clues (not/and/or) rechnen rekursiv ueber ihre Kinder.
     */
    fun fixedCandidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int>? = null

    /**
     * Referenz: Clue.forbiddenForOthers – Zellen, die das Subjekt exklusiv
     * monopolisiert („einzige Person“-Clues); null, wenn der Clue das nicht
     * leistet. UniqueConstraintTechnique hält damit alle anderen heraus.
     */
    fun forbiddenForOthers(clue: MurdokuClue, ctx: EvalContext): Set<Int>? = null

    fun candidateCells(clue: MurdokuClue, ctx: EvalContext): Set<Int> {
        val out = HashSet<Int>()
        val trial = ctx.values.copyOf()
        val personCell = ctx.personCell ?: IntArray(ctx.size + 1) { -1 }
        for (i in trial.indices) if (trial[i] != 0) personCell[trial[i]] = i
        val suspect = clue.suspect
        for (cell in trial.indices) {
            val previous = trial[cell]
            if (previous != 0 && previous != suspect) continue
            val oldCell = personCell[suspect]
            trial[cell] = suspect
            personCell[suspect] = cell
            if (!violated(clue, EvalContext(trial, ctx.size, ctx.regions, ctx.width, ctx.height, ctx.victimCell, ctx.objects, ctx.attributes, personCell, ctx.victimPerson, ctx.features, ctx.ground))) {
                out.add(cell)
            }
            trial[cell] = previous
            personCell[suspect] = oldCell
        }
        return out
    }

    /** Anzeige des Clues – aus derselben Stelle wie die Semantik (Issue #58). */
    fun display(clue: MurdokuClue, ctx: ClueTextContext): ClueDisplay
}

/**
 * Registry (Mapper Clue-Typ ⇄ Prädikat) – erschöpfend ohne `else`: Ein neuer
 * [MurdokuClueType] ohne Prädikat (und damit ohne [CluePredicate.display])
 * kompiliert nicht.
 */
internal object CluePredicates {

    fun of(type: MurdokuClueType): CluePredicate = when (type) {
        MurdokuClueType.IN_ROW -> AbsoluteCluePredicates.InRow
        MurdokuClueType.IN_COL -> AbsoluteCluePredicates.InCol
        MurdokuClueType.TOP_ROW -> AbsoluteCluePredicates.TopRow
        MurdokuClueType.BOTTOM_ROW -> AbsoluteCluePredicates.BottomRow
        MurdokuClueType.FIRST_COL -> AbsoluteCluePredicates.FirstCol
        MurdokuClueType.LAST_COL -> AbsoluteCluePredicates.LastCol
        MurdokuClueType.IN_AREA -> AbsoluteCluePredicates.InArea
        MurdokuClueType.NOT_IN_AREA -> AbsoluteCluePredicates.NotInArea
        MurdokuClueType.SAME_AREA_AS -> RelationalCluePredicates.SameAreaAs
        MurdokuClueType.DIFF_AREA_FROM -> RelationalCluePredicates.DiffAreaFrom
        MurdokuClueType.NOT_AREA_OF_VICTIM -> AbsoluteCluePredicates.NotAreaOfVictim
        MurdokuClueType.NOT_IN_ROW_OF_VICTIM -> AbsoluteCluePredicates.NotInRowOfVictim
        MurdokuClueType.NOT_IN_COL_OF_VICTIM -> AbsoluteCluePredicates.NotInColOfVictim
        MurdokuClueType.ALONE_IN_AREA -> SetCluePredicates.AloneInArea
        MurdokuClueType.ALONE_IN_AREA_WITH -> RelationalCluePredicates.AloneInAreaWith
        MurdokuClueType.NEXT_TO -> RelationalCluePredicates.NextTo
        MurdokuClueType.NEXT_TO_VICTIM -> RelationalCluePredicates.NextToVictim
        MurdokuClueType.NOT_NEXT_TO_VICTIM -> RelationalCluePredicates.NotNextToVictim
        MurdokuClueType.NEXT_TO_OBJECT -> ObjectCluePredicates.NextToObject
        MurdokuClueType.NEXT_TO_OBJECT_TYPE -> ObjectCluePredicates.NextToObjectType
        MurdokuClueType.ON_OBJECT -> ObjectCluePredicates.OnObject
        MurdokuClueType.NOT_ON_OBJECT -> ObjectCluePredicates.NotOnObject
        MurdokuClueType.ALONE_ON_OBJECT -> ObjectCluePredicates.AloneOnObject
        MurdokuClueType.NORTH_OF -> RelationalCluePredicates.NorthOf
        MurdokuClueType.SOUTH_OF -> RelationalCluePredicates.SouthOf
        MurdokuClueType.EAST_OF -> RelationalCluePredicates.EastOf
        MurdokuClueType.WEST_OF -> RelationalCluePredicates.WestOf
        MurdokuClueType.EXACT_ROW_OFFSET -> RelationalCluePredicates.ExactRowOffset
        MurdokuClueType.EXACT_COL_OFFSET -> RelationalCluePredicates.ExactColOffset
        MurdokuClueType.SAME_DIAGONAL -> RelationalCluePredicates.SameDiagonal
        MurdokuClueType.COUNT_IN_AREA -> SetCluePredicates.CountInArea
        MurdokuClueType.COUNT_OBJECT_IN_AREA -> SetCluePredicates.CountObjectInArea
        MurdokuClueType.CORNER -> AbsoluteCluePredicates.Corner
        MurdokuClueType.EDGE -> AbsoluteCluePredicates.Edge
        MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE -> SetCluePredicates.AloneNextToObjectType
        MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE -> ObjectCluePredicates.NotNextToObjectType
        MurdokuClueType.NOT_CORNER -> AbsoluteCluePredicates.NotCorner
        MurdokuClueType.ANY_OF -> SetCluePredicates.AnyOf
        MurdokuClueType.NEXT_TO_OBJECT_AT -> ObjectCluePredicates.NextToObjectAt
        MurdokuClueType.NEXT_TO_EVERY_OBJECT -> ObjectCluePredicates.NextToEveryObject
        MurdokuClueType.NEXT_TO_SAME_OBJECT_AS -> RelationalCluePredicates.NextToSameObjectAs
        MurdokuClueType.SAME_LINE_AS_OBJECT -> ObjectCluePredicates.SameLineAsObject
        MurdokuClueType.DIRECTION_FROM_OBJECT -> ObjectCluePredicates.DirectionFromObject
        MurdokuClueType.SAME_AREA_AS_OBJECT -> ObjectCluePredicates.SameAreaAsObject
        MurdokuClueType.NOT_SAME_AREA_AS_OBJECT -> ObjectCluePredicates.NotSameAreaAsObject
        MurdokuClueType.NOT_SAME_LINE_AS_OBJECT -> ObjectCluePredicates.NotSameLineAsObject
        MurdokuClueType.NOT_DIRECTION_FROM_OBJECT -> ObjectCluePredicates.NotDirectionFromObject
        MurdokuClueType.NE_OF -> RelationalCluePredicates.NeOf
        MurdokuClueType.SE_OF -> RelationalCluePredicates.SeOf
        MurdokuClueType.SW_OF -> RelationalCluePredicates.SwOf
        MurdokuClueType.NW_OF -> RelationalCluePredicates.NwOf
        MurdokuClueType.DIRECTION_FROM_ATTR -> TraitCluePredicates.DirectionFromAttr
        MurdokuClueType.ROOM_ATTRIBUTE -> TraitCluePredicates.RoomAttribute
        MurdokuClueType.ROOM_COMPANION -> TraitCluePredicates.RoomCompanion
        MurdokuClueType.ALONE_WITH -> TraitCluePredicates.AloneWith
        MurdokuClueType.ROOM_EXISTS -> TraitCluePredicates.RoomExists
        MurdokuClueType.PERSONS_ON_OBJECT -> BoardCluePredicates.PersonsOnObject
        MurdokuClueType.EMPTY_AREAS -> BoardCluePredicates.EmptyAreas
        MurdokuClueType.INSIDE -> BoardFeatureCluePredicates.Inside
        MurdokuClueType.OUTSIDE -> BoardFeatureCluePredicates.Outside
        MurdokuClueType.UNIQUE_INSIDE -> BoardFeatureCluePredicates.UniqueInside
        MurdokuClueType.UNIQUE_OUTSIDE -> BoardFeatureCluePredicates.UniqueOutside
        MurdokuClueType.INSIDE_XOR -> BoardFeatureCluePredicates.InsideXor
        MurdokuClueType.NEAR_WINDOW -> BoardFeatureCluePredicates.NearWindow
        MurdokuClueType.NEAR_DOOR -> BoardFeatureCluePredicates.NearDoor
        MurdokuClueType.UNIQUE_NEAR_WINDOW -> BoardFeatureCluePredicates.UniqueNearWindow
        MurdokuClueType.UNIQUE_NEAR_DOOR -> BoardFeatureCluePredicates.UniqueNearDoor
        MurdokuClueType.NOT_ALONE -> SetCluePredicates.NotAlone
        MurdokuClueType.EVERY_AREA_COUNT -> BoardCluePredicates.EveryAreaCount
        MurdokuClueType.NOT_OF -> SetCluePredicates.NotOf
        MurdokuClueType.AND_OF -> SetCluePredicates.AndOf
    }
}
