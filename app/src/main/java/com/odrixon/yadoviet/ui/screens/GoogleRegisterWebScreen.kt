package com.odrixon.yadoviet.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.odrixon.yadoviet.data.ApiConfig
import com.odrixon.yadoviet.ui.theme.TextPrimary

/**
 * Form "Hoàn tất đăng ký bằng Google" của web (tên nhà trọ + tên miền) cho tài khoản Google mới.
 * Web gửi xong sẽ chuyển sang /manage → báo [onCompleted].
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleRegisterWebScreen(url: String, onClose: () -> Unit, onCompleted: () -> Unit) {
    val latestCompleted by rememberUpdatedState(onCompleted)
    var done by remember { mutableStateOf(false) }

    fun check(view: WebView, address: String?) {
        if (done || address == null || !address.startsWith(ApiConfig.WEB_ORIGIN)) return
        if (!address.removePrefix(ApiConfig.WEB_ORIGIN).startsWith("/manage")) return
        done = true
        view.stopLoading()
        latestCompleted()
    }

    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Text("✕", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
            Text("Hoàn tất đăng ký", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.setSupportZoom(false)
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) = check(view, url)
                        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) = check(view, url)
                    }
                    loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
