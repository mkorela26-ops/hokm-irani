package ir.hokm.irani

import java.net.HttpURLConnection
import java.net.URL

object BackendApi {
    fun checkHealth(callback: (String) -> Unit) {
        val base = BuildConfig.API_BASE_URL.trim().trimEnd('/')
        if (base.isBlank()) {
            callback("سرور هنوز منتشر نشده؛ آدرس API پس از استقرار تنظیم می‌شود.")
            return
        }
        Thread {
            val result = try {
                val connection = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val code = connection.responseCode
                connection.disconnect()
                if (code in 200..299) "اتصال به سرور برقرار است."
                else "سرور پاسخ نامعتبر داد: HTTP $code"
            } catch (e: Exception) {
                "اتصال برقرار نشد: ${e.localizedMessage ?: "خطای شبکه"}"
            }
            callback(result)
        }.start()
    }
}
