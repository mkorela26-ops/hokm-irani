package ir.hokm.irani

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.UUID

/**
 * Small REST client for Supabase Auth and the private-lobby Edge Function.
 * The publishable key is public by design; no service-role credential belongs here.
 */
internal data class OnlineRealtimeCredentials(
    val accessToken: String,
    val userId: String,
    val displayName: String
)

internal class OnlineLobbyClient(context: Context) {
    private val preferences = context.getSharedPreferences("hokm_online_session", Context.MODE_PRIVATE)
    private val worker = Executors.newSingleThreadExecutor()
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    fun hasSession(): Boolean {
        val accessToken = preferences.getString("access_token", null)
        if (accessToken.isNullOrBlank()) return false
        val refreshToken = preferences.getString("refresh_token", null)
        val expiresAt = preferences.getLong("expires_at", 0L)
        val stillValid = expiresAt > System.currentTimeMillis() / 1000L + 60L
        return stillValid || !refreshToken.isNullOrBlank()
    }

    fun displayName(fallback: String): String =
        preferences.getString("display_name", fallback)?.trim()?.takeIf { it.isNotBlank() } ?: fallback

    @Synchronized
    internal fun realtimeCredentials(): OnlineRealtimeCredentials {
        val token = currentAccessToken()
        val id = preferences.getString("user_id", null).orEmpty()
        val name = preferences.getString("display_name", "بازیکن").orEmpty()
        return OnlineRealtimeCredentials(token, id, name)
    }

    internal fun realtimeWebSocketUrl(): String =
        baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")

    internal fun realtimePublishableKey(): String = publishableKey

    fun signIn(email: String, password: String, callback: (Result<JSONObject>) -> Unit) {
        runRequest(callback) {
            val response = request(
                "POST", "/auth/v1/token?grant_type=password",
                JSONObject().put("email", email.trim()).put("password", password),
                null
            )
            saveSession(response)
            response
        }
    }

    fun signUp(email: String, password: String, displayName: String, callback: (Result<JSONObject>) -> Unit) {
        runRequest(callback) {
            val metadata = JSONObject().put("display_name", displayName.trim().take(24))
            val response = request(
                "POST", "/auth/v1/signup",
                JSONObject().put("email", email.trim()).put("password", password).put("data", metadata),
                null
            )
            preferences.edit().putString("display_name", displayName.trim().take(24)).apply()
            if (response.has("access_token")) saveSession(response)
            response
        }
    }

    fun sendOtp(identifier: String, isPhone: Boolean, displayName: String, callback: (Result<JSONObject>) -> Unit) {
        runRequest(callback) {
            val metadata = JSONObject().put("display_name", displayName.trim().take(24))
            val body = JSONObject().put("data", metadata).put("create_user", true)
            if (isPhone) body.put("phone", identifier.trim()) else body.put("email", identifier.trim())
            val response = request("POST", "/auth/v1/otp", body, null)
            preferences.edit().putString("display_name", displayName.trim().take(24)).apply()
            response
        }
    }

    fun verifyOtp(identifier: String, isPhone: Boolean, token: String, callback: (Result<JSONObject>) -> Unit) {
        runRequest(callback) {
            val body = JSONObject()
                .put(if (isPhone) "phone" else "email", identifier.trim())
                .put("token", token.trim())
                .put("type", if (isPhone) "sms" else "email")
            val response = request("POST", "/auth/v1/verify", body, null)
            saveSession(response)
            response
        }
    }

    fun createRoom(displayName: String, matchLength: Int, callback: (Result<JSONObject>) -> Unit) {
        lobbyRequest(JSONObject()
            .put("action", "create")
            .put("display_name", displayName)
            .put("match_length", matchLength), callback)
    }

    fun joinRoom(displayName: String, roomCode: String, callback: (Result<JSONObject>) -> Unit) {
        lobbyRequest(JSONObject()
            .put("action", "join")
            .put("display_name", displayName)
            .put("room_code", roomCode.trim().uppercase()), callback)
    }

    fun lookupRoom(roomCode: String, callback: (Result<JSONObject>) -> Unit) {
        lobbyRequest(JSONObject()
            .put("action", "lookup")
            .put("room_code", roomCode.trim().uppercase()), callback)
    }

    fun privateGame(
        action: String,
        matchId: String,
        commandId: String? = null,
        expectedRevision: Long? = null,
        payload: JSONObject = JSONObject(),
        callback: (Result<JSONObject>) -> Unit
    ) {
        val body = JSONObject().put("action", action).put("match_id", matchId)
        if (commandId != null) body.put("command_id", commandId)
        if (expectedRevision != null) body.put("expected_revision", expectedRevision)
        body.put("payload", payload)
        runRequest(callback) {
            request("POST", "/functions/v1/private-game", body, currentAccessToken())
        }
    }

    fun newGameCommandId(): String = UUID.randomUUID().toString()

    fun signOut() {
        val token = preferences.getString("access_token", null)
        worker.execute {
            try {
                if (!token.isNullOrBlank()) request("POST", "/auth/v1/logout", JSONObject(), token)
            } catch (_: Exception) {
                // Local credentials are cleared even if the device is offline.
            } finally {
                preferences.edit().clear().apply()
            }
        }
    }

    private fun lobbyRequest(body: JSONObject, callback: (Result<JSONObject>) -> Unit) {
        runRequest(callback) {
            val token = currentAccessToken()
            val response = request("POST", "/functions/v1/private-lobby", body, token)
            response.optJSONObject("room") ?: throw IllegalStateException(
                response.optString("error").ifBlank { "پاسخ سرور نامعتبر است" }
            )
        }
    }

    private fun currentAccessToken(): String {
        val token = preferences.getString("access_token", null)
            ?: throw IllegalStateException("ابتدا وارد حساب کاربری شوید")
        val expiresAt = preferences.getLong("expires_at", 0L)
        if (expiresAt > System.currentTimeMillis() / 1000L + 60L) return token

        val refresh = preferences.getString("refresh_token", null)
            ?: throw IllegalStateException("نشست شما منقضی شده است؛ دوباره وارد شوید")
        val refreshed = request(
            "POST", "/auth/v1/token?grant_type=refresh_token",
            JSONObject().put("refresh_token", refresh), null
        )
        saveSession(refreshed)
        return refreshed.optString("access_token").takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("تمدید نشست ناموفق بود")
    }

    private fun saveSession(response: JSONObject) {
        val access = response.optString("access_token")
        if (access.isBlank()) return
        val refresh = response.optString("refresh_token")
        val expiresIn = response.optLong("expires_in", 3600L)
        val metadataName = response.optJSONObject("user")
            ?.optJSONObject("user_metadata")?.optString("display_name").orEmpty()
        val editor = preferences.edit()
            .putString("access_token", access)
            .putString("refresh_token", refresh)
            .putLong("expires_at", System.currentTimeMillis() / 1000L + expiresIn)
            .putString("user_id", response.optJSONObject("user")?.optString("id"))
        if (metadataName.isNotBlank()) editor.putString("display_name", metadataName.take(24))
        editor.apply()
    }

    private fun runRequest(callback: (Result<JSONObject>) -> Unit, action: () -> JSONObject) {
        worker.execute {
            val result = runCatching { action() }
            callback(result)
        }
    }

    private fun request(method: String, path: String, body: JSONObject, accessToken: String?): JSONObject {
        if (baseUrl.isBlank() || publishableKey.isBlank()) {
            throw IllegalStateException("تنظیمات اتصال آنلاین هنوز در نسخه نصب‌شده ثبت نشده است")
        }
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12000
            readTimeout = 15000
            doInput = true
            setRequestProperty("apikey", publishableKey)
            setRequestProperty("Content-Type", "application/json")
            if (accessToken != null) setRequestProperty("Authorization", "Bearer $accessToken")
            if (method != "GET") doOutput = true
        }
        try {
            if (method != "GET") connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = if (raw.isBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (status !in 200..299) {
                if (json.optString("error_code") == "phone_provider_disabled") {
                    throw IllegalStateException(
                        "ارسال پیامک هنوز روی سرور فعال نشده است؛ فعلاً از روش ایمیل استفاده کنید. برای فعال‌سازی پیامک باید سرویس‌دهنده پیامک در پنل سرور تنظیم شود."
                    )
                }
                val message = json.optString("error").ifBlank {
                    json.optString("msg").ifBlank { json.optString("message") }
                }
                throw IllegalStateException(message.ifBlank { "خطای ارتباط با سرور ($status)" })
            }
            return json
        } finally {
            connection.disconnect()
        }
    }
}
