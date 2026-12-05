package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject

/**
 * Übersetzt die Freitext-Clues der Level-JSONs (char_quote_en/char_subquote_en)
 * in strukturierte [MurdokuClue]s, damit sie gegen die Belegung verifiziert werden.
 * Erkannte Muster: „only person on/in/sitting … X" ([MurdokuClueType.ALONE_ON_OBJECT])
 * und „not on/in/sitting … X" ([MurdokuClueType.NOT_ON_OBJECT]).
 * Nicht erkannte Texte bleiben reiner Anzeigetext ohne Verifikation.
 */
internal object MurdokuClueParser {

    /** Objektnamen im Freitext -> Objekttyp (ordinal+1); längste zuerst. */
    private val OBJECT_WORDS: List<Pair<String, Int>> = listOf(
        "water puddle" to MurdokuObject.OIL.ordinal + 1,
        "mud puddle" to MurdokuObject.OIL.ordinal + 1,
        "oil slick" to MurdokuObject.OIL.ordinal + 1,
        "potted plant" to MurdokuObject.PLANT.ordinal + 1,
        "lamppost" to MurdokuObject.LAMPOST.ordinal + 1,
        "painting" to MurdokuObject.PAINTING.ordinal + 1,
        "carpet" to MurdokuObject.CARPET.ordinal + 1,
        "plant" to MurdokuObject.PLANT.ordinal + 1,
        "chair" to MurdokuObject.CHAIR.ordinal + 1,
        "shelf" to MurdokuObject.SHELF.ordinal + 1,
        "table" to MurdokuObject.TABLE.ordinal + 1,
        "locker" to MurdokuObject.LOCKER.ordinal + 1,
        "piano" to MurdokuObject.PIANO.ordinal + 1,
        "clock" to MurdokuObject.CLOCK.ordinal + 1,
        "flowers" to MurdokuObject.FLOWERS.ordinal + 1,
        "shrub" to MurdokuObject.SHRUB.ordinal + 1,
        "barrel" to MurdokuObject.BARREL.ordinal + 1,
        "crate" to MurdokuObject.CRATE.ordinal + 1,
        "bed" to MurdokuObject.BED.ordinal + 1,
        "box" to MurdokuObject.BOX.ordinal + 1,
        "car" to MurdokuObject.CAR.ordinal + 1,
        "tree" to MurdokuObject.TREE.ordinal + 1,
        "tv" to MurdokuObject.TV.ordinal + 1,
        "safe" to MurdokuObject.SAFE.ordinal + 1
    )

    private val ONLY_PERSON = Regex("""only person (?:sitting on|sitting in|on|in) (?:a |an |the )?([a-z]+(?: [a-z]+){0,2})""")
    private val NOT_ON = Regex("""not (?:sitting on|sitting in|on|in) (?:a |an |the )?([a-z]+(?: [a-z]+){0,2})""")

    /** Parst alle Freitext-Clues; Index in [clueTexts] = Person (suspect = Index + 1). */
    fun parseAll(clueTexts: List<String>): List<MurdokuClue> =
        clueTexts.flatMapIndexed { index, text -> parse(text, suspect = index + 1) }

    /** Parst einen Freitext-Clue der Person [suspect] in strukturierte Clues. */
    fun parse(text: String, suspect: Int): List<MurdokuClue> {
        val normalized = text.replace('\n', ' ').lowercase()
        val out = mutableListOf<Pair<Int, MurdokuClue>>()
        for (match in ONLY_PERSON.findAll(normalized)) {
            objectTypeOf(match.groupValues[1])?.let {
                out.add(match.range.first to MurdokuClue(suspect, MurdokuClueType.ALONE_ON_OBJECT, other = it))
            }
        }
        for (match in NOT_ON.findAll(normalized)) {
            objectTypeOf(match.groupValues[1])?.let {
                out.add(match.range.first to MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = it))
            }
        }
        return out.sortedBy { it.first }.map { it.second }
    }

    /** Längstes passendes Objektwort im Text nach der Präposition, sonst null. */
    private fun objectTypeOf(rest: String): Int? =
        OBJECT_WORDS.firstNotNullOfOrNull { (word, type) ->
            if (Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(rest)) type else null
        }
}
