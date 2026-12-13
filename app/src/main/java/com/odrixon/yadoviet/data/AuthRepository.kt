package com.odrixon.yadoviet.data

import android.content.Context
import android.util.Base64
import android.webkit.CookieManager
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

data class AuthUser(
    val id: Long,
    val email: String,
    val name: String?,
    val innName: String,
    val subdomain: String,
    val phoneNumber: String?
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: email

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("email", email).put("name", name)
        .put("innName", innName).put("subdomain", subdomain).put("phoneNumber", phoneNumber)

    companion object {
        fun fromJson(o: JSONObject) = AuthUser(
            id = o.optLong("id"),
            email = o.optString("email"),
            name = o.optString("name").takeIf { !o.isNull("name") && it.isNotEmpty() },
            innName = o.optString("innName"),
            subdomain = o.optString("subdomain"),
            phoneNumber = o.optString("phoneNumber").takeIf { !o.isNull("phoneNumber") && it.isNotEmpty() }
        )
    }
}

/**
 * Quản lý phiên đăng nhập:
 * - Access token (15 phút) giữ trong bộ nhớ.
 * - Refresh token (HttpOnly cookie, 60 ngày) nằm trong CookieManager → WebView dùng chung phiên.
 * - Tự refresh khi access token sắp hết hạn hoặc API trả 401 (chỉ 1 lần refresh tại một thời điểm,
 *   vì backend xoay vòng refresh token).
 */
object AuthRepository {
    private const val PREFS = "yadoviet_auth"
    private const val KEY_USER = "user"
    private const val KEY_REMEMBER = "remember"
    private const val EXPIRY_MARGIN_MS = 60_000L

    private lateinit var appContext: Context
    private val refreshMutex = Mutex()

    @Volatile private var accessToken: String? = null

    var currentUser: AuthUser? = null
        private set

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        currentUser = prefs().getString(KEY_USER, null)
            ?.let { runCatching { AuthUser.fromJson(JSONObject(it)) }.getOrNull() }
    }

    /** POST /auth/login — lưu access token, user; refresh_token được lưu tự động vào cookie. */
    suspend fun login(email: String, password: String, remember: Boolean): AuthUser {
        val res = ApiClient.post(
            "/auth/login",
            JSONObject().put("email", email.trim()).put("password", password)
        )
        val data = res.getJSONObject("data")
        accessToken = data.getString("accessToken")
        val user = AuthUser.fromJson(data.getJSONObject("user"))
        currentUser = user
        prefs().edit()
            .putString(KEY_USER, user.toJson().toString())
            .putBoolean(KEY_REMEMBER, remember)
            .apply()
        return user
    }

    /**
     * Khôi phục phiên khi mở app (dùng refresh token trong cookie).
     * Trả về false nếu chưa đăng nhập / không nhớ tài khoản / refresh token hết hạn.
     */
    suspend fun restoreSession(): Boolean {
        if (!prefs().getBoolean(KEY_REMEMBER, false) || !hasRefreshCookie()) {
            clearLocal()
            return false
        }
        return try {
            refreshAccessToken()
            true
        } catch (e: ApiException) {
            // 401: refresh token hết hạn/bị thu hồi → đăng nhập lại. Lỗi mạng: giữ phiên, thử lại sau.
            if (e.statusCode == 401) clearLocal()
            e.statusCode == 0 && currentUser != null
        }
    }

    /** Access token hợp lệ (tự refresh nếu sắp hết hạn). */
    suspend fun getValidAccessToken(): String {
        val token = accessToken
        if (token != null && !isExpiringSoon(token)) return token
        return refreshAccessToken(staleToken = token)
    }

    /** POST /auth/refresh — xoay refresh token (cookie) và lấy access token mới. */
    private suspend fun refreshAccessToken(staleToken: String? = accessToken): String =
        refreshMutex.withLock {
            // Một coroutine khác vừa refresh xong → dùng luôn token mới
            accessToken?.let { if (it != staleToken && !isExpiringSoon(it)) return it }
            val res = ApiClient.post("/auth/refresh", sendCookies = true)
            val token = res.getJSONObject("data").getString("accessToken")
            accessToken = token
            token
        }

    /** Gọi API cần đăng nhập; nếu 401 thì refresh 1 lần rồi gọi lại. */
    suspend fun <T> authorized(call: suspend (bearer: String) -> T): T {
        val token = getValidAccessToken()
        return try {
            call(token)
        } catch (e: ApiException) {
            if (e.statusCode != 401) throw e
            call(refreshAccessToken(staleToken = token))
        }
    }

    /** GET /auth/me — ví dụ gọi API có Bearer token. */
    suspend fun fetchProfile(): JSONObject = authorized { bearer ->
        ApiClient.get("/auth/me", bearer).optJSONObject("data") ?: JSONObject()
    }

    /** POST /auth/logout — thu hồi refresh token trên server, xóa phiên local (kể cả cookie WebView). */
    suspend fun logout() {
        runCatching { ApiClient.post("/auth/logout", sendCookies = true) }
        clearLocal()
    }

    private fun clearLocal() {
        BranchRepository.clear()
        accessToken = null
        currentUser = null
        prefs().edit().remove(KEY_USER).remove(KEY_REMEMBER).apply()
        // Xóa refresh_token để WebView cũng đăng xuất
        CookieManager.getInstance().setCookie(
            "${ApiConfig.API_BASE}/auth",
            "refresh_token=; Max-Age=0; Path=/${ApiConfig.API_BASE.substringAfter("://").substringAfter("/")}/auth"
        )
        CookieManager.getInstance().flush()
    }

    private fun hasRefreshCookie(): Boolean =
        CookieManager.getInstance().getCookie("${ApiConfig.API_BASE}/auth/refresh")
            ?.split(";")?.any { it.trim().startsWith("refresh_token=") && it.trim().length > "refresh_token=".length }
            ?: false

    /** Đọc `exp` trong JWT (không xác thực chữ ký — chỉ để biết khi nào cần refresh). */
    private fun isExpiringSoon(jwt: String): Boolean = runCatching {
        val payload = jwt.split(".")[1]
        val json = JSONObject(String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)))
        json.getLong("exp") * 1000 - System.currentTimeMillis() < EXPIRY_MARGIN_MS
    }.getOrDefault(true)

    private fun prefs() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
