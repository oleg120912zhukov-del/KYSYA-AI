package ai.kysya.assistant

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Downloads Qwen and keeps the inference copy in Android's private internal storage.
 * Existing downloads in app-specific external storage are migrated without downloading again.
 */
object LocalModelManager {
    const val FILE_NAME = "qwen2.5-0.5b-instruct-q4_k_m.gguf"
    private const val MODEL_URL =
        "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf"
    private const val DOWNLOAD_TITLE = "KYSYA AI — языковая модель"
    private const val MIN_MODEL_SIZE = 400_000_000L

    private fun externalModelFile(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE_NAME)

    fun modelFile(context: Context): File =
        File(File(context.filesDir, "models"), FILE_NAME)

    fun isDownloaded(context: Context): Boolean {
        val privateFile = modelFile(context)
        val externalFile = externalModelFile(context)
        return (privateFile.exists() && privateFile.length() > MIN_MODEL_SIZE) ||
            (externalFile.exists() && externalFile.length() > MIN_MODEL_SIZE)
    }

    suspend fun prepareModelFile(context: Context): File = withContext(Dispatchers.IO) {
        val target = modelFile(context)
        if (target.exists() && target.length() > MIN_MODEL_SIZE) return@withContext target

        val source = externalModelFile(context)
        require(source.exists() && source.length() > MIN_MODEL_SIZE) {
            "Файл Qwen не найден или загружен не полностью."
        }

        target.parentFile?.mkdirs()
        val temporary = File(target.parentFile, "$FILE_NAME.copying")
        source.inputStream().buffered().use { input ->
            temporary.outputStream().buffered().use { output -> input.copyTo(output) }
        }
        check(temporary.length() == source.length()) { "Копия модели получилась неполной." }
        if (target.exists()) target.delete()
        check(temporary.renameTo(target)) { "Не удалось сохранить модель во внутреннюю память." }
        target
    }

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
        val privateFile = modelFile(context)
        if (privateFile.exists() && privateFile.length() > MIN_MODEL_SIZE) {
            return "Модель загружена во внутреннюю память. Движок подключается при первом сообщении."
        }
        val externalFile = externalModelFile(context)
        if (externalFile.exists() && externalFile.length() > MIN_MODEL_SIZE) {
            return "Модель загружена. При первом запуске она будет подготовлена во внутренней памяти."
        }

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
