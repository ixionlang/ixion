package com.kingmang.ixion.modules

import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

/** Synchronous HTTP client functions exposed to Ixion programs. */
@Suppress("unused")
object HttpModule {
    /** Timeout in seconds for connections and individual requests. */
    private const val DEFAULT_TIMEOUT_SECONDS: Long = 30

    /** Shared HTTP client with normal redirect handling. */
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    /** Sends a GET request and returns the response body. */
    @JvmStatic
    fun get(url: String): String {
        return request("GET", url, "")
    }

    /** Sends a DELETE request and returns the response body. */
    @JvmStatic
    fun delete(url: String): String {
        return request("DELETE", url, "")
    }

    /** Posts UTF-8 text and returns the response body. */
    @JvmStatic
    fun post(url: String, body: String): String {
        return request("POST", url, body)
    }

    /** Sends UTF-8 text with PUT and returns the response body. */
    @JvmStatic
    fun put(url: String, body: String): String {
        return request("PUT", url, body)
    }

    /** Sends UTF-8 text with PATCH and returns the response body. */
    @JvmStatic
    fun patch(url: String, body: String): String {
        return request("PATCH", url, body)
    }

    /** Sends a request and decodes its response body as UTF-8. */
    @JvmStatic
    fun request(method: String, url: String, body: String): String {
        val response = send(method, url, body)
        return response.body()
    }

    /** Sends a request and returns the numeric HTTP status. */
    @JvmStatic
    fun status(method: String, url: String, body: String): Int {
        val response = send(method, url, body)
        return response.statusCode()
    }

    /** Encodes a form component using UTF-8. */
    @JvmStatic
    fun urlEncode(value: String): String {
        return URLEncoder.encode(value, StandardCharsets.UTF_8)
    }

    /** Builds and sends a request, omitting the body for GET and DELETE. */
    private fun send(methodRaw: String, url: String, body: String): HttpResponse<String> {
        val method = methodRaw.uppercase()
        val requestBuilder = HttpRequest.newBuilder()
            .uri(URI(url))
            .timeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS))

        val request = when (method) {
            "GET" -> requestBuilder.GET().build()
            "DELETE" -> requestBuilder.DELETE().build()
            else -> requestBuilder
                .header("Content-Type", "text/plain; charset=UTF-8")
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build()
        }

        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
    }
}
