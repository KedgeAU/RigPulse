package com.example

import com.example.data.telemetry.HostReachabilityProbe
import com.example.data.telemetry.HostRouteResolver
import com.example.model.ActiveRoute
import com.example.model.ComputerHost
import com.example.model.RouteMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HostRouteResolverTest {

    private fun sampleHost(
        localHost: String = "192.0.2.10",
        tailscaleHost: String = "workstation.example.ts.net",
        legacyHost: String = "192.0.2.10",
        routeMode: RouteMode = RouteMode.AUTO_LOCAL_FIRST,
        port: Int = 8765,
    ): ComputerHost = ComputerHost(
        id = "host-1",
        name = "Test Workstation",
        host = legacyHost,
        port = port,
        localHost = localHost,
        tailscaleHost = tailscaleHost,
        routeMode = routeMode,
    )

    @Test
    fun `auto mode prefers LAN when localHost is reachable`() = runTest {
        val probedHosts = mutableListOf<String>()
        val probe = HostReachabilityProbe { host, _, _ ->
            probedHosts.add(host)
            host == "192.0.2.10"
        }
        val resolver = HostRouteResolver(probe = probe, localTimeoutMs = 250, tailscaleTimeoutMs = 500)

        val resolved = resolver.resolve(sampleHost(routeMode = RouteMode.AUTO_LOCAL_FIRST))

        assertNotNull(resolved)
        assertEquals("192.0.2.10", resolved!!.hostAddress)
        assertEquals(ActiveRoute.LAN, resolved.activeRoute)
        assertTrue(resolved.isReachable)
        assertEquals(listOf("192.0.2.10"), probedHosts)
    }

    @Test
    fun `auto mode falls back to Tailscale when localHost is unreachable`() = runTest {
        val probedHosts = mutableListOf<String>()
        val probe = HostReachabilityProbe { host, _, _ ->
            probedHosts.add(host)
            host == "workstation.example.ts.net"
        }
        val resolver = HostRouteResolver(probe = probe, localTimeoutMs = 250, tailscaleTimeoutMs = 500)

        val resolved = resolver.resolve(sampleHost(routeMode = RouteMode.AUTO_LOCAL_FIRST))

        assertNotNull(resolved)
        assertEquals("workstation.example.ts.net", resolved!!.hostAddress)
        assertEquals(ActiveRoute.TAILSCALE, resolved.activeRoute)
        assertTrue(resolved.isReachable)
        assertEquals(listOf("192.0.2.10", "workstation.example.ts.net"), probedHosts)
    }

    @Test
    fun `auto mode reports offline Tailscale route when both LAN and Tailscale are unreachable`() = runTest {
        val probe = HostReachabilityProbe { _, _, _ -> false }
        val resolver = HostRouteResolver(probe = probe)

        val resolved = resolver.resolve(sampleHost(routeMode = RouteMode.AUTO_LOCAL_FIRST))

        assertNotNull(resolved)
        assertEquals("workstation.example.ts.net", resolved!!.hostAddress)
        assertEquals(ActiveRoute.TAILSCALE, resolved.activeRoute)
        assertFalse(resolved.isReachable)
    }

    @Test
    fun `auto mode uses legacy host as LAN when new route fields are empty`() = runTest {
        val probe = HostReachabilityProbe { host, _, _ -> host == "198.51.100.20" }
        val resolver = HostRouteResolver(probe = probe)
        val host = sampleHost(
            localHost = "",
            tailscaleHost = "",
            legacyHost = "198.51.100.20",
            routeMode = RouteMode.AUTO_LOCAL_FIRST,
        )

        val resolved = resolver.resolve(host)

        assertNotNull(resolved)
        assertEquals("198.51.100.20", resolved!!.hostAddress)
        assertEquals(ActiveRoute.LAN, resolved.activeRoute)
        assertTrue(resolved.isReachable)
    }

    @Test
    fun `local only mode never falls back to Tailscale`() = runTest {
        val probedHosts = mutableListOf<String>()
        val probe = HostReachabilityProbe { host, _, _ ->
            probedHosts.add(host)
            host == "workstation.example.ts.net"
        }
        val resolver = HostRouteResolver(probe = probe)

        val resolved = resolver.resolve(sampleHost(routeMode = RouteMode.LOCAL_ONLY))

        assertNotNull(resolved)
        assertEquals("192.0.2.10", resolved!!.hostAddress)
        assertEquals(ActiveRoute.LAN, resolved.activeRoute)
        assertFalse(resolved.isReachable)
        assertEquals(listOf("192.0.2.10"), probedHosts)
    }

    @Test
    fun `tailscale only mode probes tailscale host directly`() = runTest {
        val probedHosts = mutableListOf<String>()
        val probe = HostReachabilityProbe { host, _, _ ->
            probedHosts.add(host)
            host == "workstation.example.ts.net"
        }
        val resolver = HostRouteResolver(probe = probe)

        val resolved = resolver.resolve(sampleHost(routeMode = RouteMode.TAILSCALE_ONLY))

        assertNotNull(resolved)
        assertEquals("workstation.example.ts.net", resolved!!.hostAddress)
        assertEquals(ActiveRoute.TAILSCALE, resolved.activeRoute)
        assertTrue(resolved.isReachable)
        assertEquals(listOf("workstation.example.ts.net"), probedHosts)
    }

    @Test
    fun `tailscale only mode returns null when no tailscale host is configured`() = runTest {
        val probe = HostReachabilityProbe { _, _, _ -> true }
        val resolver = HostRouteResolver(probe = probe)

        val resolved = resolver.resolve(
            sampleHost(tailscaleHost = "", routeMode = RouteMode.TAILSCALE_ONLY),
        )

        assertNull(resolved)
    }

    @Test
    fun `local device always resolves to LOCAL_DEVICE`() = runTest {
        val probe = HostReachabilityProbe { _, _, _ -> false }
        val resolver = HostRouteResolver(probe = probe)

        val resolved = resolver.resolve(ComputerHost.localDevice())

        assertNotNull(resolved)
        assertEquals(ActiveRoute.LOCAL_DEVICE, resolved!!.activeRoute)
        assertTrue(resolved.isReachable)
    }

    @Test
    fun `fallbackHostFor returns tailscale only on LAN failure in auto mode`() {
        val resolver = HostRouteResolver(probe = HostReachabilityProbe { _, _, _ -> false })
        val autoHost = sampleHost(routeMode = RouteMode.AUTO_LOCAL_FIRST)
        val localOnlyHost = sampleHost(routeMode = RouteMode.LOCAL_ONLY)

        val fallback = resolver.fallbackHostFor(autoHost, ActiveRoute.LAN)
        assertNotNull(fallback)
        assertEquals("workstation.example.ts.net", fallback!!.hostAddress)
        assertEquals(ActiveRoute.TAILSCALE, fallback.activeRoute)

        assertNull(resolver.fallbackHostFor(autoHost, ActiveRoute.TAILSCALE))
        assertNull(resolver.fallbackHostFor(localOnlyHost, ActiveRoute.LAN))
    }

    @Test
    fun `tailscale addresses in primary host field classify as TAILSCALE instead of LAN`() = runTest {
        val probe = HostReachabilityProbe { _, _, _ -> true }
        val resolver = HostRouteResolver(probe = probe)

        val cgnatHost = sampleHost(
            localHost = "100.64.0.10",
            tailscaleHost = "",
            legacyHost = "100.64.0.10",
            routeMode = RouteMode.AUTO_LOCAL_FIRST,
        )
        val cgnatResolved = resolver.resolve(cgnatHost)
        assertNotNull(cgnatResolved)
        assertEquals(ActiveRoute.TAILSCALE, cgnatResolved!!.activeRoute)

        val magicDnsHost = sampleHost(
            localHost = "node.example.ts.net",
            tailscaleHost = "",
            legacyHost = "node.example.ts.net",
            routeMode = RouteMode.LOCAL_ONLY,
        )
        val dnsResolved = resolver.resolve(magicDnsHost)
        assertNotNull(dnsResolved)
        assertEquals(ActiveRoute.TAILSCALE, dnsResolved!!.activeRoute)

        assertTrue(HostRouteResolver.isTailscaleAddress("100.100.42.5"))
        assertTrue(HostRouteResolver.isTailscaleAddress("workstation.example.ts.net"))
        assertTrue(HostRouteResolver.isTailscaleAddress("fd7a:115c:a1e0::1"))
        assertFalse(HostRouteResolver.isTailscaleAddress("192.0.2.10"))
        assertFalse(HostRouteResolver.isTailscaleAddress("100.63.0.1"))
        assertFalse(HostRouteResolver.isTailscaleAddress("100.128.0.1"))
    }
}
