package com.maxrave.ktorext.network

import com.maxrave.ktorext.getEngine
import io.ktor.client.HttpClient
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.http
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.statement.bodyAsText
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/**
 * MusiMax: proxy-source helpers. They live in ktorExt — next to the engine and the app's other
 * proxy plumbing — so callers in other modules never touch Ktor types directly.
 */

/** Fetches a proxy-list text from [url], following the app's current network settings (proxy on →
 *  through it, off → direct). Null on timeout or failure. */
suspend fun fetchProxySourceList(url: String): String? {
    if (AppNetwork.current.offlineOnly) return null
    return try {
        withTimeoutOrNull(20_000) {
            HttpClient(getEngine()) {
                expectSuccess = true
            }.use { client ->
                client.get(url).bodyAsText()
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/**
 * Round-trip milliseconds through the candidate proxy to a Google 204 endpoint, or null when it failed.
 *
 * Uses [plainEngine] rather than [getEngine]: [getEngine] applies [AppProxySelector] and
 * [RouteMatchesSettingsInterceptor], which reject any route that differs from the currently saved
 * app proxy.
 */
suspend fun testProxyLatency(
    kind: ProxyKind,
    host: String,
    port: Int,
): Long? {
    if (AppNetwork.current.offlineOnly) return null
    return try {
        withTimeoutOrNull(8_000) {
            val formattedHost = if (host.contains(':') && !host.startsWith('[')) "[$host]" else host
            val proxyConfig =
                when (kind) {
                    ProxyKind.SOCKS -> ProxyBuilder.socks(host, port)
                    ProxyKind.HTTP -> ProxyBuilder.http("http://$formattedHost:$port")
                }
            val start = TimeSource.Monotonic.markNow()
            HttpClient(plainEngine()) {
                expectSuccess = true
                engine { proxy = proxyConfig }
            }.use { client ->
                client.head("https://www.google.com/generate_204")
            }
            start.elapsedNow().inWholeMilliseconds
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}