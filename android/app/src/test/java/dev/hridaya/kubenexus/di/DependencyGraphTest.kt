package dev.hridaya.kubenexus.di

import android.content.Context
import dev.hridaya.kubenexus.data.di.dataModule
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.LogSources
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module
import org.koin.test.verify.verify

class DependencyGraphTest {

    /** What the screens pass to their view models. */
    private val screenParameters = listOf(
        String::class,
        ArgoApplicationId::class,
        ManifestDraft::class,
        GenericKind::class,
        ResourceKind::class,
        ResourcePresentation::class,
    )

    /**
     * Koin looks dependencies up at run time, so a missing one would otherwise only crash the app.
     * It does not check parameters with a default, which `singleOf` and `factoryOf` inject too.
     */
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun `everything the app injects is provided`() {
        module {
            includes(appModule, dataModule)
            // Its factory hides the constructor from the check.
            factoryOf(::LogReader)
        }.verify(extraTypes = screenParameters + listOf(Context::class, LogSources::class, Set::class))
    }
}
