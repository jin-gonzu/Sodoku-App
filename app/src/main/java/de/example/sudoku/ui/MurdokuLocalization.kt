package de.example.sudoku.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import de.example.sudoku.R

/**
 * Lokalisierung der Theme-Freitexte (WP37, D3).
 *
 * Die Clue-Anzeige selbst ist ressourcenbasiert (ClueDisplay.templateRes +
 * values-en) – die Referenz rendert Clues aus sprachneutralen Erklärungen.
 * Nicht aber die Freitext-Raumnamen generierter Level (MurdokuThemes, im
 * Level-JSON persistiert) und die Theme-Titel: Sie sind Deutsch als
 * CANONICAL KEY gespeichert und werden hier zur Anzeige über Ressourcen
 * aufgelöst. Alte Spielstände bleiben dadurch lesbar: Unbekannte Namen
 * (z. B. murdoku.com-Originale) fallen unverändert auf den Freitext zurück.
 */

/** String-Ressource des Theme-Anzeigenamens; null = unbekannt (Fallback displayName). */
@StringRes
fun themeTitleRes(id: String): Int? = when (id) {
    "wohnung" -> R.string.murdoku_theme_title_wohnung
    "tatort" -> R.string.murdoku_theme_title_tatort
    "autowerkstatt" -> R.string.murdoku_theme_title_autowerkstatt
    "spielabend" -> R.string.murdoku_theme_title_spielabend
    "büro" -> R.string.murdoku_theme_title_büro
    "villa" -> R.string.murdoku_theme_title_villa
    "hotel" -> R.string.murdoku_theme_title_hotel
    "schule" -> R.string.murdoku_theme_title_schule
    "krankenhaus" -> R.string.murdoku_theme_title_krankenhaus
    "museum" -> R.string.murdoku_theme_title_museum
    "restaurant" -> R.string.murdoku_theme_title_restaurant
    "bauernhof" -> R.string.murdoku_theme_title_bauernhof
    "supermarkt" -> R.string.murdoku_theme_title_supermarkt
    "polizei" -> R.string.murdoku_theme_title_polizei
    "camping" -> R.string.murdoku_theme_title_camping
    "burg" -> R.string.murdoku_theme_title_burg
    "schwimmbad" -> R.string.murdoku_theme_title_schwimmbad
    else -> null
}

/** Lokalisierter Theme-Anzeigename, Fallback: der Freitext aus MurdokuThemes. */
@Composable
fun themeTitle(themeId: String, fallback: String): String =
    themeTitleRes(themeId)?.let { stringResource(it) } ?: fallback

/**
 * Löst Theme-Raumnamen (deutscher Freitext-Key) über die Ressourcen-Arrays
 * murdoku_theme_room_keys/-labels auf. Nicht in keys enthaltene Namen
 * bleiben unverändert.
 */
fun localizeThemeRoomNames(
    roomNames: List<String>,
    keys: Array<String>,
    labels: Array<String>
): List<String> = roomNames.map { name ->
    val idx = keys.indexOf(name)
    if (idx in labels.indices) labels[idx] else name
}

/** Automatisch vergebener Editor-Raumname „Raum N“ (EditorModel-Default). */
private val EDITOR_ROOM_FALLBACK = Regex("^Raum (\\d+)$")

/** Titel generierter Level aus dem Generator (MurdokuGenerator), sprachneutral als Key. */
private val GENERATED_TITLE = Regex("^Generiert (-?\\d+)$")

/** Liefert den Seed aus „Generiert N“ ohne numerische Konvertierung. */
internal fun generatedTitleSeed(title: String): String? =
    GENERATED_TITLE.matchEntire(title)?.groupValues?.get(1)

/** Lokalisierter Level-Titel: „Generiert N“ → murdoku_generated_title, sonst unverändert. */
@Composable
fun localizedLevelTitle(title: String): String {
    val seed = generatedTitleSeed(title)
    return if (seed != null) {
        stringResource(R.string.murdoku_generated_title, seed)
    } else title
}

/** Lokalisiert den Einzelnamen eines Raums: Fallback „Raum N“ → murdoku_editor_room_fallback. */
@Composable
fun localizedRoomName(name: String): String {
    val match = EDITOR_ROOM_FALLBACK.matchEntire(name)
    return if (match != null) {
        stringResource(R.string.murdoku_editor_room_fallback, match.groupValues[1].toInt())
    } else name
}

/**
 * Raumnamen im Editor lokalisiert: Theme-Keys über die Label-Arrays,
 * der Fallback „Raum N“ über murdoku_editor_room_fallback, eigener
 * Freitext (vom Nutzer getippt) bleibt unverändert.
 */
@Composable
fun localizedEditorRoomNames(roomNames: List<String>): List<String> {
    if (roomNames.isEmpty()) return roomNames
    val keys = stringArrayResource(R.array.murdoku_theme_room_keys)
    val labels = stringArrayResource(R.array.murdoku_theme_room_labels)
    return roomNames.map { name ->
        val idx = keys.indexOf(name)
        if (idx in labels.indices) labels[idx] else localizedRoomName(name)
    }
}
