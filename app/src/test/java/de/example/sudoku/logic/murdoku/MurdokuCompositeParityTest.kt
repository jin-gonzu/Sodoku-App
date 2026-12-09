package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet der generischen Composite-Clues (compositeClues.ts):
 *  - NotClue: Negation ueber JEDEN Clue; violatedBy bleibt false (Referenz-
 *    Default), candidateCells schliesst nur Zellen aus, in denen der innere
 *    Clue DEFINITIV wahr ist (UnaryClue.definiteCells).
 *  - AndClue: alle Kinder muessen erfuellt sein; ein verletztes Kind genuegt
 *    fuer violatedBy; candidateCells = Schnitt der berechenbaren Kinder.
 *  - OrClue (ANY_OF): Vereinigung, nur wenn ALLE Kinder berechenbar sind.
 *  - Beliebig verschachtelbar; das Subject des Composites wird an die
 *    Kinder weitergereicht.
 */
class MurdokuCompositeParityTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) { if (it < 8) 0 else 1 }
    private val objects = IntArray(cells)

    // p1@5, p2@6 (Region 0), p3@9, Opfer p4@10 (Region 1).
    private val values = IntArray(cells) { 0 }.also { it[5] = 1; it[6] = 2; it[9] = 3; it[10] = 4 }
    private val victimPerson = 4

    private fun holds(clue: MurdokuClue, vals: IntArray = values) =
        MurdokuClueEval.holds(clue, vals, size, regions, -1, objects, victimPerson = victimPerson)

    private fun violated(clue: MurdokuClue, vals: IntArray = values) =
        MurdokuClueEval.violated(clue, vals, size, regions, -1, objects, victimPerson = victimPerson)

    private fun candidateCells(clue: MurdokuClue, vals: IntArray = values): Set<Int> =
        MurdokuClueEval.candidateCells(clue, vals, size, regions, -1, objects, victimPerson = victimPerson)

    /** Raum-Ecken (Referenz isCorner: zwei senkrechte Waende = Brett- oder Raumgrenze). */
    private val corners = setOf(0, 3, 4, 7, 8, 11, 12, 15)
    /** Von p2/p3/Opfer belegte Zellen. */
    private val occupied = setOf(6, 9, 10)

    @Test
    fun `NOT_OF ueber absolutem Clue negiert holds und prunt komplementaer`() {
        val notCorner = MurdokuClue(
            1, MurdokuClueType.NOT_OF,
            alternatives = listOf(MurdokuClue(1, MurdokuClueType.CORNER))
        )
        // p1 steht auf 5 (keine Ecke) -> NOT(corner) erfuellt.
        assertTrue(holds(notCorner))
        // Referenz: NotClue ueberschreibt violatedBy nicht.
        assertFalse(violated(notCorner))
        // p1 auf einer Ecke -> NOT(corner) verletzt.
        val onCorner = values.copyOf().also { it[5] = 0; it[0] = 1 }
        assertFalse(holds(notCorner, onCorner))
        // Pruning: alle Nicht-Ecken bleiben Kandidaten (auch belegte Zellen,
        // Referenz: strukturelle Menge ueber das ganze Brett).
        assertEquals((0..15).toSet() - corners, candidateCells(notCorner))
    }

    @Test
    fun `NOT_OF ueber relationaler Semantik prunt nicht`() {
        // not(sameRoom p2): p1 (Region 0) und p2 (Region 0) -> innner true -> not false.
        val notSameRoom = MurdokuClue(
            1, MurdokuClueType.NOT_OF,
            alternatives = listOf(MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 2))
        )
        assertFalse(holds(notSameRoom))
        assertFalse(violated(notSameRoom))
        // Relationaler Clue hat keine definite-Menge -> kein strukturelles
        // Pruning (Referenz: definiteCells null); die lokale Trial-Bewertung
        // laesst alle freien Zellen offen.
        assertEquals((0..15).toSet() - occupied, candidateCells(notSameRoom))

        // p1 in Region 1: inner false -> not true.
        val apart = values.copyOf().also { it[5] = 0; it[9] = 1; it[0] = 3 }
        assertTrue(holds(notSameRoom, apart))
    }

    @Test
    fun `AND_OF verlangt alle Kinder und schneidet Kandidaten`() {
        val and = MurdokuClue(
            1, MurdokuClueType.AND_OF,
            alternatives = listOf(
                MurdokuClue(1, MurdokuClueType.CORNER),
                MurdokuClue(1, MurdokuClueType.EDGE)
            )
        )
        // p1@5: keine Ecke -> AND nicht erfuellt.
        assertFalse(holds(and))
        // Ecke+Rand: p1 auf 0 erfuellt beide.
        val onCorner = values.copyOf().also { it[5] = 0; it[0] = 1 }
        assertTrue(holds(and, onCorner))
        // violated, sobald ein Kind definitiv verletzt ist (Referenz AndClue.violatedBy).
        assertTrue(violated(and))
        // Kandidaten = Schnitt(Raum-Ecken, Waende) = Raum-Ecken.
        assertEquals(corners, candidateCells(and))
    }

    @Test
    fun `ANY_OF vereint nur vollstaendig berechenbare Kinder`() {
        // Beide Kinder absolut -> Vereinigung: NOT(corner) ∪ Rand = alles.
        val or = MurdokuClue(
            1, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(1, MurdokuClueType.NOT_OF, alternatives = listOf(MurdokuClue(1, MurdokuClueType.CORNER))),
                MurdokuClue(1, MurdokuClueType.EDGE)
            )
        )
        assertEquals((0..15).toSet(), candidateCells(or))

        // Ein relationaler Kandidat (SAME_AREA_AS) schaltet das strukturelle
        // Pruning aus (Referenz OrClue.candidateCells: null wenn EIN Kind null
        // ist); die lokale Trial-Bewertung bleibt: ausgeschlossen sind nur
        // belegte Zellen und Zellen, in denen BEIDE Alternativen verletzt sind
        // (Nicht-Ecken ausserhalb von p2s Gebiet).
        val mixed = MurdokuClue(
            1, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(1, MurdokuClueType.CORNER),
                MurdokuClue(1, MurdokuClueType.SAME_AREA_AS, other = 2)
            )
        )
        assertEquals((0..15).toSet() - setOf(6, 9, 10, 13, 14), candidateCells(mixed))
    }

    @Test
    fun `Verschachtelung NOT_OF ueber AND_OF rechnet rekursiv`() {
        // not(and(corner, inArea 0)): Kandidaten = alles ausser Region-0-Ecken.
        val nested = MurdokuClue(
            1, MurdokuClueType.NOT_OF,
            alternatives = listOf(
                MurdokuClue(
                    1, MurdokuClueType.AND_OF,
                    alternatives = listOf(
                        MurdokuClue(1, MurdokuClueType.CORNER),
                        MurdokuClue(1, MurdokuClueType.IN_AREA, value = 0)
                    )
                )
            )
        )
        assertEquals((0..15).toSet() - setOf(0, 3, 4, 7), candidateCells(nested))
        // p1 auf 0 (Region-0-Ecke): inner true -> not false.
        val onInner = values.copyOf().also { it[5] = 0; it[0] = 1 }
        assertFalse(holds(nested, onInner))
        // p1 auf 12 (Ecke, aber Region 1): inner false -> not true.
        val otherCorner = values.copyOf().also { it[5] = 0; it[12] = 1 }
        assertTrue(holds(nested, otherCorner))
    }

    @Test
    fun `Subject-Bindung wird an die Kinder weitergereicht`() {
        // Innere Alternative traegt suspect=2, das Composite gilt fuer p1:
        // Referenz reicht das Subject an den inneren Clue durch.
        val notSameRoom = MurdokuClue(
            1, MurdokuClueType.NOT_OF,
            alternatives = listOf(MurdokuClue(2, MurdokuClueType.SAME_AREA_AS, other = 2))
        )
        // p1 (5) und p2 (6) in Region 0 -> inner true -> not false.
        assertFalse(holds(notSameRoom))
        // Subject-Bindung: Der innere Clue wird fuer p1 (nicht p3) ausgewertet -
        // p1@12 (Region 1) und p2@6 (Region 0) sind nicht im selben Gebiet,
        // also ist not(sameRoom) erfuellt.
        val victimElsewhere = values.copyOf().also { it[5] = 0; it[12] = 1 }
        assertTrue(holds(notSameRoom, victimElsewhere))
    }
}
