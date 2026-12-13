package com.odrixon.yadoviet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.odrixon.yadoviet.ui.screens.LoginScreen
import com.odrixon.yadoviet.ui.theme.YadoVietTheme
import com.odrixon.yadoviet.utils.finishNoAnimation
import com.odrixon.yadoviet.utils.startActivityAndFinishNoAnimation
import com.odrixon.yadoviet.utils.startActivityNoAnimation

class LoginActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            YadoVietTheme {
                LoginScreen(
                    onBackClick = {
                        finishNoAnimation()
                    },
                    onForgotPasswordClick = {
                        startActivityNoAnimation<ForgetPasswordActivity>()
                    },
                    onRegisterClick = {
                        startActivityNoAnimation<RegisterActivity>()
                    },
                    onLoginSuccess = {
                        startActivityAndFinishNoAnimation<MainActivity>()
                    },
                    onPendingVerification = { pending ->
                        startActivityNoAnimation<RegisterActivity> {
                            putExtra("EXTRA_REGISTRATION_ID", pending.registrationId)
                            putExtra("EXTRA_EMAIL", pending.email)
                            putExtra("EXTRA_EXPIRES_IN", pending.expiresIn)
                            putExtra("EXTRA_RESEND_IN", pending.resendIn)
                        }
                    },
                    onGoogleClick = {
                        // Custom Tab + deep link; xong sẽ tự vào trang chủ
                        startActivityNoAnimation<GoogleLoginActivity>()
                    }
                )
            }
        }
    }
}
