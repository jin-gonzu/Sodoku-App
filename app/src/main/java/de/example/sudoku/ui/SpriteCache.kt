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

    private val cache = ConcurrentHashMap<Long, ImageBitmap>()

    private fun key(resId: Int, color: Long): Long =
        (resId.toLong() shl 32) or (color and 0xFFFFFFFFL)

    fun get(resId: Int, color: Long): ImageBitmap? = cache[key(resId, color)]

    /**
     * Dekodiert [resId] und färbt es mit [color] (null = Originalfarbe), Ergebnis im Cache.
     * Thread-sicher; der Aufrufer bestimmt den Dispatcher (z. B. Dispatchers.Default).
     */
    fun load(context: Context, resId: Int, color: Long?): ImageBitmap {
        val k = key(resId, color ?: -1L)
        cache[k]?.let { return it }
        val bmp = BitmapFactory.decodeResource(context.resources, resId)
        val result = (if (color != null) recolorSprite(bmp, color) else bmp).asImageBitmap()
        return cache.putIfAbsent(k, result) ?: result
    }
}
