package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject

/**
 * Uebersetzt die Freitext-Clues der Level-JSONs (char_quote_en/char_subquote_en)
 * in strukturierte [MurdokuClue]s, damit sie gegen die Belegung verifiziert werden.
 *
 * Erkannte Muster (konservativ – Disjunktionen mit "or" werden als ANY_OF aus den
 * Alternativen gebaut; parst eine Alternative nicht eindeutig, bleibt der Satz
 * reiner Anzeigetext, damit z. B. "in the first or in the last column" nicht als
 * einzelnes LAST_COL missverstanden wird):
 * - "only person on/in/sitting … X" -> ALONE_ON_OBJECT, "not on/in/sitting … X" -> NOT_ON_OBJECT
 * - "only person beside/next to … X" -> ALONE_NEXT_TO_OBJECT_TYPE (niemand anders darf neben X stehen)
 * - "was/is [sitting] on|in a X" (Objektwort) -> ON_OBJECT, "was/is beside a X" -> NEXT_TO_OBJECT_TYPE
 * - "was/is alone" (nicht "alone with/on") -> ALONE_IN_AREA
 * - "was/is in a corner" -> CORNER
 * - "was/is in the <ordinal> row/column", "top/bottom row", "first/last column", "row|column N" -> IN_ROW/IN_COL/TOP_ROW/...
 * - "was/is in [the] <Raumname>" / "not in <Raumname>" -> IN_AREA/NOT_IN_AREA (Raumnamen ueber [roomNames])
 * - "was/is north|south|east|west of <Name>" -> NORTH_OF..WEST_OF (Personennamen ueber [personNames])
 * - "was/is [exactly] N row(s) north/south/above/below of <Name>" -> EXACT_ROW_OFFSET
 * - "was/is [exactly] N column(s) east/west of <Name>" -> EXACT_COL_OFFSET
 * - "was/is [not] in the same area|island|room as <Name>" -> SAME_AREA_AS/DIFF_AREA_FROM,
 *   "same diagonal as <Name>" -> SAME_DIAGONAL
 *
 * Nicht erkannte Texte bleiben reiner Anzeigetext ohne Verifikation.
 */
internal object MurdokuClueParser {

    /** Objektnamen im Freitext -> Objekttyp (ordinal+1); laengste zuerst. */
    private val OBJECT_WORDS: List<Pair<String, Int>> = listOf(
        "water puddle" to MurdokuObject.OIL.ordinal + 1,
        "mud puddle" to MurdokuObject.OIL.ordinal + 1,
        "oil slick" to MurdokuObject.OIL.ordinal + 1,
        "potted plant" to MurdokuObject.PLANT.ordinal + 1,
        "palm tree" to MurdokuObject.PALMTREE.ordinal + 1,
        "teddy bear" to MurdokuObject.TEDDY_BEAR.ordinal + 1,
        "old register" to MurdokuObject.OLD_REGISTER.ordinal + 1,
        "lamppost" to MurdokuObject.LAMPOST.ordinal + 1,
        "painting" to MurdokuObject.PAINTING.ordinal + 1,
        "trashcan" to MurdokuObject.TRASHCAN.ordinal + 1,
        "carpet" to MurdokuObject.CARPET.ordinal + 1,
        "cactus" to MurdokuObject.CACTUS.ordinal + 1,
        "boulder" to MurdokuObject.BOULDER.ordinal + 1,
        "statue" to MurdokuObject.STATUE.ordinal + 1,
        "easel" to MurdokuObject.EASEL.ordinal + 1,
        "register" to MurdokuObject.REGISTER.ordinal + 1,
        "carriage" to MurdokuObject.CARRIAGE.ordinal + 1,
        "rowboat" to MurdokuObject.ROWBOAT.ordinal + 1,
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
        "bonsai" to MurdokuObject.BONSAI.ordinal + 1,
        "bear" to MurdokuObject.BEAR.ordinal + 1,
        "horse" to MurdokuObject.HORSE.ordinal + 1,
        "shark" to MurdokuObject.SHARK.ordinal + 1,
        "rubble" to MurdokuObject.RUBBLE.ordinal + 1,
        "boat" to MurdokuObject.BOAT.ordinal + 1,
        "bus" to MurdokuObject.BUS.ordinal + 1,
        "raft" to MurdokuObject.RAFT.ordinal + 1,
        "bed" to MurdokuObject.BED.ordinal + 1,
        "box" to MurdokuObject.BOX.ordinal + 1,
        "car" to MurdokuObject.CAR.ordinal + 1,
        "tree" to MurdokuObject.TREE.ordinal + 1,
        "tv" to MurdokuObject.TV.ordinal + 1,
        "safe" to MurdokuObject.SAFE.ordinal + 1
    )

    private val ONLY_PERSON = Regex("""only person (?:sitting on|sitting in|on|in) (?:a |an |the )?([a-z]+(?: [a-z]+){0,2})""")
    private val ONLY_PERSON_BESIDE = Regex("""only person (?:beside|next to) (?:a |an |the )?([a-z]+(?: [a-z]+){0,2})""")
    private val NOT_ON = Regex("""not (?:sitting on|sitting in|on|in) (?:a |an |the )?([a-z]+(?: [a-z]+){0,2})""")

    private val ON_OBJECT = Regex("""\b(?:was|is)\s+(?!not\b)(?:sitting\s+)?(?:on|in)\s+(?:a\s+|an\s+|the\s+)?([a-z]+(?: [a-z]+){0,2})""")
    private val BESIDE = Regex("""\b(?:was|is)\s+(?!not\b)beside\s+(?:a\s+|an\s+|the\s+|some\s+)?([a-z]+(?: [a-z]+){0,2})""")
    private val ALONE = Regex("""\b(?:was|is)\s+alone\b(?!\s+(?:with|on)\b)""")
    private val CORNER = Regex("""\b(?:was|is)\s+(?!not\b)in\s+a\s+corner\b""")
    private val ROW_COL = Regex("""\b(?:in\s+)?(?:the\s+)?(top|bottom|first|last|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|eleventh|twelfth|\d+)\s*(?:st|nd|rd|th)?\s+(rows?|columns?)\b""")
    private val ROW_COL_NUM = Regex("""\b(?:row|column)\s+(\d+)\b""")
    private val DIRECTION = Regex("""\b(?:was|is)\s+(north|south|east|west)\s+of\s+([a-z]+)\b""")
    private val EXACT_ROW = Regex("""\b(?:was|is)\s+(?:exactly\s+)?([a-z]+|\d+)\s+rows?\s+(north|south|above|below)\s+of\s+([a-z]+)\b""")
    private val EXACT_COL = Regex("""\b(?:was|is)\s+(?:exactly\s+)?([a-z]+|\d+)\s+columns?\s+(east|west)\s+of\s+([a-z]+)\b""")
    private val SAME_KIND_AS = Regex("""\b(?:was|is)\s+(not\s+)?(?:in\s+)?the\s+same\s+(area|island|room|diagonal)\s+as\s+([a-z]+)\b""")
    private val OR = Regex("""\bor\b""")
    private val OR_SPLIT = Regex("""\s+or\s+""")
    private val EITHER = Regex("""\beither\b""")
    private val NOT = Regex("""\bnot\b""")
    private val WHITESPACE = Regex("""\s+""")
    private val VERB = Regex("""\b(?:was|is)\b""")
    private val NOT_BESIDE = Regex("""\b(?:was|is)\s+not\s+(?:beside|next\s+to)\s+(?:a\s+|an\s+|the\s+|some\s+)?([a-z]+(?: [a-z]+){0,2})""")
    private val NOT_CORNER = Regex("""\b(?:was|is)\s+not\s+in\s+a\s+corner\b""")

    /** Ordinalwoerter -> 0-basierter Index ("fifth row" = Zeile 4). */
    private val ORDINALS = listOf(
        "first", "second", "third", "fourth", "fifth", "sixth",
        "seventh", "eighth", "ninth", "tenth", "eleventh", "twelfth"
    ).withIndex().associate { (i, w) -> w to i }

    /** Zahlwoerter fuer exakte Offsets ("exactly one row north of …"). */
    private val NUMBER_WORDS = listOf(
        "one", "two", "three", "four", "five", "six",
        "seven", "eight", "nine", "ten", "eleven", "twelve"
    ).withIndex().associate { (i, w) -> w to i + 1 }

    /** Parst alle Freitext-Clues; Index in [clueTexts] = Person (suspect = Index + 1). */
    fun parseAll(
        clueTexts: List<String>,
        roomNames: List<String> = emptyList(),
        personNames: List<String> = emptyList()
    ): List<MurdokuClue> =
        clueTexts.flatMapIndexed { index, text -> parse(text, suspect = index + 1, roomNames, personNames) }

    /** Parst einen Freitext-Clue der Person [suspect] in strukturierte Clues. */
    fun parse(
        text: String,
        suspect: Int,
        roomNames: List<String> = emptyList(),
        personNames: List<String> = emptyList()
    ): List<MurdokuClue> {
        val normalized = text.replace('\n', ' ').lowercase()
        val out = mutableListOf<Pair<Int, MurdokuClue>>()
        for (match in ONLY_PERSON.findAll(normalized)) {
            objectTypeOf(match.groupValues[1])?.let {
                out.add(match.range.first to MurdokuClue(suspect, MurdokuClueType.ALONE_ON_OBJECT, other = it))
            }
        }
        for (match in ONLY_PERSON_BESIDE.findAll(normalized)) {
            objectTypeOf(match.groupValues[1])?.let {
                out.add(match.range.first to MurdokuClue(suspect, MurdokuClueType.ALONE_NEXT_TO_OBJECT_TYPE, other = it))
            }
        }
        for (match in NOT_ON.findAll(normalized)) {
            objectTypeOf(match.groupValues[1])?.let {
                out.add(match.range.first to MurdokuClue(suspect, MurdokuClueType.NOT_ON_OBJECT, other = it))
            }
        }

        // Raumname (Index = Region-ID) und Personenname (Index + 1 = Person) fuer die relationalen Muster.
        val roomNameSet = roomNames.map { it.lowercase() }.filter { it.isNotBlank() }.toSet()
        val rooms = roomNames.withIndex()
            .filter { (_, name) -> name.isNotBlank() }
            .sortedByDescending { (_, name) -> name.length }
            .map { (id, name) -> id to Regex("""\b(?:was|is)\s+(not\s+)?in\s+(?:a\s+|an\s+|the\s+)?${Regex.escape(name.lowercase())}\b""") }
        val persons = personNames.withIndex()
            .mapNotNull { (i, name) ->
                val n = name.lowercase()
                if (n.isNotBlank() && ' ' !in n) n to i + 1 else null
            }
            .toMap()

        for ((sentence, offset) in sentencesWithOffset(normalized)) {
            // Disjunktion ("A or B") als ANY_OF aus den Alternativen aufbauen.
            if (OR.containsMatchIn(sentence)) {
                parseOrSentence(sentence, suspect, roomNames, personNames)?.let {
                    out.add(offset to it)
                }
                continue
            }
            fun add(match: MatchResult, clue: MurdokuClue?) {
                if (clue != null) out.add(offset + match.range.first to clue)
            }
            for (match in NOT_BESIDE.findAll(sentence)) {
                objectTypeOf(match.groupValues[1])?.let {
                    add(match, MurdokuClue(suspect, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = it))
                }
            }
            for (match in NOT_CORNER.findAll(sentence)) {
                add(match, MurdokuClue(suspect, MurdokuClueType.NOT_CORNER))
            }
            for (match in ON_OBJECT.findAll(sentence)) {
                val rest = match.groupValues[1]
                // "in the bonsai exhibit" ist der Raum, nicht das Objekt bonsai
                if (rest.startsWith("same ") || rest in roomNameSet) continue
                add(match, objectTypeOf(rest)?.let { MurdokuClue(suspect, MurdokuClueType.ON_OBJECT, other = it) })
            }
            for (match in BESIDE.findAll(sentence)) {
                val rest = match.groupValues[1]
                if (rest.startsWith("same ") || rest in roomNameSet) continue
                add(match, objectTypeOf(rest)?.let { MurdokuClue(suspect, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = it) })
            }
            for (match in ALONE.findAll(sentence)) {
                add(match, MurdokuClue(suspect, MurdokuClueType.ALONE_IN_AREA))
            }
            for (match in CORNER.findAll(sentence)) {
                add(match, MurdokuClue(suspect, MurdokuClueType.CORNER))
            }
            for (match in ROW_COL.findAll(sentence)) {
                add(match, rowColClue(match.groupValues[1], match.groupValues[2], suspect))
            }
            for (match in ROW_COL_NUM.findAll(sentence)) {
                val isRow = sentence.substring(match.range).startsWith("row")
                val value = match.groupValues[1].toIntOrNull()?.minus(1) ?: continue
                add(match, MurdokuClue(suspect, if (isRow) MurdokuClueType.IN_ROW else MurdokuClueType.IN_COL, value = value))
            }
            for (match in DIRECTION.findAll(sentence)) {
                val person = persons[match.groupValues[2]] ?: continue
                val type = when (match.groupValues[1]) {
                    "north" -> MurdokuClueType.NORTH_OF
                    "south" -> MurdokuClueType.SOUTH_OF
                    "east" -> MurdokuClueType.EAST_OF
                    else -> MurdokuClueType.WEST_OF
                }
                add(match, MurdokuClue(suspect, type, other = person))
            }
            for (match in EXACT_ROW.findAll(sentence)) {
                val person = persons[match.groupValues[3]] ?: continue
                val n = offsetWord(match.groupValues[1]) ?: continue
                val sign = if (match.groupValues[2] in listOf("north", "above")) -1 else 1
                add(match, MurdokuClue(suspect, MurdokuClueType.EXACT_ROW_OFFSET, other = person, value = sign * n))
            }
            for (match in EXACT_COL.findAll(sentence)) {
                val person = persons[match.groupValues[3]] ?: continue
                val n = offsetWord(match.groupValues[1]) ?: continue
                val sign = if (match.groupValues[2] == "east") 1 else -1
                add(match, MurdokuClue(suspect, MurdokuClueType.EXACT_COL_OFFSET, other = person, value = sign * n))
            }
            for (match in SAME_KIND_AS.findAll(sentence)) {
                val person = persons[match.groupValues[3]] ?: continue
                val negated = match.groupValues[1].isNotEmpty()
                val kind = match.groupValues[2]
                val type = when {
                    kind == "diagonal" -> MurdokuClueType.SAME_DIAGONAL
                    negated -> MurdokuClueType.DIFF_AREA_FROM
                    else -> MurdokuClueType.SAME_AREA_AS
                }
                add(match, MurdokuClue(suspect, type, other = person))
            }
            for ((regionId, regex) in rooms) {
                for (match in regex.findAll(sentence)) {
                    val type = if (match.groupValues[1].isNotEmpty()) MurdokuClueType.NOT_IN_AREA else MurdokuClueType.IN_AREA
                    add(match, MurdokuClue(suspect, type, other = regionId))
                }
            }
        }
        return out.sortedBy { it.first }.map { it.second }.distinct()
    }

    /**
     * Parst eine Disjunktion ("A or B [or C]") als [MurdokuClueType.ANY_OF]: jede Alternative
     * wird mit dem normalen Satz-Parser ausgewertet. Damit z. B. "was beside a shrub or a plant"
     * als zwei BESIDE-Alternativen gelesen wird, erhaelt jede Folge-Alternative den Praefix
     * des Kopfes (bis zum letzten Wort bzw. bis was/is).
     * Konservativ: parst eine Alternative nicht eindeutig (genau ein Clue), wird der ganze
     * Satz uebersprungen und bleibt reiner Anzeigetext.
     */
    private fun parseOrSentence(
        sentence: String,
        suspect: Int,
        roomNames: List<String>,
        personNames: List<String>
    ): MurdokuClue? {
        val cleaned = sentence.replace(EITHER, " ").replace(WHITESPACE, " ").trim()
        val parts = cleaned.split(OR_SPLIT).map { it.trim() }.filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val head = parts[0]
        // Negierte Disjunktion ("not in the first or in the last column") ist KEINE
        // Oder-Verknuepfung (De Morgan) – konservativ ueberspringen.
        if (NOT.containsMatchIn(head)) return null
        val prefixUpToLastWord = head.substringBeforeLast(' ').trim()
        val verb = VERB.findAll(head).lastOrNull()
        val prefixUpToVerb = verb?.let { head.substring(0, it.range.last + 1) + " " } ?: ""
        // "in the first or the last column": das Nomen steht nur in der letzten Alternative.
        val tailWord = parts.last().substringAfterLast(' ').trim()
        val alternatives = parts.mapIndexed { i, part ->
            val candidates = if (i == 0) {
                listOf(part, "$part $tailWord")
            } else {
                listOf(prefixUpToLastWord, prefixUpToVerb)
                    .filter { it.isNotBlank() }
                    .flatMap { prefix -> listOf("$prefix $part", "$prefix $part $tailWord") }
            }
            val clues = candidates
                .firstNotNullOfOrNull { c -> parse(c, suspect, roomNames, personNames).takeIf { it.size == 1 } }
                ?: return null
            clues.first()
        }
        return MurdokuClue(suspect, MurdokuClueType.ANY_OF, alternatives = alternatives)
    }

    /** "fifth column" -> IN_COL(4), "top row" -> TOP_ROW, "last column" -> LAST_COL usw. */
    private fun rowColClue(word: String, rowOrCol: String, suspect: Int): MurdokuClue? {
        val isRow = rowOrCol.startsWith("row")
        return when (word) {
            "top" -> if (isRow) MurdokuClue(suspect, MurdokuClueType.TOP_ROW) else null
            "bottom" -> if (isRow) MurdokuClue(suspect, MurdokuClueType.BOTTOM_ROW) else null
            "first" -> if (isRow) MurdokuClue(suspect, MurdokuClueType.TOP_ROW)
                else MurdokuClue(suspect, MurdokuClueType.FIRST_COL)
            "last" -> if (isRow) MurdokuClue(suspect, MurdokuClueType.BOTTOM_ROW)
                else MurdokuClue(suspect, MurdokuClueType.LAST_COL)
            else -> {
                val idx = ORDINALS[word] ?: word.toIntOrNull()?.minus(1) ?: return null
                MurdokuClue(suspect, if (isRow) MurdokuClueType.IN_ROW else MurdokuClueType.IN_COL, value = idx)
            }
        }
    }

    /** "one"/"1" -> 1, sonst null. */
    private fun offsetWord(word: String): Int? = NUMBER_WORDS[word] ?: word.toIntOrNull()

    /** Zerlegt den Text an Satzgrenzen ([.!?]) und liefert (Satz, Offset im Originaltext). */
    private fun sentencesWithOffset(text: String): List<Pair<String, Int>> {
        val out = mutableListOf<Pair<String, Int>>()
        var start = 0
        for (m in Regex("[.!?]+").findAll(text)) {
            val s = text.substring(start, m.range.first)
            if (s.isNotBlank()) out.add(s to start)
            start = m.range.last + 1
        }
        val rest = text.substring(start)
        if (rest.isNotBlank()) out.add(rest to start)
        return out
    }

    /** Laengstes passendes Objektwort im Text nach der Praeposition, sonst null. */
    private fun objectTypeOf(rest: String): Int? =
        OBJECT_WORDS.firstNotNullOfOrNull { (word, type) ->
            if (Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(rest)) type else null
        }
}
