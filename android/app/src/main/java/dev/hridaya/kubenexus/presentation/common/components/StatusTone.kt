package dev.hridaya.kubenexus.presentation.common.components

/**
 * The health a row's status shape conveys, worst first; mapped to theme colors when drawn.
 * Lists and groups rank by this order.
 */
enum class StatusTone {
    Failed,

    /** Working, but not fully or not reliably. */
    Warning,
    Pending,
    Unknown,
    Healthy,
    Completed,
    ;

    val needsAttention: Boolean get() = this <= Pending
}
