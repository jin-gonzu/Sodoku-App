# AGENTS.md – Sudoku (Android / Kotlin)

Native Android-Sudoku-App in Kotlin mit Jetpack Compose und Preferences DataStore.
Package/Namespace: `de.example.sudoku`.

## Build & Test
- Debug-APK: `./gradlew assembleDebug`
- Unit-Tests: `./gradlew testDebugUnitTest`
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

## Konventionen
- Commit-Messages auf Deutsch, prägnant (z. B. „Fix: …“, „HintEngine: …“).
- `local.properties` (SDK-Pfad) niemals committen – ist per `.gitignore` ausgeschlossen.
- Logikänderungen sollen durch Tests in `app/src/test` abgesichert werden.
- Änderungen am Online-Repo (github.com/jin-gonzu/Sodoku-App) nur auf `master` committen und pushen.
