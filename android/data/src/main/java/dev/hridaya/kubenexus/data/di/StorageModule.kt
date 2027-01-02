package dev.hridaya.kubenexus.data.di

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.data.source.local.KubeNexusDatabase
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.core.qualifier.named
import org.koin.dsl.module

private const val PREFERENCES_NAME = "app_preferences"
private const val LEGACY_THEME_PREFS_NAME = "app_theme_prefs"

/** Holds the Argo CD sign-in, apart from the other preferences since those are backed up. */
internal val argoCdPreferences = named("argocd")

/** The database and the preferences. */
internal val storageModule = module {
    single { KubeNexusDatabase.getInstance(get()) }
    factory { get<KubeNexusDatabase>().clusterDao() }
    factory { get<KubeNexusDatabase>().namespaceDao() }
    factory { get<KubeNexusDatabase>().apiResourceDao() }
    factory { get<KubeNexusDatabase>().explainedResourceDao() }
    factory { get<KubeNexusDatabase>().openApiSchemaDao() }

    single {
        val context = get<Context>()
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            migrations = listOf(
                SharedPreferencesMigration(context, LEGACY_THEME_PREFS_NAME),
                SharedPreferencesMigration(context, PREFERENCES_NAME),
            ),
            scope = CoroutineScope(get<DispatcherProvider>().io + SupervisorJob()),
            produceFile = { context.preferencesDataStoreFile(PREFERENCES_NAME) },
        )
    }
    single(argoCdPreferences) {
        val context = get<Context>()
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(get<DispatcherProvider>().io + SupervisorJob()),
            produceFile = { File(context.noBackupFilesDir, "argocd.preferences_pb") },
        )
    }
}
