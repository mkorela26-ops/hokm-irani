package ir.hokm.irani

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object BackendApi {
    private fun getJson(path: String): JSONObject {
        val base = BuildConfig.API_BASE_URL.trim().trimEnd('/')
        require(base.isNotBlank()) { "آدرس سرور تنظیم نشده است." }
        val connection = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    fun checkAIStatus(callback: (String) -> Unit) {
        Thread {
            val result = try {
                val health = getJson("/health")
                if (health.optString("status") != "ok") {
                    "سرور پاسخ داد، اما وضعیت سلامت آن تأیید نشد."
                } else {
                    val ai = getJson("/api/v1/ai/status")
                    if (ai.optBoolean("model_connected", false)) {
                        "سرور فعال است و مدل هوش مصنوعی متصل است."
                    } else {
                        "سرور فعال است؛ اما مدل هوش مصنوعی هنوز متصل نیست."
                    }
                }
            } catch (e: Exception) {
                "اتصال به سرور تأیید نشد: ${e.localizedMessage ?: "خطای شبکه"}"
            }
            callback(result)
        }.start()
    }
}
