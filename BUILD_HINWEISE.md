# Build-Hinweise

Voraussetzungen: Kotlin ≥ 1.9 (wegen `data object`, `Enum.entries`), Package/Namespace `de.example.sudoku`.

## Dateien
Kopiere `app/src/main/java/...` und `app/src/main/res/values/strings_game.xml` in dein Projekt und
ersetze die bisherige `MainActivity.kt`. Die alte Einzeldatei kann gelöscht werden.

## Gradle

Plugin (Modul `app/build.gradle.kts`, Version = deine Kotlin-Version):

```kotlin
plugins {
    id("org.jetbrains.kotlin.plugin.serialization") version "<deine Kotlin-Version>"
}
```

Abhängigkeiten (Versionen sind Beispiele, neuere gehen auch; `lifecycle` mindestens 2.8):

```kotlin
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}
```

## Hinweise
- Der alte Spielstand (`game_json`) ist inkompatibel und wird ignoriert; es startet ein neues Spiel.
  Die alten Statistik-Schlüssel (`completed`, `played`, `best`) werden nicht migriert.
- Stellschrauben für den Killer-Generator: `KILLER_ATTEMPTS`, `KILLER_GOOD_ENOUGH`, `NODE_LIMIT`
  und `randomCageSize()` in `logic/SudokuGenerator.kt`.
