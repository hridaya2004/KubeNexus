package dev.hridaya.kubenexus.presentation.argocd.install

import android.content.Context
import com.google.android.play.core.splitcompat.SplitCompat
import com.google.android.play.core.splitinstall.SplitInstallHelper
import dev.hridaya.kubenexus.BuildConfig

/**
 * The on-demand module that adds Argo CD to a Play release. It holds a build of the engine that
 * takes the place of the app's own, and a process cannot swap engines, so an installed module
 * counts only from the next start. Every other build has Argo CD built in.
 */
object ArgoCdModule {
    const val NAME = "argocd"

    /** Whether this process can use Argo CD. */
    var isLoaded = !BuildConfig.ARGO_CD_ON_DEMAND
        private set

    /** Loads the module's engine if it is installed. Call before anything uses the engine. */
    fun load(context: Context) {
        if (isLoaded) return
        SplitCompat.install(context)
        try {
            SplitInstallHelper.loadLibrary(context, "kubenexus_full")
        } catch (_: UnsatisfiedLinkError) {
            return
        }
        // Read by go.Seq, see k8s-engine/scripts/rename_jni.sh.
        System.setProperty("kubenexus.engine", "kubenexus_full")
        isLoaded = true
    }
}
