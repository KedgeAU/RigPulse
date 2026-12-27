package com.example.data.telemetry

import com.example.model.ActiveRoute
import com.example.model.ComputerHost
import com.example.model.RouteMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

data class ResolvedHostRoute(
    val hostAddress: String,
    val activeRoute: ActiveRoute,
    val isReachable: Boolean,
)

fun interface HostReachabilityProbe {
    suspend fun isReachable(host: String, port: Int, timeoutMs: Int): Boolean
}

class TcpSocketReachabilityProbe : HostReachabilityProbe {
    override suspend fun isReachable(host: String, port: Int, timeoutMs: Int): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                    true
                }
            }.getOrDefault(false)
        }
}

/**
 * Resolves the active network route (LAN vs Tailscale) for a [ComputerHost]
 * based on its configured [RouteMode].
 *
 * In [RouteMode.AUTO_LOCAL_FIRST], the local LAN host is probed first with a short timeout
 * and cleanly falls back to the Tailscale host if unreachable.
 */
class HostRouteResolver(
    private val probe: HostReachabilityProbe = TcpSocketReachabilityProbe(),
    private val localTimeoutMs: Int = DEFAULT_LOCAL_TIMEOUT_MS,
    private val tailscaleTimeoutMs: Int = DEFAULT_TAILSCALE_TIMEOUT_MS,
) {

    suspend fun resolve(
        host: ComputerHost,
        probePort: Int = defaultProbePort(host),
    ): ResolvedHostRoute? {
        if (host.isLocal) {
            return ResolvedHostRoute(
                hostAddress = "localhost",
                activeRoute = ActiveRoute.LOCAL_DEVICE,
                isReachable = true,
            )
        }

        val local = sanitizeHost(host.effectiveLocalHost)
        val tailscale = sanitizeHost(host.effectiveTailscaleHost)
        val port = probePort.coerceIn(1, 65535)

        return when (host.routeMode) {
            RouteMode.LOCAL_ONLY -> {
                if (local.isBlank()) return null
                val reachable = probe.isReachable(local, port, localTimeoutMs)
                ResolvedHostRoute(
                    hostAddress = local,
                    activeRoute = ActiveRoute.LAN,
                    isReachable = reachable,
                )
            }

            RouteMode.TAILSCALE_ONLY -> {
                if (tailscale.isBlank()) return null
                val reachable = probe.isReachable(tailscale, port, tailscaleTimeoutMs)
                ResolvedHostRoute(
                    hostAddress = tailscale,
                    activeRoute = ActiveRoute.TAILSCALE,
                    isReachable = reachable,
                )
            }

            RouteMode.AUTO_LOCAL_FIRST -> {
                when {
                    local.isNotBlank() && tailscale.isNotBlank() -> {
                        if (probe.isReachable(local, port, localTimeoutMs)) {
                            ResolvedHostRoute(
                                hostAddress = local,
                                activeRoute = ActiveRoute.LAN,
                                isReachable = true,
                            )
                        } else {
                            val tsReachable = probe.isReachable(tailscale, port, tailscaleTimeoutMs)
                            ResolvedHostRoute(
                                hostAddress = tailscale,
                                activeRoute = ActiveRoute.TAILSCALE,
                                isReachable = tsReachable,
                            )
                        }
                    }

                    local.isNotBlank() -> {
                        val localReachable = probe.isReachable(local, port, localTimeoutMs)
                        ResolvedHostRoute(
                            hostAddress = local,
                            activeRoute = ActiveRoute.LAN,
                            isReachable = localReachable,
                        )
                    }

                    tailscale.isNotBlank() -> {
                        val tsReachable = probe.isReachable(tailscale, port, tailscaleTimeoutMs)
                        ResolvedHostRoute(
                            hostAddress = tailscale,
                            activeRoute = ActiveRoute.TAILSCALE,
                            isReachable = tsReachable,
                        )
                    }

                    else -> null
                }
            }
        }
    }

    fun fallbackHostFor(host: ComputerHost, failedRoute: ActiveRoute): ResolvedHostRoute? {
        if (host.routeMode != RouteMode.AUTO_LOCAL_FIRST) return null
        if (failedRoute != ActiveRoute.LAN) return null
        val tailscale = sanitizeHost(host.effectiveTailscaleHost)
        if (tailscale.isBlank()) return null
        return ResolvedHostRoute(
            hostAddress = tailscale,
            activeRoute = ActiveRoute.TAILSCALE,
            isReachable = false,
        )
    }

    companion object {
        const val DEFAULT_LOCAL_TIMEOUT_MS = 700
        const val DEFAULT_TAILSCALE_TIMEOUT_MS = 1800

        fun defaultProbePort(host: ComputerHost): Int = when {
            host.port in 1..65535 -> host.port
            host.sshPort in 1..65535 -> host.sshPort
            else -> 22
        }

        fun sanitizeHost(raw: String): String = raw.trim()
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore('/')
            .trim()
    }
}
