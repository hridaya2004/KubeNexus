package dev.hridaya.kubenexus.domain.model

/**
 * How a cluster's resource lists are limited by namespace.
 *
 * @property selected The namespaces shown; empty means every namespace.
 * @property pinned Namespaces kept as quick filters on the list.
 * @property showSystem Whether the picker lists system namespaces.
 */
data class NamespaceFilter(
    val selected: Set<String> = emptySet(),
    val pinned: Set<String> = emptySet(),
    val showSystem: Boolean = false,
)
