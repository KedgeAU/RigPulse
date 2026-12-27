package com.example

import android.content.Intent
import com.example.model.RemoteDesktopProtocol
import com.example.util.QuickActionUriBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuickActionUriBuilderTest {

    @Test
    fun `buildSshUri formats user host and port`() {
        assertEquals(
            "ssh://operator@192.0.2.10:22",
            QuickActionUriBuilder.buildSshUri(host = "192.0.2.10", user = "operator", port = 22),
        )
        assertEquals(
            "ssh://workstation.example.ts.net:2222",
            QuickActionUriBuilder.buildSshUri(host = "workstation.example.ts.net", user = "", port = 2222),
        )
        assertEquals(
            "ssh://operator@[2001:db8::10]:22",
            QuickActionUriBuilder.buildSshUri(host = "2001:db8::10", user = "operator", port = 22),
        )
        assertNull(QuickActionUriBuilder.buildSshUri(host = "   ", user = "operator", port = 22))
    }

    @Test
    fun `buildRemoteDesktopUri builds VNC and RDP URIs with default and custom ports`() {
        assertEquals(
            "vnc://192.0.2.10:5900",
            QuickActionUriBuilder.buildRemoteDesktopUri(
                protocol = RemoteDesktopProtocol.VNC,
                host = "192.0.2.10",
                port = null,
            ),
        )
        assertEquals(
            "vnc://workstation.example.ts.net:5901",
            QuickActionUriBuilder.buildRemoteDesktopUri(
                protocol = RemoteDesktopProtocol.VNC,
                host = "workstation.example.ts.net",
                port = 5901,
            ),
        )
        assertEquals(
            "rdp://full%20address=s:192.0.2.10:3389",
            QuickActionUriBuilder.buildRemoteDesktopUri(
                protocol = RemoteDesktopProtocol.RDP,
                host = "192.0.2.10",
                port = null,
            ),
        )
        assertEquals(
            "rdp://full%20address=s:workstation.example.ts.net:13389",
            QuickActionUriBuilder.buildRemoteDesktopUri(
                protocol = RemoteDesktopProtocol.RDP,
                host = "workstation.example.ts.net",
                port = 13389,
            ),
        )
        assertNull(
            QuickActionUriBuilder.buildRemoteDesktopUri(
                protocol = RemoteDesktopProtocol.NONE,
                host = "192.0.2.10",
                port = 5900,
            ),
        )
    }

    @Test
    fun `buildWebAppUri normalizes scheme and rejects blanks`() {
        assertEquals(
            "https://hub.example.ts.net",
            QuickActionUriBuilder.buildWebAppUri("https://hub.example.ts.net"),
        )
        assertEquals(
            "http://192.0.2.10:8080",
            QuickActionUriBuilder.buildWebAppUri("http://192.0.2.10:8080"),
        )
        assertEquals(
            "https://hub.example.ts.net:8443",
            QuickActionUriBuilder.buildWebAppUri("hub.example.ts.net:8443"),
        )
        assertNull(QuickActionUriBuilder.buildWebAppUri("   "))
    }

    @Test
    fun `buildViewIntent sets ACTION_VIEW data URI and NEW_TASK flag`() {
        val uriString = QuickActionUriBuilder.buildRemoteDesktopUri(
            protocol = RemoteDesktopProtocol.RDP,
            host = "192.0.2.10",
            port = 3389,
        )!!
        val intent = QuickActionUriBuilder.buildViewIntent(uriString)

        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("rdp://full%20address=s:192.0.2.10:3389", intent.dataString)
        assertTrue((intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
    }
}
