package dev.hridaya.kubenexus.domain.namespaces

/**
 * How a cluster's resource lists are limited by namespace.
 *
 * @property selected The namespaces shown; empty means every namespace.
 * @property pinned Namespaces kept as quick filters on the list.
 * @property showsSystem Whether the picker lists system namespaces.
 */
data class NamespaceFilter(
    val selected: Set<String> = emptySet(),
    val pinned: Set<String> = emptySet(),
    val showsSystem: Boolean = false,
)
