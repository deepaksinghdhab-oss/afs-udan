package org.safaltakiudaan.udaan

import java.util.Locale

/** App interface language. Changed from Settings; screens rebuild when it changes. */
object Lang {
    @Volatile
    var hindi = false
}

fun tr(en: String, hi: String): String = if (Lang.hindi) hi else en

/** Picks a reading voice from the text itself: Devanagari-heavy text is Hindi, everything else English. */
fun detectLocale(text: String): Locale {
    var devanagari = 0
    var latin = 0
    for (ch in text) {
        when {
            ch in '\u0900'..'\u097F' -> devanagari++
            ch in 'a'..'z' || ch in 'A'..'Z' -> latin++
        }
    }
    return if (devanagari > 0 && devanagari >= latin) Locale("hi", "IN") else Locale.US
}
