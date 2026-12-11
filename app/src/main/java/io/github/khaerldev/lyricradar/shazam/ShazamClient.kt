package io.github.khaerldev.lyricradar.shazam

import io.github.khaerldev.lyricradar.fingerprint.SignatureEncoder
import io.github.khaerldev.lyricradar.fingerprint.SignatureGenerator
import io.github.khaerldev.lyricradar.model.Song
import io.github.khaerldev.lyricradar.net.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/**
 * Shazam's reverse-engineered discovery endpoint.
 *
 * No API key, no server of our own: the signature is produced on the device
 * and posted straight to Shazam. Same approach as shazamio / SongRec.
 */
class ShazamClient {

    sealed class Failure(message: String) : Exception(message) {
        class RateLimited : Failure("Shazam refused the request (429). Try again in a moment.")
        class Network(detail: String) : Failure("Network error: $detail")
        class Server(detail: String) : Failure("Shazam error: $detail")
    }

    suspend fun recognize(samples: ShortArray, language: String = "en-US", country: String = "US"): Song? =
        withContext(Dispatchers.IO) {
            val generator = SignatureGenerator(maxTimeSeconds = 12)
            generator.feedInput(samples)
            val signature = generator.getNextSignature() ?: return@withContext null

            val now = System.currentTimeMillis()
            val payload = JSONObject().apply {
                put("geolocation", JSONObject().apply {
                    put("altitude", 300 + Math.random() * 200)
                    put("latitude", Math.random() * 180 - 90)
                    put("longitude", Math.random() * 360 - 180)
                })
                put("signature", JSONObject().apply {
                    put("samplems", (signature.numberSamples * 1000L / signature.sampleRateHz))
                    put("timestamp", now)
                    put("uri", SignatureEncoder.encodeToUri(signature))
                })
                put("timestamp", now)
                put("timezone", "Europe/London")
            }

            val response = try {
                Http.execute(
                    url = endpoint(language, country),
                    method = "POST",
                    headers = mapOf(
                        "Content-Type" to "application/json",
                        "Content-Language" to language,
                        "User-Agent" to USER_AGENT,
                        "Accept" to "application/json",
                    ),
                    body = payload.toString().toByteArray(Charsets.UTF_8),
                    timeoutMs = 25000,
                )
            } catch (exception: Http.HttpException) {
                when {
                    exception.code == 429 -> throw Failure.RateLimited()
                    exception.code >= 500 -> throw Failure.Server("HTTP ${exception.code}")
                    else -> throw Failure.Server("HTTP ${exception.code}")
                }
            } catch (exception: Exception) {
                throw Failure.Network(exception.message ?: exception.javaClass.simpleName)
            }

            parse(response)
        }

    private fun endpoint(language: String, country: String): String {
        fun tag() = UUID.randomUUID().toString().uppercase()
        val query = "sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"
        return "https://amp.shazam.com/discovery/v5/$language/$country/android/-/tag/${tag()}/${tag()}?$query"
    }

    companion object {
        private const val USER_AGENT =
            "Dalvik/2.1.0 (Linux; U; Android 13; SM-A536B Build/TP1A.220624.014)"

        fun parse(json: String): Song? {
            val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
            val track = root.optJSONObject("track") ?: return null
            val title = track.optString("title").trim()
            if (title.isEmpty()) return null

            val matches = root.optJSONArray("matches")
            if (matches == null || matches.length() == 0) return null

            val match = matches.optJSONObject(0)
            val offset = if (match != null && match.has("offset") && !match.isNull("offset")) {
                match.optDouble("offset", 0.0)
            } else {
                null
            }

            val images = track.optJSONObject("images")
            val cover = images?.optString("coverarthq")?.ifBlank { null }
                ?: images?.optString("coverart")?.ifBlank { null }

            return Song(
                title = title,
                artist = track.optString("subtitle").trim(),
                coverUrl = cover,
                offset = offset,
                key = track.optString("key").ifBlank { null },
            )
        }
    }
}
