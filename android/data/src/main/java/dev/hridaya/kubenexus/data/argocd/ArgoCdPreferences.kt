package dev.hridaya.kubenexus.data.argocd

import javax.inject.Qualifier

/** Holds the Argo CD sign-in, apart from the other preferences since those are backed up. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class ArgoCdPreferences
