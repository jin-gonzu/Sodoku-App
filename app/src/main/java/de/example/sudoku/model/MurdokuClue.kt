package de.example.sudoku.model

import kotlinx.serialization.Serializable

/**
 * Clue-Typen. Parameterbelegung:
 * - [MurdokuClue.other] = Bezugsperson (SAME_AREA_AS, DIFF_AREA_FROM, NEXT_TO, ALONE_IN_AREA_WITH,
 *   NORTH_OF..WEST_OF, EXACT_*_OFFSET, SAME_DIAGONAL), Objekt-Zelle, deren TYP gemeint ist
 *   (NEXT_TO_OBJECT – Anzeige „neben einem <Objektname>“, jedes gleichartige Objekt zählt),
 *   Objekttyp ordinal+1 (ON_OBJECT, NOT_ON_OBJECT, ALONE_ON_OBJECT, COUNT_OBJECT_IN_AREA,
 *   NEXT_TO_OBJECT_TYPE, ALONE_NEXT_TO_OBJECT_TYPE),
 *   Region-ID (IN_AREA, NOT_IN_AREA, COUNT_IN_AREA)
 * - [MurdokuClue.value] = 0-basierte Zeile/Spalte (IN_ROW/IN_COL), signierter Offset (EXACT_*_OFFSET),
 *   Mindestanzahl Personen (COUNT_IN_AREA), Objekttyp ordinal+1 (COUNT_OBJECT_IN_AREA),
 *   zweiter Objekttyp ordinal+1 (NEXT_TO_OBJECT_TYPE, ALONE_NEXT_TO_OBJECT_TYPE, 0 = keiner)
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
    /** Steht nicht auf einem Objekt des Typs [other]. */
    NOT_ON_OBJECT,
    /** Einzige Person auf einem Objekt des Typs [other] (steht selbst darauf, sonst niemand). */
    ALONE_ON_OBJECT,
    NORTH_OF, SOUTH_OF, EAST_OF, WEST_OF,
    EXACT_ROW_OFFSET, EXACT_COL_OFFSET,
    SAME_DIAGONAL,
    COUNT_IN_AREA, COUNT_OBJECT_IN_AREA,
    CORNER, EDGE,
    /**
     * Einzige Person neben einem Objekt-Typ (other, optional value als zweiter Typ):
     * Der Verdächtige steht neben dem Objekt UND kein anderer darf neben einem
     * solchen Objekt stehen. Hinten angefügt, damit bestehende Ordinal-Werte stabil bleiben.
     */
    ALONE_NEXT_TO_OBJECT_TYPE,
    /** Steht nicht neben einem Objekt der Typen [MurdokuClue.other]/[MurdokuClue.value]. Hinten angefügt (Ordinal-Stabilität). */
    NOT_NEXT_TO_OBJECT_TYPE,
    /** Steht nicht in einer Ecke. Hinten angefügt (Ordinal-Stabilität). */
    NOT_CORNER,
    /**
     * Disjunktion ("oder"): erfüllt, wenn mindestens eine Alternative in [MurdokuClue.alternatives]
     * erfüllt ist; definitiv verletzt, wenn alle Alternativen verletzt sind.
     * Hinten angefügt (Ordinal-Stabilität).
     */
    ANY_OF,
    /**
     * Anker-Clue: steht neben dem KONKRETEN Objekt auf Zelle [MurdokuClue.other]
     * (orthogonal, dasselbe Gebiet). Der Hinweistext zeigt die Koordinate des
     * Objekts, wenn der Typ mehrfach im Level vorkommt. Hinten angefügt (Ordinal-Stabilität).
     */
    NEXT_TO_OBJECT_AT,
    /**
     * Universal-Clue: steht neben JEDER Zelle mit Objekttyp [MurdokuClue.other]
     * (ordinal+1) – Schnittmenge aller Instanzen, nicht Vereinigung.
     * Hinten angefügt (Ordinal-Stabilität).
     */
    NEXT_TO_EVERY_OBJECT,
    /**
     * Steht neben DEMSELBEN Objekt wie die Bezugsperson [MurdokuClue.other] –
     * Instanz-Identität statt bloßem Zelltyp (Issue #60): Ein Mehrzellen-Objekt
     * (z. B. ein 2-Zellen-Bett) ist EINE Instanz; erfüllt, wenn beide neben
     * derselben Instanz des Typs [MurdokuClue.value] (ordinal+1) stehen.
     * Hinten angefügt (Ordinal-Stabilität).
     */
    NEXT_TO_SAME_OBJECT_AS,
    /**
     * Globaler Brett-Clue (Referenz: countOnObject): Genau [MurdokuClue.value]
     * Personen stehen auf einem Objekt des Typs [MurdokuClue.other] (ordinal+1).
     * Brett-Clues haben keinen Verdächtigen (suspect = 0) – sie gelten brettweit.
     * Hinten angefügt (Ordinal-Stabilität).
     */
    PERSONS_ON_OBJECT,
    /**
     * Globaler Brett-Clue (Referenz: emptyRooms): Genau [MurdokuClue.value]
     * Gebiete enthalten keine einzige Person. Brett-Clue, suspect = 0.
     * Hinten angefügt (Ordinal-Stabilität).
     */
    EMPTY_AREAS,
    /**
     * Referenz: sameLineAsObject – der Verdächtige steht in derselben Zeile/Spalte
     * wie ein Objekt des Typs [MurdokuClue.other] (ordinal+1). [MurdokuClue.value]:
     * 1 = Spalte, 2 = Zeile, 3 = Zeile oder Spalte. Typbasiert (keine Koordinate –
     * die Referenz lehnt „(Z7/S6)“-Anker ausdrücklich ab). Hinten angefügt.
     */
    SAME_LINE_AS_OBJECT,
    /**
     * Referenz: directionFromObject – der Verdächtige steht in Richtung
     * [MurdokuClue.value] (0 = nördlich, 1 = östlich, 2 = südlich, 3 = westlich)
     * von einem Objekt des Typs [MurdokuClue.other] (ordinal+1); bei
     * [MurdokuClue.value2] = 1 von JEDER Instanz (Referenz: ∀-Form für mehrfach
     * vorkommende Typen). Typbasiert, keine Koordinate. Hinten angefügt.
     */
    DIRECTION_FROM_OBJECT,
    /**
     * Referenz: sameRoomAsObject – das Gebiet des Verdächtigen enthält ein Objekt
     * des Typs [MurdokuClue.other] (ordinal+1); bei [MurdokuClue.value2] = 1 ist
     * er zudem ALLEIN in diesem Gebiet (Referenz: alone-Variante, nur wenn sonst
     * niemand – Opfer eingeschlossen – das Gebiet teilt). Hinten angefügt.
     */
    SAME_AREA_AS_OBJECT,
    /**
     * Referenz: not(sameRoomAsObject) – das Gebiet des Verdächtigen enthält KEIN
     * Objekt des Typs [MurdokuClue.other] (ordinal+1). Wird nur für Typen angeboten,
     * die anderweitig auf dem Brett vorkommen. Hinten angefügt.
     */
    NOT_SAME_AREA_AS_OBJECT,
    /**
     * Referenz: not(sameLineAsObject) – der Verdächtige steht in KEINER gemeinsamen
     * Zeile/Spalte mit einem Objekt des Typs [MurdokuClue.other].
     * [MurdokuClue.value]: 1 = Spalte, 2 = Zeile, 3 = Zeile oder Spalte.
     * Nur bei EINDEUTIGER Objekt-Instanz (Referenz-Regel gegen „(Z/S)“-Anker).
     * Hinten angefügt.
     */
    NOT_SAME_LINE_AS_OBJECT,
    /**
     * Referenz: not(directionFromObject) – der Verdächtige steht NICHT in Richtung
     * [MurdokuClue.value] (0 = nördlich, 1 = östlich, 2 = südlich, 3 = westlich)
     * vom Objekt des Typs [MurdokuClue.other]. Nur bei EINDEUTIGER Objekt-Instanz.
     * Hinten angefügt.
     */
    NOT_DIRECTION_FROM_OBJECT
}

@Serializable
data class MurdokuClue(
    val suspect: Int,
    val type: MurdokuClueType,
    val other: Int = 0,
    val value: Int = 0,
    val value2: Int = -1,
    /** Alternativen bei [MurdokuClueType.ANY_OF] (sonst leer). */
    val alternatives: List<MurdokuClue> = emptyList()
) {
    /**
     * Globaler Brett-Clue (Referenz: boardClues): kein Verdächtiger (suspect = 0),
     * gilt brettweit. Alle Stellen, die pro Verdächtigem filtern, überspringen
     * Brett-Clues; Solver, Validator und Deduction werten sie wie jeden Clue aus.
     */
    val isBoardClue: Boolean
        get() = suspect == 0 && (type == MurdokuClueType.PERSONS_ON_OBJECT || type == MurdokuClueType.EMPTY_AREAS)
}
