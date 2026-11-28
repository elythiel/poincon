package xyz.martelle.poincon.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** The accent: null follows the system (Material You, from the wallpaper), else a fixed seed color. */
class AccentStore(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    val seed: Flow<Int?> = dataStore.data.map { it[SEED] }.distinctUntilChanged()

    suspend fun set(seed: Int?) {
        dataStore.edit { if (seed == null) it.remove(SEED) else it[SEED] = seed }
    }

    private companion object {
        val SEED = intPreferencesKey("accent_seed")
    }
}

/** The fixed accents offered next to the system one. */
enum class AccentPreset(val seed: Int) {
    /** From the SNCF mail's « Télécharger mon titre » button. */
    TerTeal(0xFF007E88.toInt()),
    Blue(0xFF3D63DD.toInt()),
    Violet(0xFF7B4FD6.toInt()),
    Raspberry(0xFFC2365E.toInt()),
    Orange(0xFFDB7413.toInt()),
    Green(0xFF3F8A3C.toInt()),
}
