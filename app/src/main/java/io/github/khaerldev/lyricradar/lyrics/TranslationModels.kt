package io.github.khaerldev.lyricradar.lyrics

import android.content.Context
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Translation language models are ~30 MB each and live in app-private storage
 * until something deletes them. Nothing else in the app gets that big, so this
 * is the one place that decides when they go away:
 *
 *  - the user presses "Clear lyrics cache";
 *  - or the app is opened and the last cleanup is more than a day old.
 *
 * Re-downloading a model costs ~30 MB once, which is the price of an app that
 * does not silently grow to hundreds of megabytes.
 */
object TranslationModels {

    private const val PREFS = "lyricradar.models"
    private const val KEY_LAST_PRUNE = "last_prune_ms"
    private val MAX_AGE_MS = TimeUnit.HOURS.toMillis(24)

    private fun manager() = RemoteModelManager.getInstance()

    /** All downloaded language models, newest API form. */
    suspend fun downloaded(context: Context): List<TranslateRemoteModel> = runCatching {
        manager().getDownloadedModels(TranslateRemoteModel::class.java).await().toList()
    }.getOrDefault(emptyList())

    suspend fun deleteAll(context: Context): Int {
        var removed = 0
        for (model in downloaded(context)) {
            val ok = runCatching { manager().deleteDownloadedModel(model).await() }.isSuccess
            if (ok) removed++
        }
        prefs(context).edit().putLong(KEY_LAST_PRUNE, System.currentTimeMillis()).apply()
        return removed
    }

    /**
     * Called once when the app starts. Models older than a day are removed so
     * storage cannot creep up while the app sits unused.
     */
    suspend fun pruneIfStale(context: Context) {
        val prefs = prefs(context)
        val last = prefs.getLong(KEY_LAST_PRUNE, 0L)
        val now = System.currentTimeMillis()
        if (last != 0L && now - last < MAX_AGE_MS) return

        val hadModels = downloaded(context).isNotEmpty()
        if (hadModels) deleteAll(context)
        prefs.edit().putLong(KEY_LAST_PRUNE, now).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
