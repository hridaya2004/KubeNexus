package dev.hridaya.kubenexus

import android.app.Application
import android.content.Context
import dagger.hilt.android.HiltAndroidApp
import dev.hridaya.kubenexus.data.startup.DataLayerInitializer
import dev.hridaya.kubenexus.presentation.argocd.install.ArgoCdModule
import javax.inject.Inject

@HiltAndroidApp
class KubeNexusApp : Application() {

    @Inject
    lateinit var dataLayerInitializer: DataLayerInitializer

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        ArgoCdModule.load(this)
    }

    override fun onCreate() {
        super.onCreate()
        dataLayerInitializer.initialize()
    }
}
