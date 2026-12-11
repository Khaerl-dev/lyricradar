package io.github.khaerldev.lyricradar.lyrics

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import java.util.Locale

/**
 * Offline lyric translation with ML Kit.
 *
 * The language model (~30 MB per language) is downloaded once and then used
 * without a network or an API key. Everything stays on the device.
 *
 * The result is explicit instead of nullable on purpose: "no sub-line" has
 * several very different causes and the UI has to be able to say which one.
 */
object TranslationRepository {

    sealed class Result {
        data class Success(
            val lines: List<String>,
            val sourceTag: String,
            val targetTag: String,
        ) : Result()

        /** Lyrics are already in the target language; nothing to show. */
        data class SameLanguage(val language: String) : Result()

        data class Failure(val reason: String) : Result()
    }

    /** Settings store the literal string "system" to follow the phone language. */
    const val SYSTEM = "system"

    suspend fun translate(lines: List<String>, preferredTarget: String?): Result {
        val texts = lines.map { it.trim() }
        // Whole text, not just the first lines: short samples make language
        // detection guess English for Latin-script lyrics such as Tagalog.
        val sample = texts.filter { it.isNotEmpty() }.joinToString("\n").take(SAMPLE_CHARS)
        if (sample.isBlank()) return Result.Failure("no lyric text")

        val targetTag = resolveTarget(preferredTarget)
        val detected = normalizeTag(detectLanguage(sample))
            ?: return Result.Failure("couldn't identify the lyric language")

        if (detected == targetTag) return Result.SameLanguage(targetLabel(targetTag))

        val source = TranslateLanguage.fromLanguageTag(detected)
            ?: return Result.Failure("no translation model for \"$detected\"")
        val target = TranslateLanguage.fromLanguageTag(targetTag)
            ?: return Result.Failure("unsupported target language")

        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build()
        )

        return try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()

            val translated = texts.map { text ->
                if (text.isEmpty()) text else translator.translate(text).await()
            }
            Result.Success(
                lines = if (targetTag == "id") casualize(translated) else translated,
                sourceTag = detected,
                targetTag = targetTag,
            )
        } catch (error: Exception) {
            Result.Failure("model download failed")
        } finally {
            runCatching { translator.close() }
        }
    }

    private suspend fun detectLanguage(sample: String): String {
        val identifier = LanguageIdentification.getClient()
        return try {
            runCatching { identifier.identifyLanguage(sample).await() }.getOrDefault("und")
        } finally {
            runCatching { identifier.close() }
        }
    }

    /**
     * ML Kit language identification reports a few codes that the translation
     * models spell differently: Filipino comes back as `fil` while the Tagalog
     * model is `tl`. Without this mapping those songs silently translated to
     * nothing at all.
     */
    internal fun normalizeTag(tag: String?): String? {
        if (tag.isNullOrBlank() || tag == "und") return null
        return when (val base = tag.lowercase(Locale.ROOT).substringBefore('-')) {
            "fil" -> "tl"   // Filipino -> Tagalog
            "in" -> "id"    // legacy Indonesian
            "iw" -> "he"    // legacy Hebrew
            "nb", "nn" -> "no"
            "cmn", "zho" -> "zh"
            else -> base
        }
    }

    /** "system" -> phone language, otherwise the requested tag; falls back to English. */
    fun resolveTarget(preferredTarget: String?): String {
        val candidate = when {
            preferredTarget.isNullOrBlank() || preferredTarget == SYSTEM ->
                Locale.getDefault().language
            else -> preferredTarget
        }
        val normalized = normalizeTag(candidate) ?: return TranslateLanguage.ENGLISH
        return TranslateLanguage.fromLanguageTag(normalized) ?: TranslateLanguage.ENGLISH
    }

    /**
     * ML Kit renders "I" as "Saya" and "you" as "Anda", which sounds like a
     * news bulletin rather than a song. Whole-word, case-preserving swaps keep
     * "sayang" and "sayap" untouched.
     */
    internal fun casualize(lines: List<String>): List<String> = lines.map { line ->
        INDONESIAN_PRONOUN.replace(line) { match -> replacement(match.value) }
    }

    private fun replacement(word: String): String = when (word) {
        "saya" -> "aku"
        "Saya" -> "Aku"
        "SAYA" -> "AKU"
        "anda" -> "kamu"
        "Anda" -> "Kamu"
        "ANDA" -> "KAMU"
        else -> word
    }

    private val INDONESIAN_PRONOUN =
        Regex("\\b(?:saya|Saya|SAYA|anda|Anda|ANDA)\\b")

    /** Every language ML Kit can translate, sorted for the picker. */
    fun supportedLanguages(): List<Pair<String, String>> = TranslateLanguage.getAllLanguages()
        .map { tag ->
            val name = Locale.forLanguageTag(tag).getDisplayLanguage(Locale.ENGLISH)
                .ifBlank { tag.uppercase(Locale.ROOT) }
            tag to name.replaceFirstChar { it.uppercase(Locale.ENGLISH) }
        }
        .sortedBy { it.second }

    /** Human readable label for settings and status text. */
    fun targetLabel(tag: String?): String = when (tag) {
        null, SYSTEM -> "System"
        "en" -> "English"
        "id" -> "Indonesian"
        "tl" -> "Tagalog"
        else -> tag.uppercase(Locale.ROOT)
    }

    private const val SAMPLE_CHARS = 1500
}
