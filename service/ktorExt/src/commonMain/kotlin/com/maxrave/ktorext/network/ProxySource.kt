package com.maxrave.ktorext.network

import com.maxrave.ktorext.getEngine
import io.ktor.client.HttpClient
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.http
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.statement.bodyAsText
import kotlin.time.TimeSource
import kotlinx.coroutines.withTimeoutOrNull

/**
 * MusiMax: proxy-source helpers. They live in ktorExt — next to the engine and the app's other
 * proxy plumbing — so callers in other modules never touch Ktor types directly.
 */

/** Fetches a proxy-list text from [url], following the app's current network settings (proxy on →
 *  through it, off → direct). Null on timeout or failure. */
suspend fun fetchProxySourceList(url: String): String? =
    withTimeoutOrNull(20_000) {
        HttpClient(getEngine()) {
            expectSuccess = true
        }.use { client ->
            client.get(url).bodyAsText()
        }
    }

/** Round-trip milliseconds through the proxy to a Google 204 endpoint, or null when it failed. */
suspend fun testProxyLatency(
    kind: ProxyKind,
    host: String,
    port: Int,
): Long? =
    runCatching {
        withTimeoutOrNull(8_000) {
            val proxyConfig =
                when (kind) {
                    ProxyKind.SOCKS -> ProxyBuilder.socks(host, port)
                    ProxyKind.HTTP -> ProxyBuilder.http("$host:$port")
                }
            val start = TimeSource.Monotonic.markNow()
            HttpClient(getEngine()) {
                expectSuccess = true
                engine { proxy = proxyConfig }
            }.use { client ->
                client.head("https://www.google.com/generate_204")
            }
            start.elapsedNow().inWholeMilliseconds
        }
    }.getOrNull()