package de.example.sudoku.model

import de.example.sudoku.logic.UnitType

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
    data object AutoNotesFilled : GameMessage
    data object UndoDone : GameMessage
    data object NothingToUndo : GameMessage
    data object Good : GameMessage
    data object Solved : GameMessage
    data object AlreadySolved : GameMessage
    data object NoEmptyCell : GameMessage

    data object Conflict : GameMessage { override val isError: Boolean = true }
    data object WrongNumber : GameMessage { override val isError: Boolean = true }

    // Smart Hints Meldungen
    data class HintMistakeStage1(val row: Int, val col: Int) : GameMessage { override val isError: Boolean = true }
    data class HintMistakeStage2(val row: Int, val col: Int, val wrongValue: Int, val correctValue: Int) : GameMessage { override val isError: Boolean = true }

    data class HintNakedSingleStage1(val row: Int, val col: Int) : GameMessage
    data class HintNakedSingleStage2(val row: Int, val col: Int, val number: Int) : GameMessage

    data class HintHiddenSingleStage1(val unitType: UnitType, val unitIndex: Int) : GameMessage
    data class HintHiddenSingleStage2(val unitType: UnitType, val unitIndex: Int, val row: Int, val col: Int, val number: Int) : GameMessage

    data class HintNakedPairStage1(val unitType: UnitType, val unitIndex: Int) : GameMessage
    data class HintNakedPairStage2(val unitType: UnitType, val unitIndex: Int, val numbers: String) : GameMessage

    data class HintPointingPairStage1(val boxIndex: Int, val lineType: UnitType, val lineIndex: Int) : GameMessage
    data class HintPointingPairStage2(val number: Int, val boxIndex: Int, val lineType: UnitType, val lineIndex: Int) : GameMessage

    data class HintHiddenPairStage1(val unitType: UnitType, val unitIndex: Int) : GameMessage
    data class HintHiddenPairStage2(val unitType: UnitType, val unitIndex: Int, val numbers: String) : GameMessage

    data class HintNakedTripleStage1(val unitType: UnitType, val unitIndex: Int) : GameMessage
    data class HintNakedTripleStage2(val unitType: UnitType, val unitIndex: Int, val numbers: String) : GameMessage

    data class HintXWingStage1(val number: Int) : GameMessage
    data class HintXWingStage2(val number: Int, val lineType: UnitType, val line1: Int, val line2: Int) : GameMessage

    data class HintRevealStage1(val row: Int, val col: Int) : GameMessage
    data class HintRevealStage2(val row: Int, val col: Int, val number: Int) : GameMessage

    data class HintExecuted(val number: Int, val row: Int, val col: Int) : GameMessage
    data object HintNotesCleaned : GameMessage

    // Stufe 0: Sichtbare Notizen mit Engine-Wahrheit abgleichen (manueller Modus)
    data class HintNotesIncomplete(val cellCount: Int) : GameMessage
    data object HintNotesSynced : GameMessage
}
