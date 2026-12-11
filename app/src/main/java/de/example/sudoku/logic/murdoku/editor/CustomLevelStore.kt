package de.example.sudoku.logic.murdoku.editor

import android.content.Context
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Speicher für eigene (im Editor erstellte) Level: JSON-Dateien im app-internen
 * Speicher (filesDir/levels/custom), analog [de.example.sudoku.logic.murdoku.generator.GeneratedLevelStore].
 * Format = der komplette Editor-Zustand ([EditorState]) – damit lässt sich ein
 * eigenes Level verlustfrei wieder in den Editor laden, exportieren und importieren.
 */
@Serializable
data class CustomLevelJson(
    val schema: Int = SCHEMA,
    /** stabile ID des eigenen Levels (Slug des Namens); Level-ID im Spiel = „custom:<id>“. */
    val id: String,
    val title: String = "",
    val difficulty: String = "medium",
    val state: EditorState
) {
    fun toBundled(): BundledMurdokuLevel = toBundledLevel(state, "custom:$id", title, difficulty)

    companion object {
        const val SCHEMA = 1
    }
}

object CustomLevelStore {

    private const val DIR = "levels/custom"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private fun dir(context: Context): File = File(context.filesDir, DIR).apply { mkdirs() }

    /** Dateiname: custom-<id>.json (ID auf Dateisystem-sichere Zeichen eingrenzen). */
    private fun fileFor(dir: File, id: String): File =
        File(dir, "custom-${id.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json")

    /** Speichert [level]; vorhandene Datei mit gleicher ID wird überschrieben. */
    fun save(context: Context, level: CustomLevelJson) = saveTo(dir(context), level)

    /** Wie [save], aber mit explizitem Verzeichnis (testbar ohne Android). */
    fun saveTo(dir: File, level: CustomLevelJson) {
        runCatching {
            dir.mkdirs()
            fileFor(dir, level.id).writeText(json.encodeToString(CustomLevelJson.serializer(), level))
        }
    }

    /** Rohes JSON eines eigenen Levels (für Export/Fehlerbericht). */
    fun readJson(context: Context, id: String): String? = readJson(dir(context), id)

    /** Wie [readJson], aber mit explizitem Verzeichnis. */
    fun readJson(dir: File, id: String): String? {
        val f = fileFor(dir, id)
        return if (f.isFile) f.readText() else null
    }

    /** Löscht das Level mit [id]; true, wenn eine Datei entfernt wurde. */
    fun delete(context: Context, id: String): Boolean = delete(dir(context), id)

    /** Wie [delete], aber mit explizitem Verzeichnis. */
    fun delete(dir: File, id: String): Boolean = fileFor(dir, id).delete()

    /** Lädt alle eigenen Level (ungültige Dateien werden übersprungen), neueste ID zuerst. */
    fun loadAll(context: Context): List<CustomLevelJson> = loadAll(dir(context))

    /** Wie [loadAll], aber mit explizitem Verzeichnis. */
    fun loadAll(dir: File): List<CustomLevelJson> {
        val files = dir.listFiles()?.filter { it.extension == "json" } ?: return emptyList()
        return files.mapNotNull { f ->
            runCatching { json.decodeFromString<CustomLevelJson>(f.readText()) }.getOrNull()
        }.sortedBy { it.id }
    }

    /** Parst importiertes JSON (Export-Datei oder manuell geschrieben). Wirft bei Formatfehlern. */
    fun parse(text: String): CustomLevelJson = json.decodeFromString<CustomLevelJson>(text)
}
