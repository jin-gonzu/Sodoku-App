-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontnote kotlinx.serialization.**

-keep,includedescriptorclasses class de.example.sudoku.**$$serializer { *; }
-keepclassmembers class de.example.sudoku.** { *** Companion; }
-keepclasseswithmembers class de.example.sudoku.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep @kotlinx.serialization.Serializable class ** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class ** { *; }

-keep class androidx.datastore.** { *; }
-keep class kotlinx.coroutines.** { *; }
