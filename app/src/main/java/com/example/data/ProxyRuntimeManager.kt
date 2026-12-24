package com.example.data

import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.util.concurrent.Executors

object ProxyRuntimeManager {
    private val proxyExecutor = Executors.newSingleThreadExecutor()

    fun applyToWebView(
        config: ProxyConfigState,
        onResult: (applied: Boolean, statusMessage: String) -> Unit
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            onResult(false, "Proxy override not supported by this WebView version")
            return
        }

        val controller = ProxyController.getInstance()
        if (!config.enabled) {
            runCatching {
                controller.clearProxyOverride(proxyExecutor) {
                    onResult(true, "Proxy OFF • Direct connection")
                }
            }.onFailure { err ->
                onResult(false, err.message ?: "Failed to clear proxy")
            }
            return
        }

        val host = config.host.trim()
        val portNum = config.port.trim().toIntOrNull()
        if (host.isBlank() || portNum == null || portNum !in 1..65535) {
            onResult(false, "Enter a valid proxy host and port (1–65535)")
            return
        }

        val ruleUrl = "${config.protocol.scheme}://$host:$portNum"
        val proxyConfig = runCatching {
            ProxyConfig.Builder()
                .addProxyRule(ruleUrl)
                .addBypassRule("<-loopback>")
                .build()
        }.getOrElse { err ->
            onResult(false, err.message ?: "Invalid proxy rule")
            return
        }

        runCatching {
            controller.setProxyOverride(proxyConfig, proxyExecutor) {
                val authNote = if (config.username.isNotBlank()) " (auth)" else ""
                onResult(true, "Proxy ON • ${config.protocol.label} $host:$portNum$authNote")
            }
        }.onFailure { err ->
            onResult(false, err.message ?: "Failed to apply proxy")
        }
    }
}
