package dev.hridaya.kubenexus.domain.portforward

/** A forward to open: 127.0.0.1:[localPort] to [servicePort] through the pod [target] resolved for it. */
data class ServiceForward(
    val namespace: String,
    val serviceName: String,
    val localPort: Int,
    val servicePort: Int,
    val target: ServiceForwardTarget,
)
