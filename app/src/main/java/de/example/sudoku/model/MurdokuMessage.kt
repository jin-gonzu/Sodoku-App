package de.example.sudoku.model

sealed interface MurdokuMessage {

    val isError: Boolean get() = false

    data object Select : MurdokuMessage
    data object Generating : MurdokuMessage
    data class NewGame(val difficulty: Difficulty) : MurdokuMessage
    data class LevelLoaded(val title: String) : MurdokuMessage
    data class VictimSet(val person: Int) : MurdokuMessage
    data object Resumed : MurdokuMessage
    data class Placed(val person: Int) : MurdokuMessage
    data class Moved(val person: Int) : MurdokuMessage
    data object Removed : MurdokuMessage
    data class Marked(val person: Int) : MurdokuMessage
    data class Unmarked(val person: Int) : MurdokuMessage
    /** Zellbasiertes ✕ (Referenz crosses): das Feld ist für JEDERMAN ausgeschlossen. */
    data object Crossed : MurdokuMessage
    data object Uncrossed : MurdokuMessage
    /** Notiz: kleiner Buchstabe der Person auf einem Feld (kurzer Tap). */
    data class NoteSet(val person: Int) : MurdokuMessage
    data class NoteRemoved(val person: Int) : MurdokuMessage
    data object CheckOk : MurdokuMessage
    data object ResetDone : MurdokuMessage
    data object UndoDone : MurdokuMessage
    data object NothingToUndo : MurdokuMessage
    data object Solved : MurdokuMessage
    /** Referenz tool.hintNone: gerade kein Tipp verfügbar. */
    data object NoHint : MurdokuMessage

    /** Generierung fehlgeschlagen (Issue #36): alter Fall bleibt stehen, Nutzer kann es erneut versuchen. */
    data object GenerationFailed : MurdokuMessage { override val isError: Boolean = true }
    data object Conflict : MurdokuMessage { override val isError: Boolean = true }
    data object WrongPerson : MurdokuMessage { override val isError: Boolean = true }
    data object CheckConflict : MurdokuMessage { override val isError: Boolean = true }
    data class CheckClue(val person: Int) : MurdokuMessage { override val isError: Boolean = true }
    /** Alle verletzten Hinweise auf einmal (Prüf-Dialog listet jeden Verursacher). */
    data class CheckViolations(val persons: List<Int>) : MurdokuMessage { override val isError: Boolean = true }
}
