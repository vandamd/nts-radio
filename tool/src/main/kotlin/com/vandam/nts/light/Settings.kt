package com.vandam.nts.light

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class Settings(val hideListImages: Boolean, val hidePlayingImage: Boolean)

private val HIDE_LIST_IMAGES = booleanPreferencesKey("hide_list_images")
private val HIDE_PLAYING_IMAGE = booleanPreferencesKey("hide_playing_image")

/** The tool's saved settings, kept in its shared DataStore. */
object SettingsStore {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var dataStore: DataStore<Preferences>
    private val _settings = MutableStateFlow<Settings?>(null)

    /** Null while they load. Images stay hidden until then so they never flash in. */
    val settings: StateFlow<Settings?> = _settings.asStateFlow()

    fun load(store: DataStore<Preferences>) {
        if (::dataStore.isInitialized) return
        dataStore = store
        scope.launch {
            store.data.collect {
                _settings.value = Settings(it[HIDE_LIST_IMAGES] ?: false, it[HIDE_PLAYING_IMAGE] ?: false)
            }
        }
    }

    fun setHideListImages(hide: Boolean) = save { it[HIDE_LIST_IMAGES] = hide }

    fun setHidePlayingImage(hide: Boolean) = save { it[HIDE_PLAYING_IMAGE] = hide }

    private fun save(change: (MutablePreferences) -> Unit) {
        scope.launch { dataStore.edit(change) }
    }
}
