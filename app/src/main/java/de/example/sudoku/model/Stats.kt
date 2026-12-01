package de.example.sudoku.model

import kotlinx.serialization.Serializable

@Serializable
data class StatEntry(
    val played: Int = 0,
    val solved: Int = 0,
    val bestSeconds: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0
)

@Serializable
data class Stats(val entries: Map<String, StatEntry> = emptyMap()) {
    operator fun get(key: String): StatEntry = entries[key] ?: StatEntry()

    fun update(key: String, transform: (StatEntry) -> StatEntry): Stats =
        copy(entries = entries + (key to transform(get(key))))
}

/** Statistik wird pro Modus bzw. pro Schwierigkeit geführt. */
fun statKey(mode: GameMode, difficulty: Difficulty): String = when (mode) {
    GameMode.KILLER -> "KILLER"
    GameMode.MURDOKU -> "MURDOKU_${difficulty.name}"
    GameMode.NORMAL -> "NORMAL_${difficulty.name}"
}
