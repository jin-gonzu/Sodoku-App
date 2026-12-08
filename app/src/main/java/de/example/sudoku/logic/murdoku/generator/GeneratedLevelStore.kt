package de.example.sudoku.logic.murdoku.generator

import android.content.Context
import java.io.File
import kotlinx.serialization.json.Json

/**
 * Speichert generierte Murdoku-Level als JSON im app-internen Speicher
 * (filesDir/levels/generated) und lädt sie von dort wieder. Damit können
 * einmal generierte Fälle erneut gespielt werden; die Dateien liegen im
 * selben JSON-Format vor, das auch in die Assets kopiert werden kann.
 */
object GeneratedLevelStore {

    private const val DIR = "levels/generated"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { mkdirs() }

    /** Dateiname für ein Level: gen-<seed>-<size>x<size>.json */
    private fun fileFor(dir: File, seed: Long, size: Int): File =
        File(dir, "gen-$seed-${size}x$size.json")

    /** Speichert [level] als JSON; vorhandene Datei mit gleichem Seed wird überschrieben. */
    fun save(context: Context, level: GeneratedMurdokuLevel) {
        saveTo(dir(context), level)
    }

    /** Wie [save], aber mit explizitem Verzeichnis (testbar ohne Android). */
    fun saveTo(dir: File, level: GeneratedMurdokuLevel) {
        runCatching {
            dir.mkdirs()
            fileFor(dir, level.seed, level.size)
                .writeText(json.encodeToString(GeneratedMurdokuLevel.serializer(), level))
        }
    }

    /**
     * Liest das gespeicherte JSON des Levels mit [seed] und [size] – exakt die Datei,
     * die beim Generieren geschrieben wurde (inkl. Seed, Lösung, Clues). null, wenn
     * keine Datei existiert. Für den Fehlerbericht-Export im Debug-Modus.
     */
    fun readJson(context: Context, seed: Long, size: Int): String? =
        readJson(dir(context), seed, size)

    /** Wie [readJson], aber mit explizitem Verzeichnis (testbar ohne Android). */
    fun readJson(dir: File, seed: Long, size: Int): String? {
        val file = fileFor(dir, seed, size)
        return if (file.isFile) file.readText() else null
    }

    /** Löscht das gespeicherte Level mit [seed] und [size]; true, wenn eine Datei entfernt wurde. */
    fun delete(context: Context, seed: Long, size: Int): Boolean = delete(dir(context), seed, size)

    /** Wie [delete], aber mit explizitem Verzeichnis (testbar ohne Android). */
    fun delete(dir: File, seed: Long, size: Int): Boolean =
        fileFor(dir, seed, size).delete()

    /** Lädt alle gespeicherten generierten Level (ungültige Dateien werden übersprungen). */
    fun loadAll(context: Context): List<GeneratedMurdokuLevel> = loadAll(dir(context))

    /** Wie [loadAll], aber mit explizitem Verzeichnis (testbar ohne Android). */
    fun loadAll(dir: File): List<GeneratedMurdokuLevel> {
        val files = dir.listFiles()?.filter { it.extension == "json" } ?: return emptyList()
        return files.mapNotNull { f ->
            runCatching { json.decodeFromString<GeneratedMurdokuLevel>(f.readText()) }.getOrNull()
        }.sortedByDescending { it.seed }
    }
}
