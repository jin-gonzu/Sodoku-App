package de.example.sudoku.ui

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

/**
 * Globaler Cache für dekodierte/umgefärbte Sprites. Key ist (Drawable-Res, Farbe) –
 * genau die beiden Dinge, von denen das Ergebnis abhängt. Dadurch wird jedes Sprite
 * pro Farbkombination nur einmal dekodiert ( nicht pro Level-Start), und das Laden
 * kann auf einem Hintergrund-Dispatcher laufen, ohne den Main Thread zu blockieren.
 */
internal object SpriteCache {

    /**
     * Cache-Key: Drawable-Res plus Farbe (null = Original, ungefärbt). Eigener Key-Typ
     * statt Long-Bitmap-Verknüpfung: der frühere Sentinel -1L für „ungefärbt" fiel durch
     * die 32-Bit-Maske auf 0xFFFFFFFF und kollidierte mit einem Level, das ein Objekt
     * explizit mit reinem Weiß färbt (Issue #55) – je nach Aufrufreihenfolge bekam
     * eines von beiden das falsche Sprite.
     */
    private data class CacheKey(val resId: Int, val color: Long?)

    private val cache = ConcurrentHashMap<CacheKey, ImageBitmap>()

    /**
     * Dekodiert [resId] und färbt es mit [color] (null = Originalfarbe), Ergebnis im Cache.
     * Thread-sicher; der Aufrufer bestimmt den Dispatcher (z. B. Dispatchers.Default).
     */
    fun load(context: Context, resId: Int, color: Long?): ImageBitmap {
        val k = CacheKey(resId, color)
        cache[k]?.let { return it }
        val bmp = BitmapFactory.decodeResource(context.resources, resId)
        val result = (if (color != null) recolorSprite(bmp, color) else bmp).asImageBitmap()
        return cache.putIfAbsent(k, result) ?: result
    }
}
