package de.example.sudoku.logic.hint

import de.example.sudoku.logic.UnitType

/**
 * Hint Presenter: Übersetzt einen strukturierten logischen Schritt
 * ([SudokuHint]) in die vier didaktischen Hinweisstufen. Enthält keinerlei
 * eigene Sudoku-Logik: Alle Aussagen stammen ausschließlich aus den Feldern
 * des Hinweises. Deterministisch – identischer Schritt ergibt identische
 * Texte und Hervorhebungen.
 */
object HintPresenter {

    /** Baut die vollständige Präsentation (4 Stufen) zu einem Hinweis. */
    fun present(hint: SudokuHint): HintPresentation {
        val texts = textsFor(hint)
        val explanation = HintExplanation(
            orientation = texts[0],
            strategy = texts[1],
            reasoning = texts[2],
            solution = texts[3],
            steps = proofSteps(hint)
        )
        val explained = hint.withExplanation(explanation)
        return HintPresentation(
            hint = explained,
            levels = (1..4).map { level ->
                HintLevel(level, texts[level - 1], highlightFor(hint, level))
            }
        )
    }

    // ------------------------------------------------------------ Texterzeugung

    private fun textsFor(h: SudokuHint): List<String> = when (h.technique) {
        Technique.NAKED_SINGLE -> nakedSingle(h)
        Technique.HIDDEN_SINGLE -> hiddenSingle(h)
        Technique.NAKED_PAIR -> nakedPair(h)
        Technique.POINTING_PAIR_TRIPLE -> pointing(h)
        Technique.BOX_LINE_REDUCTION -> boxLine(h)
        Technique.HIDDEN_PAIR -> hiddenPair(h)
        Technique.NAKED_TRIPLE -> nakedTriple(h)
        Technique.X_WING -> xWing(h)
        Technique.NAKED_QUAD -> nakedSet(h, "Vierer", 4)
        Technique.HIDDEN_TRIPLE -> hiddenSet(h, "Drilling", 3)
        Technique.HIDDEN_QUAD -> hiddenSet(h, "Vierer", 4)
        Technique.SWORDFISH -> swordfish(h)
        Technique.XY_WING -> xyWing(h)
        Technique.MISTAKE -> mistake(h)
        Technique.WRONG_NOTE -> wrongNote(h)
        else -> generic(h)
    }

    private fun cellName(c: Cell): String = "R${c.row + 1}C${c.column + 1}"
    private fun cellNames(cells: List<Cell>): String = cells.joinToString(", ") { cellName(it) }
    private fun numberList(h: SudokuHint): String = h.numbers.sorted().joinToString(" und ")

    private fun nakedSingle(h: SudokuHint): List<String> {
        val c = h.placements.first().cell
        val d = h.placements.first().value
        return listOf(
            "Schau dir Feld ${cellName(c)} genauer an: Welche Ziffern kommen hier überhaupt noch infrage?",
            "Strategie „Nackter Einer“: In Feld ${cellName(c)} ist nur noch eine einzige Ziffer möglich. Zähle die Kandidaten zusammen.",
            "In Feld ${cellName(c)} ist jede andere Ziffer bereits durch Zeile, Spalte oder Block ausgeschlossen. Es bleibt genau eine Möglichkeit – und damit ist sie zwingend.",
            "In Feld ${cellName(c)} bleibt als einzige Möglichkeit die $d. Die $d gehört in dieses Feld."
        )
    }

    private fun hiddenSingle(h: SudokuHint): List<String> {
        val unit = h.unit!!.label
        val d = h.numbers.first()
        val target = h.placements.first().cell
        return listOf(
            "Schau dir $unit genauer an: Eine Ziffer hat dort nur noch eine einzige mögliche Position.",
            "Strategie „Versteckter Einer“: In $unit kann eine bestimmte Ziffer nur noch an einer einzigen Stelle stehen.",
            "In $unit fehlt die $d. Prüfe alle freien Felder dieser Einheit: In jedem anderen Feld ist die $d durch Zeile, Spalte oder Block bereits ausgeschlossen. Übrig bleibt genau ein Feld.",
            "In $unit fehlt die $d; sie passt nur noch in Feld ${cellName(target)}. Daher gehört die $d in dieses Feld."
        )
    }

    private fun nakedPair(h: SudokuHint): List<String> {
        val unit = h.unit!!.label
        val nums = numberList(h)
        return listOf(
            "Schau dir $unit genauer an: Zwei Felder dort haben exakt dieselben zwei Kandidaten.",
            "Strategie „Nacktes Paar“: In $unit haben zwei Felder exakt die Kandidaten $nums. Diese beiden Ziffern müssen zwangsläufig in diesen beiden Feldern stehen.",
            "Da die Ziffern $nums die beiden Paarfelder in $unit vollständig belegen, können sie in keinem anderen Feld dieser Einheit mehr vorkommen. Die betroffenen Kandidaten werden deshalb gestrichen.",
            "Die Felder ${cellNames(h.patternCells)} bilden in $unit das nackte Paar $nums. Aus den übrigen Feldern (${cellNames(h.affectedCells)}) werden $nums als Kandidaten gestrichen."
        )
    }

    private fun pointing(h: SudokuHint): List<String> {
        val box = h.unit!!.label
        val line = h.extraUnit!!.label
        val d = h.numbers.first()
        return listOf(
            "Schau dir $box genauer an: Dort ist eine Ziffer auf eine einzige Zeile oder Spalte beschränkt.",
            "Strategie „Pointing Pair“: In $box kann die $d nur innerhalb von $line stehen.",
            "Alle Positionen der $d in $box liegen in $line. Egal, welches dieser Felder am Ende die $d aufnimmt – sie steht sicher in $line. Deshalb scheidet die $d überall sonst in $line außerhalb von $box aus.",
            "In $box steht die $d zwingend in $line (${cellNames(h.patternCells)}). Die $d wird aus den übrigen Feldern von $line gestrichen (${cellNames(h.affectedCells)})."
        )
    }

    private fun boxLine(h: SudokuHint): List<String> {
        val line = h.unit!!.label
        val box = h.extraUnit!!.label
        val d = h.numbers.first()
        return listOf(
            "Schau dir $line genauer an: Dort beschränkt sich eine Ziffer auf einen einzigen Block.",
            "Strategie „Box-Line-Reduction“: In $line kommt die $d nur innerhalb von $box vor.",
            "Alle Kandidaten für die $d in $line liegen in $box. Die $d dieser Zeile muss also innerhalb von $box stehen – in den übrigen Feldern von $box ist sie damit ausgeschlossen.",
            "In $line liegt die $d (${cellNames(h.patternCells)}) ausschließlich in $box. Die $d wird aus den übrigen Feldern von $box gestrichen (${cellNames(h.affectedCells)})."
        )
    }

    private fun hiddenPair(h: SudokuHint): List<String> {
        val unit = h.unit!!.label
        val nums = numberList(h)
        return listOf(
            "Schau dir $unit genauer an: Zwei Ziffern sind dort auf genau zwei Felder beschränkt.",
            "Strategie „Verstecktes Paar“: In $unit kommen die Ziffern $nums nur in zwei Feldern vor. Diese beiden Felder gehören den beiden Ziffern allein.",
            "Da $nums in $unit nur in ${cellNames(h.patternCells)} möglich sind, bleiben in diesen Feldern für andere Ziffern keine Plätze übrig – alle weiteren Kandidaten dort sind überflüssig.",
            "In $unit bilden die Ziffern $nums ein verstecktes Paar in ${cellNames(h.patternCells)}. Alle anderen Kandidaten in diesen Feldern werden gestrichen."
        )
    }

    private fun nakedTriple(h: SudokuHint): List<String> {
        val unit = h.unit!!.label
        val nums = h.numbers.sorted().joinToString(", ")
        return listOf(
            "Schau dir $unit genauer an: Drei Felder dort kommen zusammen nur für drei Ziffern infrage.",
            "Strategie „Nackter Drilling“: In $unit belegen drei Felder gemeinsam nur die Kandidaten $nums.",
            "Die drei Ziffern $nums müssen auf die drei Drilling-Felder in $unit verteilt werden. Für die übrigen Felder dieser Einheit sind sie damit blockiert.",
            "Die Felder ${cellNames(h.patternCells)} bilden in $unit den nackten Drilling $nums. Aus den übrigen Feldern (${cellNames(h.affectedCells)}) werden diese Kandidaten gestrichen."
        )
    }

    private fun xWing(h: SudokuHint): List<String> {
        val d = h.numbers.first()
        val baseWord = if (h.unit!!.type == UnitType.ROW) "Zeilen" else "Spalten"
        val crossWord = if (h.unit.type == UnitType.ROW) "Spalten" else "Zeilen"
        val lines = listOf(h.unit, h.extraUnit!!).joinToString(" und ") { it.label }
        return listOf(
            "Schau nach einem rechteckigen Muster: In zwei $baseWord hat eine Ziffer jeweils nur zwei mögliche Positionen.",
            "Strategie „X-Wing“: Die $d hat in $lines jeweils genau zwei Kandidatenpositionen – und diese liegen in denselben zwei $crossWord.",
            "Bildet die $d in $lines ein Rechteck, so steht sie in zwei der vier Eckfelder – jeweils einmal pro $baseWord und $crossWord. Deshalb scheidet die $d in allen übrigen Zellen dieser $crossWord aus.",
            "Die $d bildet einen X-Wing über ${cellNames(h.patternCells)} ($lines). Die $d wird aus den übrigen Feldern der betroffenen $crossWord gestrichen (${cellNames(h.affectedCells)})."
        )
    }

    private fun nakedSet(h: SudokuHint, word: String, n: Int): List<String> {
        val unit = h.unit!!.label
        val nums = h.numbers.sorted().joinToString(", ")
        return listOf(
            "Schau dir $unit genauer an: Vier Felder dort kommen zusammen nur für vier Ziffern infrage.",
            "Strategie „Nackter $word“: In $unit belegen $n Felder gemeinsam nur die Kandidaten $nums.",
            "Die Ziffern $nums müssen auf die Muster-Felder in $unit verteilt werden. Für die übrigen Felder dieser Einheit sind sie damit blockiert.",
            "Die Felder ${cellNames(h.patternCells)} bilden in $unit den nackten $word $nums. Aus den übrigen Feldern (${cellNames(h.affectedCells)}) werden diese Kandidaten gestrichen."
        )
    }

    private fun hiddenSet(h: SudokuHint, word: String, n: Int): List<String> {
        val unit = h.unit!!.label
        val nums = h.numbers.sorted().joinToString(", ")
        return listOf(
            "Schau dir $unit genauer an: $n Ziffern sind dort auf genau $n Felder beschränkt.",
            "Strategie „Versteckter $word“: In $unit kommen die Ziffern $nums nur in $n Feldern vor. Diese Felder gehören den Ziffern allein.",
            "Da $nums in $unit nur in ${cellNames(h.patternCells)} möglich sind, bleibt in diesen Feldern für andere Ziffern kein Platz – alle weiteren Kandidaten dort sind überflüssig.",
            "In $unit bilden die Ziffern $nums einen versteckten $word in ${cellNames(h.patternCells)}. Alle anderen Kandidaten in diesen Feldern werden gestrichen."
        )
    }

    private fun swordfish(h: SudokuHint): List<String> {
        val d = h.numbers.first()
        val baseWord = if (h.unit!!.type == UnitType.ROW) "Zeilen" else "Spalten"
        val crossWord = if (h.unit.type == UnitType.ROW) "Spalten" else "Zeilen"
        val lines = listOf(h.unit, h.extraUnit!!).joinToString(" und ") { it.label }
        return listOf(
            "Schau nach einem fischförmigen Muster über drei $baseWord: Eine Ziffer hat dort jeweils nur zwei oder drei mögliche Positionen.",
            "Strategie „Swordfish“: Die $d beschränkt sich in drei $baseWord (u. a. $lines) auf insgesamt nur drei $crossWord.",
            "Wie beim X-Wing gilt: Egal, wie die $d in den drei $baseWord verteilt wird – jede der drei $crossWord enthält genau einmal die $d. Deshalb scheidet die $d überall sonst in diesen $crossWord aus.",
            "Die $d bildet einen Swordfish über ${cellNames(h.patternCells)}. Die $d wird aus den übrigen Feldern der betroffenen $crossWord gestrichen (${cellNames(h.affectedCells)})."
        )
    }

    private fun xyWing(h: SudokuHint): List<String> {
        val z = h.numbers.first()
        val pivot = h.patternCells.first()
        return listOf(
            "Schau nach einer Konstellation aus drei zweikandidatigen Zellen, die sich wie eine Pinzette öffnen.",
            "Strategie „XY-Wing“: Drei Felder mit je zwei Kandidaten (Zelle ${cellName(pivot)} als Pivot) erzwingen gemeinsam eine Ziffer.",
            "Egal, welchen Wert der Pivot am Ende annimmt: Eine der beiden Pinzetten trägt sicher die $z. Jede Zelle, die beide Pinzetten sieht, kann die $z daher nicht enthalten.",
            "Der XY-Wing um Pivot ${cellName(pivot)} (${cellNames(h.patternCells)}) streicht die $z aus ${cellNames(h.affectedCells)}."
        )
    }

    private fun mistake(h: SudokuHint): List<String> {
        val target = h.affectedCells.firstOrNull()
        val name = target?.let { cellName(it) } ?: "dem markierten Bereich"
        return listOf(
            "Schau dir $name genauer an – hier liegt ein Regelverstoß vor.",
            "In $name verletzt eine eingetragene Ziffer eine Sudoku-Regel (doppelte Ziffer in Zeile, Spalte oder Block).",
            "Prüfe Zeile, Spalte und Block von $name: Eine Ziffer kommt dort bereits anderweitig vor. Die markierten Felder widersprechen sich.",
            "Entferne den fehlerhaften Eintrag in $name und prüfe die markierten Widerspruchsfelder."
        )
    }

    private fun wrongNote(h: SudokuHint): List<String> {
        val c = h.affectedCells.first()
        val d = h.numbers.first()
        val name = cellName(c)
        val box = c.row / 3 * 3 + c.column / 3 + 1
        return listOf(
            "Falsche Notiz im Feld $name: Die $d kann dort nicht stehen.",
            "Prüfe die Notiz in Feld $name: Die $d ist dort durch eine bereits gesetzte Ziffer ausgeschlossen.",
            "In Zeile ${c.row + 1}, Spalte ${c.column + 1} oder Block $box steht die $d bereits. Eine Notiz, die einer gesetzten Ziffer widerspricht, ist falsch – egal ob manuell eingetragen oder eine falsch gewordene Alt-Notiz.",
            "Die falsche Notiz $d wird aus Feld $name entfernt."
        )
    }

    private fun generic(h: SudokuHint): List<String> {
        val unit = h.unit?.label ?: "das Brett"
        return listOf(
            "Schau dir $unit genauer an.",
            "Hier führt die Strategie ${h.technique.name.lowercase().replace('_', ' ')} zum nächsten Schritt.",
            "Die hervorgehobenen Felder begründen den logischen Schluss.",
            "Vollständige Lösung dieses Schritts: ${h.placements.size} Platzierung(en), ${h.eliminations.size} Eliminierung(en) in ${h.affectedCells.size} Feld(ern)."
        )
    }

    // ------------------------------------------------------------ Beweisschritte

    private fun proofSteps(h: SudokuHint): List<HintStep> {
        val steps = mutableListOf<HintStep>()
        h.unit?.let {
            steps.add(HintStep("Ausgangssituation: ${it.label} untersuchen.", emptyList(), emptyList(), HintAction.HIGHLIGHT))
        }
        if (h.patternCells.isNotEmpty()) {
            steps.add(
                HintStep(
                    "Muster: ${cellNames(h.patternCells)} tragen die Ziffer(n) ${h.numbers.sorted().joinToString(", ")}.",
                    h.patternCells, h.numbers, HintAction.HIGHLIGHT
                )
            )
        }
        if (h.eliminations.isNotEmpty()) {
            steps.add(
                HintStep(
                    "Schlussfolgerung: ${h.eliminations.size} Kandidat(en) werden gestrichen.",
                    h.eliminations.map { it.cell }, h.numbers, HintAction.ELIMINATE
                )
            )
        }
        if (h.placements.isNotEmpty()) {
            steps.add(
                HintStep(
                    "Ergebnis: ${h.placements.joinToString { "${it.value} in ${cellName(it.cell)}" }}.",
                    h.placements.map { it.cell }, h.numbers, HintAction.PLACE
                )
            )
        }
        return steps
    }

    // ----------------------------------------------------------- Hervorhebungen

    private fun highlightFor(h: SudokuHint, level: Int): HintHighlight {
        val pattern = h.patternCells.map { it.index }.toSet()
        val affected = h.affectedCells.map { it.index }.toSet()
        val evidence = h.evidenceCells.map { it.index }.toSet()
        val targets = h.placements.map { it.cell.index }.toSet()
        val digits = if (level >= 2) h.numbers.toSet() else emptySet()
        val eliminations = if (level >= 4) {
            h.eliminations.groupBy({ it.cell.index }) { it.candidate }
                .mapValues { it.value.toSet() }
        } else {
            emptyMap()
        }
        return when (level) {
            // Stufe 1 – Orientierung: nur der relevante Bereich, keine Ziffer, keine Zelle als Lösung.
            1 -> HintHighlight(emptySet(), emptySet(), evidence, evidence, emptySet(), emptyMap())
            // Stufe 2 – Strategie: relevante Zahl + Kandidaten, noch keine vollständige Lösung.
            2 -> HintHighlight(targets, emptySet(), evidence, emptySet(), digits, emptyMap())
            // Stufe 3 – logischer Schluss: betroffene Zellen + Beweis.
            3 -> HintHighlight(targets, affected, pattern, evidence, digits, emptyMap())
            // Stufe 4 – vollständige Lösung inkl. Eliminierungen.
            else -> HintHighlight(targets, affected, pattern, emptySet(), digits, eliminations)
        }
    }
}
