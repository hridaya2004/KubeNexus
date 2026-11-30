package dev.hridaya.kubenexus.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.domain.model.NamespaceFilter
import dev.hridaya.kubenexus.domain.repository.NamespaceFilterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Pins and the system switch live in DataStore per cluster; the selection stays in memory. */
@Singleton
class NamespaceFilterRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val dispatcherProvider: DispatcherProvider,
) : NamespaceFilterRepository {

    private val selections = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    override fun observe(clusterId: String?): Flow<NamespaceFilter> {
        val id = clusterId.orEmpty()
        val preferences = dataStore.data.catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        return combine(preferences, selections) { stored, selected ->
            NamespaceFilter(
                selected = selected[id].orEmpty(),
                pinned = stored[pinnedKey(id)].orEmpty(),
                showSystem = stored[showSystemKey(id)] ?: false,
            )
        }
            .distinctUntilChanged()
            .flowOn(dispatcherProvider.io)
    }

    override fun select(clusterId: String?, namespaces: Set<String>) {
        selections.update { it + (clusterId.orEmpty() to namespaces) }
    }

    override suspend fun setPinned(clusterId: String?, namespace: String, pinned: Boolean) {
        val key = pinnedKey(clusterId.orEmpty())
        withContext(dispatcherProvider.io) {
            dataStore.edit { preferences ->
                val current = preferences[key].orEmpty()
                preferences[key] = if (pinned) current + namespace else current - namespace
            }
        }
    }

    override suspend fun setShowSystem(clusterId: String?, show: Boolean) {
        withContext(dispatcherProvider.io) {
            dataStore.edit { it[showSystemKey(clusterId.orEmpty())] = show }
        }
    }

    private fun pinnedKey(clusterId: String) =
        stringSetPreferencesKey("namespace_pinned_$clusterId")

    private fun showSystemKey(clusterId: String) =
        booleanPreferencesKey("namespace_show_system_$clusterId")
}
