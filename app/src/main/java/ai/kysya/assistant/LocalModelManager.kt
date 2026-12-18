package ai.kysya.assistant

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * User-controlled downloader for the optional Qwen GGUF model.
 * This class downloads the model only; inference is not implemented yet.
 */
object LocalModelManager {
    const val FILE_NAME = "qwen2.5-0.5b-instruct-q4_k_m.gguf"
    private const val MODEL_URL =
        "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf"
    private const val DOWNLOAD_TITLE = "KYSYA AI — языковая модель"

    fun modelFile(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE_NAME)

    fun isDownloaded(context: Context): Boolean =
        modelFile(context).let { it.exists() && it.length() > 400_000_000L }

    fun startDownload(context: Context): Long {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        if (isDownloaded(context)) return -1L
        if (currentStatus(context).startsWith("Загрузка уже")) return -1L

        val request = DownloadManager.Request(Uri.parse(MODEL_URL))
            .setTitle(DOWNLOAD_TITLE)
            .setDescription("Загрузка Qwen 0.5B (около 491 МБ)")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(false)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                FILE_NAME
            )
        return manager.enqueue(request)
    }

    fun currentStatus(context: Context): String {
        if (isDownloaded(context)) return "Модель загружена. Движок подключается при первом сообщении в чате."
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query())
        cursor.use {
            val titleIndex = it.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusIndex = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val downloadedIndex = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalIndex = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (it.moveToNext()) {
                if (titleIndex < 0 || it.getString(titleIndex) != DOWNLOAD_TITLE) continue
                val status = it.getInt(statusIndex)
                val downloaded = if (downloadedIndex >= 0) it.getLong(downloadedIndex) else 0L
                val total = if (totalIndex >= 0) it.getLong(totalIndex) else -1L
                return when (status) {
                    DownloadManager.STATUS_PENDING, DownloadManager.STATUS_RUNNING,
                    DownloadManager.STATUS_PAUSED -> {
                        val progress = if (total > 0) (downloaded * 100 / total).toInt() else 0
                        "Загрузка уже выполняется: $progress%."
                    }
                    DownloadManager.STATUS_SUCCESSFUL -> "Файл получен, но проверка модели не пройдена. Попробуй загрузить заново."
                    DownloadManager.STATUS_FAILED -> "Загрузка не удалась. Проверь интернет и свободную память."
                    else -> "Состояние загрузки неизвестно."
                }
            }
        }
        return "Модель ещё не загружена. Нажми кнопку загрузки."
    }
}
