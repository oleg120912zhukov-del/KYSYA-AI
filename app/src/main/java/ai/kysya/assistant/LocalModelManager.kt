package ai.kysya.assistant

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * Downloads the official Qwen GGUF model into app-specific storage.
 * Download is user-initiated; no background transfer starts automatically.
 */
object LocalModelManager {
    const val FILE_NAME = "qwen2.5-0.5b-instruct-q4_k_m.gguf"
    private const val MODEL_URL =
        "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf"

    fun modelFile(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE_NAME)

    fun isDownloaded(context: Context): Boolean =
        modelFile(context).let { it.exists() && it.length() > 400_000_000L }

    fun startDownload(context: Context): Long {
        val request = DownloadManager.Request(Uri.parse(MODEL_URL))
            .setTitle("KYSYA AI — языковая модель")
            .setDescription("Загрузка Qwen 0.5B (примерно 491 МБ)")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(false)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                FILE_NAME
            )
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return manager.enqueue(request)
    }
}
