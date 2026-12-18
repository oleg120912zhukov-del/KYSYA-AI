package ai.kysya.assistant

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Бесплатный офлайн-обработчик базовых команд.
 * Он не отправляет сообщения или данные на сервер.
 */
object LocalAssistant {
    fun isDeviceCommand(raw: String): Boolean {
        val text = raw.trim().lowercase(Locale("ru", "RU"))
        return text.contains("который час") || text == "время" || text.contains("скажи время") ||
            text.contains("какое сегодня число") || text == "дата" || text.contains("сегодняшняя дата") ||
            text.contains("настройки wi") || text.contains("настройки вай") || text.contains("вайфай") ||
            text.contains("bluetooth") || text.contains("блютуз") ||
            text.contains("настройки телефона") || text == "открой настройки" ||
            text.contains("будильник") || text.contains("таймер") ||
            text.contains("позвони") || text.contains("набери номер") ||
            text.contains("открой телефон") || text.contains("номеронабиратель") ||
            text.contains("открой камеру") || text == "камера"
    }

    fun respond(context: Context, raw: String): String {
        val text = raw.trim().lowercase(Locale("ru", "RU"))
        return try {
            when {
                text.contains("который час") || text == "время" || text.contains("скажи время") ->
                    "Сейчас ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}."
                text.contains("какое сегодня число") || text == "дата" || text.contains("сегодняшняя дата") ->
                    "Сегодня ${SimpleDateFormat("d MMMM yyyy", Locale("ru", "RU")).format(Date())}."
                text.contains("настройки wi") || text.contains("настройки вай") || text.contains("вайфай") ->
                    open(context, Intent(Settings.ACTION_WIFI_SETTINGS), "Открываю настройки Wi-Fi.")
                text.contains("bluetooth") || text.contains("блютуз") ->
                    open(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Открываю настройки Bluetooth.")
                text.contains("настройки телефона") || text == "открой настройки" ->
                    open(context, Intent(Settings.ACTION_SETTINGS), "Открываю настройки телефона.")
                text.contains("будильник") ->
                    open(context, Intent(AlarmClock.ACTION_SHOW_ALARMS), "Открываю будильники.")
                text.contains("таймер") ->
                    open(context, Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, 60), "Открываю таймер. При необходимости измени длительность перед запуском.")
                text.contains("позвони") || text.contains("набери номер") ->
                    "Я могу открыть номеронабиратель, но не буду совершать звонок без твоего отдельного действия."
                text.contains("открой телефон") || text.contains("номеронабиратель") ->
                    open(context, Intent(Intent.ACTION_DIAL), "Открываю номеронабиратель.")
                text.contains("открой камеру") || text == "камера" ->
                    open(context, Intent("android.media.action.IMAGE_CAPTURE"), "Открываю камеру. Съёмка не запускается автоматически.")
                text.contains("привет") || text == "здравствуй" ->
                    "Привет! Я работаю локально и пока умею выполнять базовые команды."
                text.contains("что ты умеешь") || text.contains("помощь") ->
                    "Пока доступны команды: время, дата, открыть настройки, Wi-Fi, Bluetooth, будильник, таймер, номеронабиратель и камера. Полноценную локальную нейросеть подключим отдельно."
                else ->
                    "Пока я не умею свободно рассуждать: локальная языковая модель ещё не подключена. Попробуй сказать «который час», «открой настройки» или «открой Wi-Fi»."
            }
        } catch (_: Exception) {
            "Не удалось выполнить команду. Возможно, на устройстве нет подходящего приложения."
        }
    }

    private fun open(context: Context, intent: Intent, success: String): String {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            success
        } else {
            "На устройстве не найдено приложение для этой команды."
        }
    }
}
