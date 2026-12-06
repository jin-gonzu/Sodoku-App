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
    private fun fileFor(context: Context, level: GeneratedMurdokuLevel): File =
        File(dir(context), "gen-${level.seed}-${level.size}x${level.size}.json")

    /** Speichert [level] als JSON; vorhandene Datei mit gleichem Seed wird überschrieben. */
    fun save(context: Context, level: GeneratedMurdokuLevel) {
        runCatching {
            fileFor(context, level).writeText(json.encodeToString(GeneratedMurdokuLevel.serializer(), level))
        }
    }

    /** Lädt alle gespeicherten generierten Level (ungültige Dateien werden übersprungen). */
    fun loadAll(context: Context): List<GeneratedMurdokuLevel> {
        val files = dir(context).listFiles()?.filter { it.extension == "json" } ?: return emptyList()
        return files.mapNotNull { f ->
            runCatching { json.decodeFromString<GeneratedMurdokuLevel>(f.readText()) }.getOrNull()
        }.sortedByDescending { it.seed }
    }
}
