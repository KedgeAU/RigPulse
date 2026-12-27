package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.telemetry.HostRouteResolver
import com.example.model.RemoteDesktopProtocol

/**
 * Pure URI and Android Intent builders for per-device Quick Actions
 * (SSH, VNC, RDP, and Web App / Hub).
 */
object QuickActionUriBuilder {

    fun buildSshUri(
        host: String,
        user: String = "",
        port: Int = 22,
    ): String? {
        val cleanHost = formatHostForUri(host) ?: return null
        val cleanPort = port.coerceIn(1, 65535)
        val cleanUser = user.trim()
        return if (cleanUser.isNotBlank()) {
            "ssh://$cleanUser@$cleanHost:$cleanPort"
        } else {
            "ssh://$cleanHost:$cleanPort"
        }
    }

    fun buildRemoteDesktopUri(
        protocol: RemoteDesktopProtocol,
        host: String,
        port: Int? = null,
    ): String? {
        if (protocol == RemoteDesktopProtocol.NONE) return null
        val cleanHost = formatHostForUri(host) ?: return null
        val resolvedPort = (port?.takeIf { it in 1..65535 }) ?: protocol.defaultPort
        return when (protocol) {
            RemoteDesktopProtocol.VNC -> "vnc://$cleanHost:$resolvedPort"
            RemoteDesktopProtocol.RDP -> "rdp://full%20address=s:$cleanHost:$resolvedPort"
            RemoteDesktopProtocol.NONE -> null
        }
    }

    fun buildWebAppUri(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun buildViewIntent(uriString: String): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun launchUri(
        context: Context,
        uriString: String,
        actionLabel: String,
    ): Result<Unit> = try {
        context.startActivity(buildViewIntent(uriString))
        Result.success(Unit)
    } catch (_: ActivityNotFoundException) {
        Result.failure(
            IllegalStateException("No compatible app installed for $actionLabel ($uriString)"),
        )
    } catch (e: SecurityException) {
        Result.failure(
            IllegalStateException("Unable to open $actionLabel: ${e.message ?: "permission denied"}"),
        )
    }

    private fun formatHostForUri(rawHost: String): String? {
        val cleaned = HostRouteResolver.sanitizeHost(rawHost)
        if (cleaned.isBlank()) return null
        // Wrap raw IPv6 literals in brackets when not already bracketed
        val hasColon = cleaned.contains(':')
        val alreadyBracketed = cleaned.startsWith('[') && cleaned.endsWith(']')
        return if (hasColon && !alreadyBracketed) "[$cleaned]" else cleaned
    }
}
