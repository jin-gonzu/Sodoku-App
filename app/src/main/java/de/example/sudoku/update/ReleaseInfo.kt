package de.example.sudoku.update

import org.json.JSONObject
import java.security.MessageDigest

/**
 * Metadaten eines GitHub-Releases, wie sie die CI in `version.json` ablegt.
 * Reine Daten-/Hilfsfunktionen – ohne Android-Abhängigkeiten, damit sie in Unit-Tests laufen.
 */
data class ReleaseInfo(
    val tag: String,
    val versionName: String,
    val versionCode: Long,
    val sha256: String,
    val apkName: String
) {
    companion object {
        const val REPO = "jin-gonzu/Sodoku-App"

        /** Statische URL – bewusst kein api.github.com-Call, damit kein Rate-Limit greift. */
        const val VERSION_JSON_URL =
            "https://github.com/$REPO/releases/latest/download/version.json"

        fun apkUrl(apkName: String) =
            "https://github.com/$REPO/releases/latest/download/$apkName"

        /** Parst den Inhalt von `version.json` (org.json). */
        fun parse(json: String): ReleaseInfo {
            val o = JSONObject(json)
            return ReleaseInfo(
                tag = o.getString("tag"),
                versionName = o.getString("versionName"),
                versionCode = o.getLong("versionCode"),
                sha256 = o.getString("sha256").lowercase(),
                apkName = o.getString("apk")
            )
        }

        /** true, wenn das Remote-Release einen höheren versionCode hat als der installierte Build. */
        fun isNewer(remoteVersionCode: Long, currentVersionCode: Long): Boolean =
            remoteVersionCode > currentVersionCode

        /** SHA256 als lowercase-Hex – so steht es auch in version.json. */
        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
