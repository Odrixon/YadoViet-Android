package com.odrixon.yadoviet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.odrixon.yadoviet.data.AuthRepository
import com.odrixon.yadoviet.ui.screens.SplashLoadingScreen
import com.odrixon.yadoviet.ui.screens.WelcomeScreen
import com.odrixon.yadoviet.ui.theme.YadoVietTheme
import com.odrixon.yadoviet.utils.startActivityAndFinishNoAnimation
import com.odrixon.yadoviet.utils.startActivityNoAnimation

class WelcomeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            YadoVietTheme {
                // Nếu đang lưu phiên đăng nhập → hiện màn hình loading trước, tránh nháy WelcomeScreen
                var isCheckingSession by remember { mutableStateOf(AuthRepository.shouldRestoreSession()) }

                LaunchedEffect(Unit) {
                    if (isCheckingSession) {
                        if (AuthRepository.restoreSession()) {
                            startActivityAndFinishNoAnimation<MainActivity>()
                        } else {
                            isCheckingSession = false
                        }
                    }
                }

                if (isCheckingSession) {
                    SplashLoadingScreen()
                } else {
                    WelcomeScreen(
                        onLoginClick = {
                            startActivityNoAnimation<LoginActivity>()
                        },
                        onRegisterClick = {
                            startActivityNoAnimation<RegisterActivity>()
                        },
                        onTermsClick = {
                            startActivityNoAnimation<WebManageActivity> {
                                putExtra("EXTRA_URL", "http://localhost:3000/terms")
                                putExtra("EXTRA_TITLE", "Điều khoản sử dụng")
                            }
                        },
                        onPrivacyClick = {
                            startActivityNoAnimation<WebManageActivity> {
                                putExtra("EXTRA_URL", "http://localhost:3000/privacy")
                                putExtra("EXTRA_TITLE", "Chính sách bảo mật")
                            }
                        }
                    )
                }
            }
        }
    }
}
