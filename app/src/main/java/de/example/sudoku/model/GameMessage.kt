package de.example.sudoku.model

/**
 * Meldungen werden als Typ gehalten und erst in der UI aufgelöst.
 *
 * Hinweis-Texte der vier Stufen sind vollständig im HintPresenter erzeugt
 * (strukturierte Beweisführung, keine UI-Abhängigkeit) und werden als
 * [HintLevel]-Text durchgereicht.
 */
sealed interface GameMessage {
    val isError: Boolean get() = false

    data object Select : GameMessage
    data object Generating : GameMessage
    data class NewGame(val difficulty: Difficulty) : GameMessage
    data object NewKiller : GameMessage
    data object Resumed : GameMessage
    data object NoteAdded : GameMessage
    data object NoteRemoved : GameMessage
    data object NotesCleared : GameMessage
    data object AutoNotesFilled : GameMessage
    data object UndoDone : GameMessage
    data object NothingToUndo : GameMessage
    data object Good : GameMessage
    data object Solved : GameMessage
    data object AlreadySolved : GameMessage
    data object NoEmptyCell : GameMessage

    data object Conflict : GameMessage { override val isError: Boolean = true }
    data object WrongNumber : GameMessage { override val isError: Boolean = true }

    /** Text einer der vier Hinweisstufen (vom HintPresenter erzeugt). */
    data class HintLevel(val text: String, override val isError: Boolean = false) : GameMessage

    /** Kein unterstützter logischer Schritt gefunden (kein Verraten aus der Lösung). */
    data object HintNoStepFound : GameMessage

    /** Keine sichtbaren Notizen vorhanden – konzeptionell stehen Notizen vor dem Hinweis. */
    data object HintNoNotes : GameMessage

    /** Brett ist widersprüchlich – zuerst den Regelverstoß beheben. */
    data object HintContradictory : GameMessage { override val isError: Boolean = true }

    data class HintExecuted(val number: Int, val row: Int, val col: Int) : GameMessage
    data object HintNotesCleaned : GameMessage
}
