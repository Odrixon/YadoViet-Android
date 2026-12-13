package com.odrixon.yadoviet

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.odrixon.yadoviet.data.ApiConfig
import com.odrixon.yadoviet.data.ApiException
import com.odrixon.yadoviet.data.AuthRepository
import com.odrixon.yadoviet.ui.screens.GoogleRegisterWebScreen
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.YadoVietTheme
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Đăng nhập Google chuẩn cho app native: Chrome Custom Tab + deep link + PKCE.
 * 1. Tạo verifier ngẫu nhiên, mở `/auth/google?client=app&challenge=SHA256(verifier)` trong Custom Tab.
 * 2. Backend xác thực Google xong → chuyển về `yadoviet://auth/google?code=...` (hoặc `error=...`).
 * 3. App đổi code + verifier lấy phiên (`/auth/google/app/exchange`). Tài khoản mới → hiện form
 *    hoàn tất đăng ký của web (cookie phiên đăng ký đã được ghi vào CookieManager dùng chung).
 */
class GoogleLoginActivity : ComponentActivity() {

    private var waitingForTab = false
    private var handlingResult = false
    private var showRegisterForm by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            YadoVietTheme {
                if (showRegisterForm) {
                    GoogleRegisterWebScreen(
                        url = "${ApiConfig.WEB_ORIGIN}/auth/google?mode=register",
                        onClose = { finishCancelled() },
                        onCompleted = ::completeFromWeb
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BrandPrimary, modifier = Modifier.size(32.dp))
                    }
                }
            }
        }

        if (intent?.data != null) handleRedirect(intent.data!!)
        else if (savedInstanceState == null) openGoogleTab()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let(::handleRedirect)
    }

    override fun onPause() {
        super.onPause()
        if (!handlingResult && !showRegisterForm) waitingForTab = true
    }

    override fun onResume() {
        super.onResume()
        // Quay lại từ Custom Tab mà không có kết quả (người dùng đóng tab) → hủy
        if (waitingForTab && !handlingResult && !showRegisterForm) finishCancelled()
    }

    private fun openGoogleTab() {
        val verifier = Base64.encodeToString(
            ByteArray(32).also { SecureRandom().nextBytes(it) },
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        prefs().edit().putString(KEY_VERIFIER, verifier).apply()
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val url = Uri.parse("${ApiConfig.API_BASE}/auth/google").buildUpon()
            .appendQueryParameter("client", "app")
            .appendQueryParameter("challenge", challenge)
            .build()

        val toolbar = CustomTabColorSchemeParams.Builder().setToolbarColor(android.graphics.Color.WHITE).build()
        try {
            CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(toolbar)
                .setShowTitle(true)
                .build()
                .launchUrl(this, url)
        } catch (e: Exception) {
            Toast.makeText(this, "Không mở được trình duyệt để đăng nhập Google", Toast.LENGTH_LONG).show()
            finishCancelled()
        }
    }

    private fun handleRedirect(uri: Uri) {
        if (uri.scheme != "yadoviet" || uri.host != "auth") return
        handlingResult = true
        val error = uri.getQueryParameter("error")
        val code = uri.getQueryParameter("code")
        val verifier = prefs().getString(KEY_VERIFIER, null)
        prefs().edit().remove(KEY_VERIFIER).apply()
        if (error != null || code == null || verifier == null) {
            Toast.makeText(this, error ?: "Không thể đăng nhập bằng Google", Toast.LENGTH_LONG).show()
            finishCancelled()
            return
        }
        lifecycleScope.launch {
            try {
                if (AuthRepository.exchangeGoogleCode(code, verifier)) finishSuccess()
                else showRegisterForm = true // tài khoản Google mới → form tên nhà trọ / tên miền của web
            } catch (e: ApiException) {
                Toast.makeText(this@GoogleLoginActivity, e.message, Toast.LENGTH_LONG).show()
                finishCancelled()
            }
        }
    }

    /** Form đăng ký trên web đã hoàn tất (web chuyển sang /manage) → lấy phiên từ cookie dùng chung. */
    private fun completeFromWeb() {
        lifecycleScope.launch {
            try {
                AuthRepository.completeWebLogin()
                finishSuccess()
            } catch (e: ApiException) {
                Toast.makeText(this@GoogleLoginActivity, e.message, Toast.LENGTH_LONG).show()
                finishCancelled()
            }
        }
    }

    private fun finishSuccess() {
        // Mở trang chủ, xóa các màn đăng nhập phía sau
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
        overridePendingTransition(0, 0)
    }

    private fun finishCancelled() {
        finish()
        overridePendingTransition(0, 0)
    }

    private fun prefs() = getSharedPreferences("yadoviet_google_login", MODE_PRIVATE)

    private companion object {
        const val KEY_VERIFIER = "pkce_verifier"
    }
}
