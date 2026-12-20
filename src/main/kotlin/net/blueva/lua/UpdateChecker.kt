package net.blueva.lua

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.logging.Logger

/** Tells the console when blueva.net has a newer release. Blocks, so call it off the server thread. */
class UpdateChecker(private val logger: Logger) {
    fun check(current: String) {
        try {
            val timeout = Duration.ofSeconds(10)
            val request = HttpRequest.newBuilder(URI.create(LATEST_RELEASE))
                .header("Accept", "application/json")
                .timeout(timeout)
                .build()
            val client = HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NORMAL).build()
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())
            val latest = latestTag(response.body())
            check(response.statusCode() == 200 && latest != null) { "no release in the answer (HTTP ${response.statusCode()})" }
            if (isNewer(latest!!, current)) logger.warning(Messages.updateAvailable(current, latest))
        } catch (error: Exception) {
            logger.warning(Messages.updateFailed(error.message ?: error.javaClass.simpleName))
        }
    }

    companion object {
        private const val LATEST_RELEASE =
            "https://blueva.net/api/v2/resources/latest-release?internal_id=blue_lua&channel=Main"

        /** Quotes inside the release description are escaped, so they cannot match. */
        private val TAG = Regex("\"tag\"\\s*:\\s*\"([^\"]+)\"")

        fun latestTag(response: String): String? = TAG.find(response)?.groupValues?.get(1)?.trim()

        fun isNewer(latest: String, current: String): Boolean {
            val a = numbers(latest)
            val b = numbers(current)
            for (index in 0 until maxOf(a.size, b.size)) {
                val difference = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
                if (difference != 0) return difference > 0
            }
            return false
        }

        private fun numbers(version: String) =
            version.removePrefix("v").split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    }
}
