package com.odrixon.yadoviet.data

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object ApiConfig {
    // Dev: điện thoại truy cập máy dev qua `adb reverse tcp:8000 tcp:8000`
    const val API_BASE = "http://localhost:8000/api/v1"

    // Origin web hợp lệ (CORS_ORIGIN của backend) — bắt buộc cho /auth/refresh và /auth/logout
    const val WEB_ORIGIN = "http://localhost:3000"
}

/** Lỗi trả về từ API, message lấy từ body chuẩn hóa của backend. */
class ApiException(
    val statusCode: Int,
    message: String,
    /** Mã lỗi nghiệp vụ trong trường `error` (vd: EMAIL_NOT_VERIFIED). */
    val errorCode: String? = null,
    /** Dữ liệu kèm lỗi (trường `data`), vd: registrationId để xác minh email. */
    val data: JSONObject? = null
) : Exception(message)

/**
 * HTTP client tối giản (HttpURLConnection + org.json).
 * Cookie (refresh_token HttpOnly) được lưu chung trong CookieManager của WebView,
 * nên native và các trang web nhúng dùng chung một phiên đăng nhập.
 */
object ApiClient {

    suspend fun post(
        path: String,
        body: JSONObject? = null,
        bearer: String? = null,
        sendCookies: Boolean = false
    ): JSONObject = request("POST", path, body, bearer, sendCookies)

    suspend fun get(path: String, bearer: String? = null): JSONObject =
        request("GET", path, null, bearer, sendCookies = false)

    private suspend fun request(
        method: String,
        path: String,
        body: JSONObject?,
        bearer: String?,
        sendCookies: Boolean
    ): JSONObject = withContext(Dispatchers.IO) {
        val url = ApiConfig.API_BASE + path
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Origin", ApiConfig.WEB_ORIGIN)
            bearer?.let { setRequestProperty("Authorization", "Bearer $it") }
            if (sendCookies) {
                CookieManager.getInstance().getCookie(url)?.let { setRequestProperty("Cookie", it) }
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        try {
            if (body != null) {
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = conn.responseCode
            saveCookies(url, conn)

            val text = (if (status in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                .orEmpty()
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }

            if (status !in 200..299) {
                throw ApiException(
                    status,
                    readMessage(json) ?: defaultMessage(status),
                    json.optString("error").takeIf { it.isNotBlank() },
                    json.optJSONObject("data")
                )
            }
            json
        } catch (e: IOException) {
            throw ApiException(0, "Không thể kết nối máy chủ. Vui lòng kiểm tra mạng và thử lại.")
        } finally {
            conn.disconnect()
        }
    }

    /** Lưu Set-Cookie (refresh_token) vào CookieManager dùng chung với WebView. */
    private fun saveCookies(url: String, conn: HttpURLConnection) {
        val cookies = conn.headerFields
            .filterKeys { it != null && it.equals("Set-Cookie", ignoreCase = true) }
            .values.flatten()
        if (cookies.isEmpty()) return
        val manager = CookieManager.getInstance()
        cookies.forEach { manager.setCookie(url, it) }
        manager.flush()
    }

    private fun readMessage(json: JSONObject): String? = when (val m = json.opt("message")) {
        is String -> m
        is JSONArray -> (0 until m.length()).joinToString("\n") { m.optString(it) }
        else -> null
    }?.takeIf { it.isNotBlank() }

    private fun defaultMessage(status: Int) = when (status) {
        401 -> "Phiên đăng nhập không hợp lệ"
        403 -> "Bạn không có quyền thực hiện thao tác này"
        429 -> "Bạn thao tác quá nhanh. Vui lòng thử lại sau."
        in 500..599 -> "Máy chủ đang gặp sự cố. Vui lòng thử lại sau."
        else -> "Đã xảy ra lỗi ($status)"
    }
}
