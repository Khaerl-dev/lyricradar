package io.github.khaerldev.lyricradar.net

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Minimal HTTP helper on top of HttpURLConnection (no extra dependency). */
object Http {

    class HttpException(val code: Int, val responseBody: String) :
        IOException("HTTP $code")

    fun execute(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        timeoutMs: Int = 20000,
    ): String {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                useCaches = false
                instanceFollowRedirects = true
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
                if (body != null) {
                    doOutput = true
                    setFixedLengthStreamingMode(body.size)
                }
            }

            if (body != null) {
                connection.outputStream.use { it.write(body) }
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""

            if (code !in 200..299) throw HttpException(code, text)
            return text
        } finally {
            connection?.disconnect()
        }
    }
}
