package de.example.sudoku.logic.murdoku

import java.net.URLDecoder

/**
 * Deep-Link-Ziel (Referenz App.tsx initialScreen, Web-Konzept URL-Hash):
 * Ein Link öffnet direkt einen Ziel-Screen statt des Home-Screens.
 *
 * Lokale Android-Adaption: `murdoku://game/<levelId>` als Intent-URI (Manifest
 * intent-filter), zusätzlich werden die Web-Hash-Formate `#game=<id>` /
 * `#tutorial` / `#generate` / `#editor` aus der Referenz akzeptiert.
 */

/** URI-Schema der Deep-Links (Manifest: `<data android:scheme="murdoku" />`). */
const val MURDOKU_DEEP_LINK_SCHEME = "murdoku"

sealed interface MurdokuDeepLink {
    /** `murdoku://game/<levelId>` – Level direkt öffnen (levelId wie [BundledMurdokuLevel.levelId]). */
    data class Game(val levelId: String) : MurdokuDeepLink

    /** `murdoku://tutorial` – Tutorial starten (Phase 1). */
    data object Tutorial : MurdokuDeepLink

    /** `murdoku://generate` – Generierungs-Dialog öffnen. */
    data object Generate : MurdokuDeepLink

    /** `murdoku://editor` – Level-Editor öffnen. */
    data object Editor : MurdokuDeepLink
}

object MurdokuDeepLinks {

    /**
     * Parst eine Deep-Link-Zeichenkette; null = kein (bekannter) Deep-Link.
     * Level-IDs sind URL-kodiert (z. B. „bundled%3ADer+erste+Fall“).
     */
    fun parse(raw: String?): MurdokuDeepLink? {
        if (raw.isNullOrBlank()) return null
        val s = raw.trim()
        // Android-Intent-URI: murdoku://<host>/<pfad>
        if (s.startsWith("$MURDOKU_DEEP_LINK_SCHEME://")) {
            val rest = s.removePrefix("$MURDOKU_DEEP_LINK_SCHEME://")
            val host = rest.substringBefore('/').lowercase()
            val path = rest.substringAfter('/', "").substringBefore('?')
            return when (host) {
                "game" -> path.takeIf { it.isNotBlank() }?.let { MurdokuDeepLink.Game(decode(it)) }
                "tutorial" -> MurdokuDeepLink.Tutorial
                "generate" -> MurdokuDeepLink.Generate
                "editor" -> MurdokuDeepLink.Editor
                else -> null
            }
        }
        // Web-Hash (Referenz App.tsx: /[#&]game=([^&]+)/, hash.includes(...))
        if (s.startsWith("#")) {
            val hash = s.removePrefix("#")
            Regex("[#&]?game=([^&]+)").find(hash)?.let { m ->
                return MurdokuDeepLink.Game(decode(m.groupValues[1]))
            }
            return when {
                hash.contains("tutorial") -> MurdokuDeepLink.Tutorial
                hash.contains("generate") -> MurdokuDeepLink.Generate
                hash.contains("editor") -> MurdokuDeepLink.Editor
                else -> null
            }
        }
        return null
    }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
