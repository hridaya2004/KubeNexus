package dev.hridaya.kubenexus

import android.app.Application
import android.content.Context
import dev.hridaya.kubenexus.data.di.dataModule
import dev.hridaya.kubenexus.data.startup.DataLayerInitializer
import dev.hridaya.kubenexus.di.appModule
import dev.hridaya.kubenexus.presentation.argocd.install.ArgoCdModule
import dev.hridaya.kubenexus.presentation.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class KubeNexusApp : Application() {

    private val dataLayerInitializer: DataLayerInitializer by inject()

    private val widgetUpdater: WidgetUpdater by inject()

    private val applicationScope: CoroutineScope by inject()

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        ArgoCdModule.load(this)
    }

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@KubeNexusApp)
            modules(appModule, dataModule)
        }
        dataLayerInitializer.initialize()
        applicationScope.launch { widgetUpdater.followPortForwards() }
    }
}
