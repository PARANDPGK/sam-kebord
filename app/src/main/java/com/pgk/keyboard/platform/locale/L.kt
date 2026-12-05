package com.pgk.keyboard.platform.locale

import android.content.Context

/** UI strings in the two product languages, following the system locale. */
object L {
    var fa = false
        private set

    fun init(context: Context) {
        fa = context.resources.configuration.locales[0].language == "fa"
    }

    fun t(en: String, persian: String): String = if (fa) persian else en
}
