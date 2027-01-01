package dev.hridaya.kubenexus.presentation.common.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.presentation.common.AppMessenger
import dev.hridaya.kubenexus.presentation.common.share.LogExporter.EXPORT_MAX_AGE_MS
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Exports logs as shared files and copies them to the clipboard.
 */
object LogExporter {

    /** Exports older than this are deleted before a new one is written. */
    private const val EXPORT_MAX_AGE_MS = 60 * 60 * 1000L

    private const val MAX_FILE_NAME_LENGTH = 120

    /**
     * Writes logs to a file in the app's cache directory and shares it as an actual file
     * attachment via Android's share sheet and [FileProvider].
     *
     * The file is written on [ioDispatcher], never the main thread, and earlier exports are
     * pruned so the cache does not accumulate copies of pod logs.
     */
    suspend fun shareAsFile(
        context: Context,
        messenger: AppMessenger,
        content: String,
        filename: String = "pod.log",
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) {
        if (content.isBlank()) {
            messenger.show(context.getString(R.string.common_no_logs_to_export))
            return
        }

        val safeName = safeFileName(filename)
        runCatching {
            val logFile = withContext(ioDispatcher) {
                val logsDir = File(context.cacheDir, "logs").apply { mkdirs() }
                pruneExports(logsDir, System.currentTimeMillis())
                File(logsDir, safeName).apply {
                    writeText(
                        LogSanitizer.sanitize(content),
                        Charsets.UTF_8,
                    )
                }
            }

            val fileUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                logFile,
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                putExtra(Intent.EXTRA_SUBJECT, safeName)
                putExtra(Intent.EXTRA_TITLE, safeName)
                clipData = ClipData.newUri(context.contentResolver, safeName, fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(
                sendIntent,
                context.getString(R.string.common_export_logs_with_count, safeName),
            ).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        }.onFailure { cause ->
            if (cause is CancellationException || cause !is Exception) throw cause
            messenger.show(
                context.getString(
                    R.string.common_failed_to_export_log_file,
                    cause.localizedMessage ?: cause.message,
                ),
                long = true,
            )
        }
    }

    /** Copies the link of an upload and offers to share it. */
    fun shareLink(context: Context, messenger: AppMessenger, url: String, subject: String) {
        copyToClipboard(context, messenger, url, context.getString(R.string.common_pastebin_url), sensitive = false)
        messenger.show(context.getString(R.string.common_uploaded_link_copied, url), long = true)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, url)
        }
        context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.common_share_log_link)))
    }

    /**
     * Reduces [filename] to a flat, safe name inside the exports directory, so a pod or
     * container name can never introduce a path separator or a hidden or empty name.
     */
    internal fun safeFileName(filename: String): String {
        val cleaned = filename.replace(Regex("[^A-Za-z0-9._-]"), "-").trimStart('.', '-')
        return cleaned.ifEmpty { "logs.log" }.take(MAX_FILE_NAME_LENGTH)
    }

    /** Deletes exports older than [EXPORT_MAX_AGE_MS]; a share target may still be reading newer ones. */
    internal fun pruneExports(logsDir: File, nowMs: Long) {
        logsDir.listFiles()?.forEach { file ->
            if (file.isFile && nowMs - file.lastModified() > EXPORT_MAX_AGE_MS) {
                file.delete()
            }
        }
    }

    /**
     * Copies [text] to the clipboard. Logs are treated as [sensitive] unless the caller says
     * otherwise, so the system clipboard preview does not show them.
     */
    fun copyToClipboard(
        context: Context,
        messenger: AppMessenger,
        text: String,
        label: String = context.getString(R.string.common_logs),
        sensitive: Boolean = true,
    ) {
        if (!AppClipboard.copy(context, label, text, sensitive)) {
            messenger.show(context.getString(R.string.common_too_much_to_copy), long = true)
        }
    }
}
