package org.safaltakiudaan.udaan

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class UdaanApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        Lang.hindi = AppPrefs(this).appLanguage == "hi"
        AppCompatDelegate.setDefaultNightMode(
            if (AppPrefs(this).darkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }
}
