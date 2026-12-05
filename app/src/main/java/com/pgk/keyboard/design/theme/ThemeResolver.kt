package com.pgk.keyboard.design.theme

import android.content.Context
import android.content.res.Configuration
import com.pgk.keyboard.settings.data.Prefs
import com.pgk.keyboard.settings.data.ThemeMode

object ThemeResolver {
    fun palette(context: Context, prefs: Prefs): Palette {
        val systemDark = context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val dark = when (prefs.theme) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        return Palette.of(dark, prefs.highContrast)
    }
}
