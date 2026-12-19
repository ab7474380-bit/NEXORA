package com.nexora.app

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object SupabaseApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private var appContext: Context? = null

    fun init(context: Context) { appContext = context.applicationContext }

    private fun prefs() = EncryptedSharedPreferences.create(
        appContext ?: throw IllegalStateException("لم يتم تهيئة التخزين الآمن"),
        "nexora_secure_session",
        MasterKey.Builder(appContext!!).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun configCheck() {
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            throw IllegalStateException("لم يتم ربط قاعدة البيانات بعد. أكمل إعداد Supabase أولاً.")
        }
    }

    private fun request(path: String, method: String, body: JSONObject? = null, token: String? = null): JSONObject {
        configCheck()
        val url = BuildConfig.SUPABASE_URL.trimEnd('/') + path
        val builder = Request.Builder().url(url)
            .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
            .addHeader("Accept", "application/json")
        if (token != null) builder.addHeader("Authorization", "Bearer $token")
        else builder.addHeader("Authorization", "Bearer ${BuildConfig.SUPABASE_ANON_KEY}")
        when (method) {
            "POST" -> builder.post((body ?: JSONObject()).toString().toRequestBody(jsonType))
            "PATCH" -> builder.patch((body ?: JSONObject()).toString().toRequestBody(jsonType))
            else -> builder.get()
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = try { JSONObject(raw).optString("msg").ifBlank { JSONObject(raw).optString("message") } } catch (_: Exception) { raw }
                throw IOException(detail.ifBlank { "فشل الاتصال بالخادم (${response.code})" })
            }
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    private fun emailFor(username: String) = "$username@accounts.nexora.invalid"

    suspend fun register(username: String, password: String, displayName: String): String = withContext(Dispatchers.IO) {
        validate(username, password)
        val auth = JSONObject().put("email", emailFor(username)).put("password", password)
        val result = request("/auth/v1/signup", "POST", auth)
        val token = result.optString("access_token")
        val user = result.optJSONObject("user") ?: result
        val id = user.optString("id")
        if (token.isBlank() || id.isBlank()) {
            throw IOException("تم إنشاء الطلب، لكن الخادم لم يُرجع جلسة دخول. عطّل تأكيد البريد في إعدادات Supabase لأن التسجيل هنا باسم مستخدم فقط.")
        }
        prefs().edit().putString("access_token", token).putString("user_id", id).putString("username", username).apply()
        val profile = JSONObject()
            .put("id", id)
            .put("username", username)
            .put("display_name", displayName.ifBlank { username })
            .put("bio", "")
        request("/rest/v1/profiles", "POST", profile, token)
        username
    }

    suspend fun login(username: String, password: String): String = withContext(Dispatchers.IO) {
        validate(username, password)
        val auth = JSONObject().put("email", emailFor(username)).put("password", password)
        val result = request("/auth/v1/token?grant_type=password", "POST", auth)
        val token = result.optString("access_token")
        if (token.isBlank()) throw IOException("لم يتم استلام جلسة دخول.")
        prefs().edit().putString("access_token", token)
            .putString("user_id", result.optJSONObject("user")?.optString("id").orEmpty())
            .putString("username", username).apply()
        username
    }

    suspend fun updateProfile(displayName: String, bio: String) = withContext(Dispatchers.IO) {
        val token = prefs().getString("access_token", null) ?: throw IOException("انتهت الجلسة. سجّل الدخول مجدداً.")
        val id = prefs().getString("user_id", null) ?: throw IOException("لم يتم العثور على الحساب.")
        val body = JSONObject().put("display_name", displayName).put("bio", bio)
        request("/rest/v1/profiles?id=eq.$id", "PATCH", body, token)
    }

    fun clearSession() { prefs().edit().clear().apply() }

    private fun validate(username: String, password: String) {
        if (!username.matches(Regex("[a-z0-9_]{3,24}"))) {
            throw IllegalArgumentException("اسم المستخدم يجب أن يكون من 3 إلى 24 حرفاً إنجليزياً صغيراً أو رقماً أو _")
        }
        if (password.length < 8) throw IllegalArgumentException("كلمة المرور يجب ألا تقل عن 8 أحرف.")
    }
}
