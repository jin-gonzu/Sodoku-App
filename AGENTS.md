# AGENTS.md – Sudoku (Android / Kotlin)

Native Android-Sudoku-App in Kotlin mit Jetpack Compose und Preferences DataStore.
Package/Namespace: `de.example.sudoku`.

## Build & Test
- Debug-APK: `./gradlew assembleDebug`
- Unit-Tests: `./gradlew testDebugUnitTest`
- Einzelne Testklasse statt kompletter Suite: siehe Check-Tabelle
- APK liegt unter `app/build/outputs/apk/debug/app-debug.apk`
- Gradle Wrapper (`gradlew`) ist eingecheckt – immer `./gradlew` verwenden, kein systemweites Gradle.

## Anforderungen
- JDK 17, Android SDK Platform 35, `minSdk = 26`
- Kotlin ≥ 1.9 (wegen `data object`, `Enum.entries`), `kotlin.code.style=official`

## Projektstruktur
- `app/src/main/java/de/example/sudoku/logic/` – reine Spiellogik (Generator, Solver, HintEngine, RuleChecker)
- `app/src/main/java/de/example/sudoku/ui/` – Compose-UI (Board, NumberPad, Dialogs, Screens)
- `app/src/main/java/de/example/sudoku/data/` – Persistenz (GameRepository, DataStore)
- `app/src/main/java/de/example/sudoku/model/` – Datenmodelle
- Tests liegen in `app/src/test/java/de/example/sudoku/...`

## Checks für Worker

Wähle anhand des Pfads der geänderten Datei die Zeile, führe den
kleinsten ausreichenden Check aus:

| Art der Änderung | Befehl |
|------------------|--------|
| Änderung nur in `logic/` oder `model/` | `./gradlew compileDebugKotlin` |
| Änderung in `logic/` mit bestehendem Test | `./gradlew testDebugUnitTest --tests "<Testklasse>"` |
| Änderung in `ui/`, `data/` (Layout, Screens, DataStore) | `./gradlew compileDebugKotlin` |
| UI-Verhalten (sichtbar/interaktiv) | Build-Check genügt nicht: Punkt als "Review durch Nutzer" markieren (Screenshot-Workflow) |
| Ressourcen, Manifest, Gradle-Dateien, Änderungen über mehr als 3 Dateien | `./gradlew assembleDebug` |

Regeln:
- Kleinster Check, der die Änderung abdeckt; nie blind der Vollbuild
  für eine Zeilenänderung.
- Bei rotem Check: Fehlermeldung lesen, Ursache einmal beheben,
  erneut prüfen. Nach dem zweiten Fehlschlag abbrechen und berichten.

## Konventionen
- Commit-Messages auf Deutsch, prägnant (z. B. "Fix: …", "HintEngine: …").
- `local.properties` (SDK-Pfad) niemals committen – ist per `.gitignore` ausgeschlossen.
- Logikänderungen sollen durch Tests in `app/src/test` abgesichert werden.
- Für die Bewertung und Abarbeitung offener Punkte: Skills
  `/todo-bewertung` und `/worker-abarbeitung` nutzen.