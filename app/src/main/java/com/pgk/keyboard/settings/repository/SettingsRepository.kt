package com.pgk.keyboard.settings.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pgk.keyboard.settings.data.Prefs
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private val Context.pgkStore by preferencesDataStore(name = "pgk_prefs")

/** Single source of truth for settings, shared by the IME and the settings screens. */
class SettingsRepository private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val listeners = LinkedHashSet<(Prefs) -> Unit>()

    var current = Prefs()
        private set

    init {
        scope.launch {
            context.pgkStore.data
                .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
                .collect { publish(decode(it)) }
        }
    }

    private fun decode(stored: Preferences): Prefs {
        val map = HashMap<String, String>()
        for (name in Prefs().toMap().keys) stored[stringPreferencesKey(name)]?.let { map[name] = it }
        return Prefs.fromMap(map)
    }

    private fun publish(next: Prefs) {
        if (next == current) return
        current = next
        listeners.toList().forEach { it(next) }
    }

    fun observe(listener: (Prefs) -> Unit) {
        listeners.add(listener)
        listener(current)
    }

    fun remove(listener: (Prefs) -> Unit) { listeners.remove(listener) }

    fun update(change: (Prefs) -> Prefs) {
        publish(change(current))
        scope.launch {
            context.pgkStore.edit { stored ->
                change(decode(stored)).toMap().forEach { (k, v) -> stored[stringPreferencesKey(k)] = v }
            }
        }
    }

    fun reset() {
        publish(Prefs())
        scope.launch { context.pgkStore.edit { it.clear() } }
    }

    companion object {
        @Volatile private var instance: SettingsRepository? = null
        fun get(context: Context): SettingsRepository = instance ?: synchronized(this) {
            instance ?: SettingsRepository(context.applicationContext).also { instance = it }
        }
    }
}
