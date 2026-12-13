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

    fun chooseStrategyCard(cards: List<Triple<String, String, Int>>, trump: String, callback: (String?) -> Unit) {
        Thread {
            val selected = try {
                val base = BuildConfig.API_BASE_URL.trim().trimEnd('/')
                require(base.isNotBlank()) { "آدرس سرور تنظیم نشده است." }
                val legalCards = JSONArray()
                cards.forEach { card ->
                    legalCards.put(JSONObject().apply {
                        put("code", card.first)
                        put("suit", card.second)
                        put("power", card.third)
                    })
                }
                val payload = JSONObject().apply {
                    put("legal_cards", legalCards)
                    put("trump", trump)
                }
                val connection = (URL("$base/api/v1/game/strategy").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 10000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(payload.toString()) }
                    val code = connection.responseCode
                    if (code !in 200..299) error("HTTP $code")
                    val response = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val codeText = response.optString("selected_card")
                    cards.firstOrNull { it.first == codeText }?.first
                } finally {
                    connection.disconnect()
                }
            } catch (_: Exception) {
                null
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post { callback(selected) }
        }.start()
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
