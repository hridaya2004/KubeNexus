package dev.hridaya.kubenexus.data.source.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** The stored preferences, or empty ones while the file cannot be read, so defaults apply. */
internal val DataStore<Preferences>.readablePreferences: Flow<Preferences>
    get() = data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
