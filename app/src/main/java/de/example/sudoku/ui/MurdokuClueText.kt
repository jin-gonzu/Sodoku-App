package de.example.sudoku.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R
import de.example.sudoku.logic.murdoku.clues.ClueDisplay
import de.example.sudoku.logic.murdoku.clues.ClueResArg
import de.example.sudoku.logic.murdoku.clues.CluePredicates
import de.example.sudoku.logic.murdoku.clues.ClueTextContext
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuObject

/**
 * Löst einen Clue in seinen Anzeigetext auf (Buchstaben statt Personen-IDs).
 *
 * Issue #58: Es gibt KEINE eigene Clue-Typ-Logik mehr in der Anzeige – Text und
 * Prüfsemantik stammen aus demselben Prädikat ([CluePredicates.of]). Diese Datei
 * rendert nur noch die vom Prädikat gewählte Vorlage mit den String-Ressourcen.
 */
@Composable
internal fun MurdokuClue.asText(
    size: Int,
    victimPerson: Int,
    objects: List<Int>,
    regionLabels: List<String>,
    width: Int = size
): String {
    // Objektnamen vorab auflösen (stringResource nur im Composable-Kontext)
    val objectNames = MurdokuObject.entries.map { stringResource(it.labelRes) }
    val ctx = object : ClueTextContext {
        override val size = size
        override val width = width
        override val victimPerson = victimPerson
        override val objects = objects
        override fun objectNameOf(type: Int): String =
            if (type in 1..MurdokuObject.entries.size) objectNames[type - 1] else "?"
        override fun areaNameOf(region: Int): String = regionLabels.getOrElse(region) { "?" }
    }
    return resolve(CluePredicates.of(type).display(this, ctx))
}

/**
 * Nicht-Composable-Variante von [asText] (z. B. Dev-Dump im Coroutine-Kontext):
 * Ressourcen über [strings] auflösen statt über stringResource.
 */
internal fun MurdokuClue.asTextWith(
    strings: (res: Int, args: Array<out Any>) -> String,
    size: Int,
    victimPerson: Int,
    objects: List<Int>,
    regionLabels: List<String>,
    width: Int = size
): String {
    val objectNames = MurdokuObject.entries.map { strings(it.labelRes, emptyArray()) }
    val ctx = object : ClueTextContext {
        override val size = size
        override val width = width
        override val victimPerson = victimPerson
        override val objects = objects
        override fun objectNameOf(type: Int): String =
            if (type in 1..MurdokuObject.entries.size) objectNames[type - 1] else "?"
        override fun areaNameOf(region: Int): String = regionLabels.getOrElse(region) { "?" }
    }
    return resolveWith(strings, CluePredicates.of(type).display(this, ctx))
}

/** Löst eine Prädikat-Anzeige zu Text: Vorlage, Rohtext oder Disjunktion. */
@Composable
private fun resolveArg(a: Any): Any = when (a) {
    is ClueResArg -> stringResource(a.res, *a.args.map { resolveArg(it) }.toTypedArray())
    else -> a
}

@Composable
private fun resolve(display: ClueDisplay): String {
    display.raw?.let { return it }
    if (display.alternatives.isNotEmpty()) {
        val parts = ArrayList<String>(display.alternatives.size)
        for (alt in display.alternatives) parts.add(resolve(alt))
        val joiner =
            if (display.alternativesJoinerRes != 0) stringResource(display.alternativesJoinerRes) else " oder "
        val joined = parts.joinToString(joiner)
        if (display.alternativesPrefixRes != 0) {
            val leading = display.args.map { resolveArg(it) }
            return stringResource(display.alternativesPrefixRes, *leading.plus(joined).toTypedArray())
        }
        return joined
    }
    val args = display.args.map { resolveArg(it) }
    return stringResource(display.templateRes, *args.toTypedArray())
}

/** Nicht-Composable-Pendants zu [resolveArg]/[resolve] (Ressourcen über [strings]). */
private fun resolveArgWith(strings: (Int, Array<out Any>) -> String, a: Any): Any = when (a) {
    is ClueResArg -> strings(a.res, a.args.map { resolveArgWith(strings, it) }.toTypedArray())
    else -> a
}

private fun resolveWith(strings: (Int, Array<out Any>) -> String, display: ClueDisplay): String {
    display.raw?.let { return it }
    if (display.alternatives.isNotEmpty()) {
        val parts = ArrayList<String>(display.alternatives.size)
        for (alt in display.alternatives) parts.add(resolveWith(strings, alt))
        val joiner =
            if (display.alternativesJoinerRes != 0) strings(display.alternativesJoinerRes, emptyArray()) else " oder "
        val joined = parts.joinToString(joiner)
        if (display.alternativesPrefixRes != 0) {
            val leading = display.args.map { resolveArgWith(strings, it) }
            return strings(display.alternativesPrefixRes, leading.plus(joined).toTypedArray())
        }
        return joined
    }
    val args = display.args.map { resolveArgWith(strings, it) }
    return strings(display.templateRes, args.toTypedArray())
}
