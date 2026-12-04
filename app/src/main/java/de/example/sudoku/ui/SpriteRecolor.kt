package de.example.sudoku.ui

/**
 * Färbt ein Objekt-Sprite um: Die Objektfarbe wird mit der Pixel-Luminanz skaliert –
 * Sprite-Weiß (242) ergibt exakt die volle Objektfarbe (deckend), dunklere Grautöne
 * ergeben dunklere Varianten derselben Farbe. Sehr dunkle Pixel (Luminanz < 60,
 * Outlines) und farbige Pixel bleiben original. Transparente Pixel (Alpha <= 40)
 * bleiben transparent – darunterliegende Ebenen (z. B. der Hintergrund
 * murdoku_obj_bed_background.png) scheinen durch.
 */
internal fun recolorSprite(
    src: android.graphics.Bitmap,
    color: Long,
): android.graphics.Bitmap {
    fun ch(c: Long, shift: Int) = ((c shr shift) and 0xFF).toInt()
    val cr = ch(color, 16); val cg = ch(color, 8); val cb = ch(color, 0)

    val w = src.width
    val h = src.height
    val px = IntArray(w * h)
    src.getPixels(px, 0, w, 0, 0, w, h)

    for (i in px.indices) {
        val p = px[i]
        val a = (p ushr 24) and 0xFF
        if (a <= 40) continue // transparent bleibt transparent
        val r = (p shr 16) and 0xFF
        val g = (p shr 8) and 0xFF
        val b = p and 0xFF
        val lum = (r + g + b) / 3
        if (maxOf(r, g, b) - minOf(r, g, b) >= 30) continue // farbig -> original
        if (lum < 60) continue // sehr dunkle Outlines bleiben original
        // Objektfarbe mit Luminanz skalieren: 242 (Sprite-Weiß) -> volle Farbe (deckend),
        // dunklere Grautöne -> dunklere Varianten derselben Farbe.
        val f = (lum / 242f).coerceAtMost(1f)
        px[i] = android.graphics.Color.argb(
            a,
            (cr * f).toInt(),
            (cg * f).toInt(),
            (cb * f).toInt()
        )
    }
    val result = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    result.setPixels(px, 0, w, 0, 0, w, h)
    return result
}
