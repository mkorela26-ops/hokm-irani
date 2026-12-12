package ir.hokm.irani

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object BackendApi {
    fun checkAIStatus(callback: (String) -> Unit) {
        val base = BuildConfig.API_BASE_URL.trim().trimEnd('/')
        if (base.isBlank()) {
            callback("آدرس سرور تنظیم نشده است.")
            return
        }
        Thread {
            val result = try {
                val connection = (URL("$base/api/v1/ai/status").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) {
                        "سرور پاسخ نامعتبر داد: HTTP $code"
                    } else {
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        if (json.optBoolean("model_connected", false)) {
                            "مدل هوش مصنوعی متصل است."
                        } else {
                            "سرور در دسترس است، اما مدل هوش مصنوعی هنوز متصل نیست."
                        }
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (e: Exception) {
                "ارتباط با سرور برقرار نشد: ${e.localizedMessage ?: "خطای شبکه"}"
            }
            callback(result)
        }.start()
    }
}
