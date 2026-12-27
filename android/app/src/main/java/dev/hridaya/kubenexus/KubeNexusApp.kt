package dev.hridaya.kubenexus

import android.app.Application
import android.content.Context
import dagger.hilt.android.HiltAndroidApp
import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.data.startup.DataLayerInitializer
import dev.hridaya.kubenexus.presentation.argocd.install.ArgoCdModule
import dev.hridaya.kubenexus.presentation.widget.WidgetUpdater
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class KubeNexusApp : Application() {

    @Inject
    lateinit var dataLayerInitializer: DataLayerInitializer

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        ArgoCdModule.load(this)
    }

    override fun onCreate() {
        super.onCreate()
        dataLayerInitializer.initialize()
        applicationScope.launch { widgetUpdater.followPortForwards() }
    }
}
