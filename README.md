# Sudoku (Android / Kotlin)

Native Android Sudoku app built with Kotlin, Jetpack Compose and Preferences DataStore.

## Requirements
- Android Studio (current stable)
- JDK 17 (Android Studio bundled JDK is suitable)
- Android SDK Platform 35
- Internet only for the first Gradle dependency download; the app itself has no network permission and runs offline.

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

## Features in this starter version
- Randomized Sudoku puzzles with unique-solution checking
- Easy / Medium / Hard
- Number entry, erase, selected row/column/box highlighting
- Hint button, elapsed timer, mistake counter
- Local game persistence and basic statistics

## Notes
- The app is a starter implementation and has not been built or tested on a device in this environment.
- The generator checks that a puzzle has exactly one solution. Puzzle generation can take longer on some devices.
- The current stats track completed and started games, best time, and current game errors. More advanced history and candidate notes can be added later.
