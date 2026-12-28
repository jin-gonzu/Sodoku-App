# Sudoku (Android / Kotlin)

Native Android Sudoku app built with Kotlin, Jetpack Compose and Preferences DataStore.

## Requirements
- Android Studio (current stable)
- JDK 17 (Android Studio bundled JDK is suitable)
- Android SDK Platform 35
- Kotlin ≥ 1.9 (uses `data object`, `Enum.entries`)
- Internet is needed for the first Gradle dependency download and for the optional update check (release builds only). The game itself runs fully offline.

## Open and build
1. `git clone https://github.com/jin-gonzu/Sodoku-App.git`
2. Open the cloned project folder in Android Studio.
3. Let Gradle sync finish and accept SDK installation prompts if shown.
4. Connect an Android phone with USB debugging enabled, or start an emulator.
5. Choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. The debug APK is normally at `app/build/outputs/apk/debug/app-debug.apk`.

## Install
- On a connected device: press Run in Android Studio.
- Or copy `app-debug.apk` to the phone and open it. Allow installation from that source if Android asks.

## Features
- Randomized Sudoku puzzles with unique-solution checking
- **Classic and Killer Sudoku modes** (Killer cages with sum constraints)
- Easy / Medium / Hard difficulty levels
- Number entry, erase, selected row/column/box highlighting
- Hint button, elapsed timer, mistake counter
- Local game persistence via Preferences DataStore and kotlinx-serialization
- Statistics tracking: completed games, started games, best time, and current game errors

## Accessibility
- **TalkBack is not supported.** The app is not designed for use with TalkBack.

## Project structure
- Package namespace: `de.example.sudoku`
- Game logic in `logic/SudokuGenerator.kt` (includes Killer Sudoku cage generation with configurable `KILLER_ATTEMPTS`, `KILLER_GOOD_ENOUGH`, `NODE_LIMIT` and `randomCageSize()`)
- UI built with Jetpack Compose

## Dependencies
Key libraries used:
- `kotlinx-serialization-json` for game state serialization
- `androidx.datastore:datastore-preferences` for local persistence
- Jetpack Compose, Lifecycle ViewModel Compose (≥ 2.8), Activity Compose

## Notes
- Current version: **0.5** (see `VERSION` file)
- The generator checks that a puzzle has exactly one solution. Puzzle generation can take longer on some devices, especially for Killer Sudoku variants.
- Legacy save data (`game_json`) from older versions is incompatible and will be ignored, starting a new game instead. Old statistics keys (`completed`, `played`, `best`) are not migrated.
- The app requests `INTERNET` and `ACCESS_NETWORK_STATE` solely for the optional update check in release builds (see `update/UpdateManager.kt`). All game data is stored locally; no network is required to play.
- See `BUILD_HINWEISE.md` for detailed German build instructions and integration notes.