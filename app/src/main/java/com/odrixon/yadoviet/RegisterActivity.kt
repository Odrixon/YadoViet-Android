package com.odrixon.yadoviet

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.odrixon.yadoviet.ui.screens.PendingVerification
import com.odrixon.yadoviet.ui.screens.RegisterScreen
import com.odrixon.yadoviet.ui.theme.YadoVietTheme
import com.odrixon.yadoviet.utils.finishNoAnimation
import com.odrixon.yadoviet.utils.startActivityAndFinishNoAnimation
import com.odrixon.yadoviet.utils.startActivityNoAnimation

class RegisterActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Từ màn Đăng nhập: email chưa xác minh → mở thẳng bước nhập mã
        val pending = intent.getStringExtra("EXTRA_REGISTRATION_ID")?.let { id ->
            PendingVerification(
                registrationId = id,
                email = intent.getStringExtra("EXTRA_EMAIL").orEmpty(),
                expiresIn = intent.getIntExtra("EXTRA_EXPIRES_IN", 0),
                resendIn = intent.getIntExtra("EXTRA_RESEND_IN", 0)
            )
        }

        setContent {
            YadoVietTheme {
                RegisterScreen(
                    initialPending = pending,
                    onBackClick = {
                        finishNoAnimation()
                    },
                    onLoginClick = {
                        startActivityAndFinishNoAnimation<LoginActivity>()
                    },
                    onGoogleClick = {
                        // Cùng luồng Google như màn Đăng nhập (Custom Tab + deep link → trang chủ)
                        startActivityNoAnimation<GoogleLoginActivity>()
                    },
                    onRegisterSuccess = {
                        // Đã xác minh email → tài khoản tạo xong và đã đăng nhập (giống web) → vào thẳng trang chủ
                        Toast.makeText(this, "Đăng ký thành công!", Toast.LENGTH_SHORT).show()
                        // Trang chủ tự mở "Danh sách Cơ sở" khi tài khoản chưa có cơ sở nào
                        startActivityAndFinishNoAnimation<MainActivity> {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        }
                    }
                )
            }
        }
    }
}
