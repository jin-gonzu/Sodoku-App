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
    NOT_DIRECTION_FROM_OBJECT,
    /** Diagonal-Richtungen (Referenz: DIRS8) – nordöstlich usw. Hinten angefügt. */
    NE_OF,
    SE_OF,
    SW_OF,
    NW_OF,
    /**
     * Referenz: directionFromAttr – der Verdächtige steht in Richtung
     * [MurdokuClue.value2] (0..7, 8 Himmelsrichtungen) von {mindestens einer | jeder}
     * Person mit dem Merkmal ([MurdokuClue.other] = Merkmal-ID,
     * [MurdokuClue.value] = Merkmal-Wert, [MurdokuClue.other2] 0 = „einer“,
     * 1 = „jeder“). Das Opfer zählt mit (Referenz). Hinten angefügt.
     */
    DIRECTION_FROM_ATTR,
    /**
     * Referenz: roomAttribute – in [MurdokuClue.value2] = 0 niemand / 1 mindestens
     * eine / 2 alle anderen Personen des Gebiets trägt das Merkmal
     * ([MurdokuClue.other] = Merkmal-ID, [MurdokuClue.value] = Merkmal-Wert,
     * [MurdokuClue.other2] = 1 schließt den Verdächtigen selbst aus – Referenz:
     * excludeSelf). Hinten angefügt.
     */
    ROOM_ATTRIBUTE,
    /**
     * Referenz: roomCompanion – der Verdächtige ist allein mit genau
     * [MurdokuClue.value2] weiteren VERDÄCHTIGEN (Opfer zählt nie) in seinem
     * Gebiet, und jeder von ihnen trägt das Merkmal. Hinten angefügt.
     */
    ROOM_COMPANION,
    /**
     * Referenz: aloneWith – der Verdächtige ist allein mit der namentlich genannten
     * Person [MurdokuClue.other] und genau [MurdokuClue.value2] weiteren, die das
     * Merkmal ([MurdokuClue.other2] = Merkmal-ID, [MurdokuClue.value] = Wert)
     * tragen; [MurdokuClue.value3] > 0 verlangt eine dieser Personen in der
     * Himmelsrichtung (1 = N, 2 = O, 3 = S, 4 = W). Hinten angefügt.
     */
    ALONE_WITH,
    /**
     * Referenz: roomExists – im Gebiet des Verdächtigen stand jemand auf/neben einem
     * Objekt oder an einer Eck-/Rand-Zelle. [MurdokuClue.other] = namentliche Person
     * (0 = egal), [MurdokuClue.other2] = Merkmal-ID (0 = egal),
     * [MurdokuClue.value] = Merkmal-Wert, [MurdokuClue.value2] = Relation
     * (0 = auf Objekt, 1 = neben Objekt, 2 = Ecke, 3 = Rand),
     * [MurdokuClue.value3] = Objekttyp (bei Relation 0/1). Hinten angefügt.
     */
    ROOM_EXISTS,
    /**
     * Referenz: inside – der Verdächtige hält sich INNEN auf (kein Außen-Gebiet,
     * Referenz Room.outside). Hinten angefügt (Ordinal-Stabilität).
     */
    INSIDE,
    /**
     * Referenz: outside – der Verdächtige hält sich IM FREIEN auf
     * (Gebiet mit outside-Flag). Hinten angefügt (Ordinal-Stabilität).
     */
    OUTSIDE,
    /**
     * Referenz: uniqueInside – der Verdächtige ist die EINZIGE Person innen
     * (Opfer eingerechnet). Hinten angefügt (Ordinal-Stabilität).
     */
    UNIQUE_INSIDE,
    /**
     * Referenz: uniqueOutside – der Verdächtige ist die EINZIGE Person im Freien
     * (Opfer eingerechnet). Hinten angefügt (Ordinal-Stabilität).
     */
    UNIQUE_OUTSIDE,
    /**
     * Referenz: insideXor – der Verdächtige und die Bezugsperson
     * [MurdokuClue.other] stehen auf VERSCHIEDENEN Seiten (einer innen, einer
     * draußen). Hinten angefügt (Ordinal-Stabilität).
     */
    INSIDE_XOR,
    /**
     * Referenz: nearWindow – der Verdächtige steht neben einem Fenster
     * ([MurdokuBoardFeatures]). Hinten angefügt (Ordinal-Stabilität).
     */
    NEAR_WINDOW,
    /**
     * Referenz: nearDoor – der Verdächtige steht neben einer Tür
     * ([MurdokuBoardFeatures], Türen zählen zweiseitig). Hinten angefügt.
     */
    NEAR_DOOR,
    /**
     * Referenz: uniqueNearWindow – der Verdächtige ist die EINZIGE Person neben
     * einem Fenster. Hinten angefügt (Ordinal-Stabilität).
     */
    UNIQUE_NEAR_WINDOW,
    /**
     * Referenz: uniqueNearDoor – der Verdächtige ist die EINZIGE Person neben
     * einer Tür. Hinten angefügt (Ordinal-Stabilität).
     */
    UNIQUE_NEAR_DOOR,
    /**
     * Referenz: notAlone – mindestens eine weitere Person (Opfer eingerechnet)
     * teilt das Gebiet des Verdächtigen. Hinten angefügt (Ordinal-Stabilität).
     */
    NOT_ALONE,
    /**
     * Globaler Brett-Clue (Referenz: everyRoomCount): In JEDEM Gebiet stehen genau
     * [MurdokuClue.value] Personen (Opfer eingerechnet). Brett-Clue, suspect = 0.
     * Hinten angefügt (Ordinal-Stabilität).
     */
    EVERY_AREA_COUNT,
    /**
     * Referenz: not - generische Negation ueber JEDEN Clue. [MurdokuClue.alternatives]
     * traegt genau den inneren Clue. Hinten angefuegt (Ordinal-Stabilitaet).
     */
    NOT_OF,
    /**
     * Referenz: and - Konjunktion: ALLE Clues in [MurdokuClue.alternatives] muessen
     * erfuellt sein. Hinten angefuegt (Ordinal-Stabilitaet).
     */
    AND_OF
}

@Serializable
data class MurdokuClue(
    val suspect: Int,
    val type: MurdokuClueType,
    val other: Int = 0,
    val value: Int = 0,
    val value2: Int = -1,
    /** Dritter Parameter (pro Typ unterschiedlich, z. B. Raum-Qualifier oder Merkmal-ID). */
    val other2: Int = 0,
    /** Vierter Parameter (pro Typ unterschiedlich, z. B. Himmelsrichtung oder Relation). */
    val value3: Int = 0,
    /** Typ-Liste (Referenz: nearObjectAny – neben einem der Typen, volle Menge). */
    val types: List<Int> = emptyList(),
    /** Alternativen: bei [MurdokuClueType.ANY_OF]/[MurdokuClueType.AND_OF] die Kinder, bei [MurdokuClueType.NOT_OF] der innere Clue (sonst leer). */
    val alternatives: List<MurdokuClue> = emptyList()
) {
    /**
     * Globaler Brett-Clue (Referenz: boardClues): kein Verdächtiger (suspect = 0),
     * gilt brettweit. Alle Stellen, die pro Verdächtigem filtern, überspringen
     * Brett-Clues; Solver, Validator und Deduction werten sie wie jeden Clue aus.
     */
    val isBoardClue: Boolean
        get() = suspect == 0 && (type == MurdokuClueType.PERSONS_ON_OBJECT || type == MurdokuClueType.EMPTY_AREAS || type == MurdokuClueType.EVERY_AREA_COUNT)
}
