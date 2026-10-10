package de.example.sudoku.model

/**
 * Meldungen werden als Typ gehalten und erst in der UI per stringResource aufgelöst.
 * So bleiben Texte in strings.xml (übersetzbar) und die Farbe hängt nicht an einem Textvergleich.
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
    data object UndoDone : GameMessage
    data object NothingToUndo : GameMessage
    data object Good : GameMessage
    data object Solved : GameMessage
    data object AlreadySolved : GameMessage
    data object NoEmptyCell : GameMessage

    data object Conflict : GameMessage { override val isError: Boolean = true }
    data object WrongNumber : GameMessage { override val isError: Boolean = true }

    data class HintMistake(val row: Int, val col: Int) : GameMessage { override val isError: Boolean = true }
    data class HintNaked(val row: Int, val col: Int, val number: Int) : GameMessage
    data class HintHidden(val number: Int) : GameMessage
    data object HintReveal : GameMessage
}
