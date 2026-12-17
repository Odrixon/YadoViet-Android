package com.odrixon.yadoviet.ui.screens

import com.odrixon.yadoviet.data.BranchLoadState
import com.odrixon.yadoviet.data.BranchRepository

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.ValueCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.odrixon.yadoviet.ui.theme.BrandPrimary
import com.odrixon.yadoviet.ui.theme.TextPrimary
import com.odrixon.yadoviet.ui.theme.TextSecondary

import android.app.Activity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebManageScreen(
    initialUrl: String,
    title: String = "YadoViet Quản lý",
    onCloseClick: () -> Unit,
    modifier: Modifier = Modifier,
    // embedded = true: nhúng trong tab của màn chính (giữ bottom bar), ẩn nút đóng/menu nổi,
    // không đổi màu window status bar (màn chính đang edge-to-edge).
    embedded: Boolean = false,
    // active = false: tab đang bị ẩn (WebView vẫn giữ trạng thái) → không nhận nút Back, không đổi status bar.
    active: Boolean = true
) {
    val context = LocalContext.current

    // <input type="file">: web có capture → mở camera chụp luôn; không có → mở trình chọn ảnh/file
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        fileCallback?.onReceiveValue(if (ok && uri != null) arrayOf(uri) else null)
        fileCallback = null
        cameraUri = null
    }
    val pickFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
        fileCallback = null
    }
    val view = LocalView.current
    var webView: WebView? by remember { mutableStateOf(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var isLoading by remember { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var hasError by remember { mutableStateOf(false) }
    // URL mới nhất (đổi khi chuyển tab dùng chung WebView); callback trong WebView đọc qua state này
    val latestUrl by rememberUpdatedState(initialUrl)
    val latestOnClose by rememberUpdatedState(onCloseClick)
    val scope = rememberCoroutineScope()
    // Khi đổi sang trang của tab khác: xóa lịch sử sau khi tải xong để nút Back không quay về trang tab cũ
    var clearHistoryOnLoad by remember { mutableStateOf(false) }
    // Đổi chi nhánh bên native (dropdown thẻ doanh thu) → cập nhật ngay trang web đang mở
    LaunchedEffect(webView) {
        val wv = webView ?: return@LaunchedEffect
        com.odrixon.yadoviet.data.BranchRepository.selected.collect {
            com.odrixon.yadoviet.data.BranchRepository.webSyncScript()?.let { js -> wv.evaluateJavascript(js, null) }
        }
    }

    LaunchedEffect(initialUrl) {
        val wv = webView ?: return@LaunchedEffect // lần đầu: factory tự loadUrl
        if (wv.url == initialUrl) return@LaunchedEffect

        // Ưu tiên chuyển trang trong SPA (không tải lại, giữ cache dữ liệu của web).
        // Chỉ khi trang hiện tại không hỗ trợ (vd đang ở trang lỗi offline) mới loadUrl.
        val targetUri = android.net.Uri.parse(initialUrl)
        val currentUri = wv.url?.let { android.net.Uri.parse(it) }
        val sameOrigin = currentUri != null &&
            currentUri.scheme == targetUri.scheme && currentUri.authority == targetUri.authority
        val path = targetUri.encodedPath.orEmpty() +
            (targetUri.encodedQuery?.let { "?$it" } ?: "")

        fun fullReload() {
            clearHistoryOnLoad = true
            hasError = false
            isLoading = true
            wv.loadUrl(initialUrl)
        }

        if (!sameOrigin || hasError) {
            fullReload()
            return@LaunchedEffect
        }
        val js = "(function(){return !!(window.YadoVietNavigate && window.YadoVietNavigate(" +
            org.json.JSONObject.quote(path) + "));})()"
        wv.evaluateJavascript(js) { result ->
            if (result == "true") {
                // Đổi tab không để lại lịch sử của tab trước cho nút Back
                wv.postDelayed({ wv.clearHistory() }, 300)
            } else {
                fullReload()
            }
        }
    }

    // Dynamic Status Bar & Container Background Color (Default: Color.White cho loading.html, offline.html và các trang quản lý có header trắng)
    var statusBarColor by remember { mutableStateOf(Color.White) }

    // SideEffect to sync Android System Status Bar color dynamically with Web Background
    val window = (view.context as? Activity)?.window
    SideEffect {
        // Nhúng trong tab: status bar do header native phía trên quyết định
        if (window != null && active && !embedded) {
            if (!embedded) window.statusBarColor = statusBarColor.toArgb()
            val insetsController = WindowCompat.getInsetsController(window, view)
            // Icon tối trên nền sáng, icon trắng trên nền đậm (vd header xanh #032C95)
            insetsController.isAppearanceLightStatusBars = statusBarColor.luminance() > 0.5f
        }
    }

    // embedded (tab Phòng/Hóa đơn) thêm "YadoVietTab" để web dùng header xanh; trang mở riêng dùng header trắng
    val customUserAgent = "Mozilla/5.0 (Linux; Android 13; SM-G998B Build/TP1A.220624.014; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/115.0.5790.166 Mobile Safari/537.36 YadoVietApp/8.10.0 YadoVietTheme/light" +
        if (embedded) " YadoVietTab/1" else ""

    // Chưa có cơ sở nào (tài khoản mới) → bắt buộc tạo cơ sở: ẩn nút ✕, không cho thoát bằng nút Back.
    // Tải lại danh sách cơ sở mỗi khi trang web đổi URL (vd: tạo cơ sở xong quay về danh sách) để hiện lại ✕.
    val branches by BranchRepository.branches.collectAsState()
    val branchLoadState by BranchRepository.loadState.collectAsState()
    val mustCreateBranch = !embedded && branchLoadState is BranchLoadState.Loaded && branches.isEmpty()
    LaunchedEffect(currentUrl) {
        if (!embedded && (branchLoadState !is BranchLoadState.Loaded || branches.isEmpty())) BranchRepository.load()
    }

    BackHandler(enabled = active) {
        // Đang ở trang offline: lịch sử chỉ còn trang tải lỗi (goBack lại hiện offline) → thoát luôn
        if (hasError) {
            if (!mustCreateBranch) onCloseClick()
        } else if (webView?.canGoBack() == true) {
            webView?.goBack()
        } else if (!mustCreateBranch) {
            onCloseClick()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (embedded) Color.White else statusBarColor)
            .then(if (embedded) Modifier else Modifier.statusBarsPadding())
            // Màn mở riêng: chừa chỗ cho bàn phím (tab nhúng do MainDashboardScreen tự xử lý)
            .then(if (embedded) Modifier else Modifier.imePadding())
    ) {
        // Main Fullscreen WebView
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )

                    overScrollMode = WebView.OVER_SCROLL_NEVER
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        // App native: không cho phóng to/thu nhỏ trang bằng 2 ngón hay chạm đúp như trình duyệt
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        textZoom = 100 // bỏ qua cỡ chữ hệ thống để giao diện không bị phóng chữ
                        cacheMode = WebSettings.LOAD_DEFAULT
                        userAgentString = customUserAgent
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        allowFileAccess = true
                        allowContentAccess = true
                    }

                    val webViewInstance = this
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(webViewInstance, true)
                    }

                    // JavaScript Bridge to receive instant loading state, status bar color & retry action
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun onLoadingStateChange(state: String) {
                            post {
                                if (state == "web_ready" || state == "loading_finish") {
                                    isLoading = false
                                    // Trang web vừa sẵn sàng → áp chi nhánh đang chọn bên native
                                    com.odrixon.yadoviet.data.BranchRepository.webSyncScript()?.let { evaluateJavascript(it, null) }
                                } else if (state == "loading_start") {
                                    isLoading = true
                                }
                            }
                        }

                        @JavascriptInterface
                        fun setStatusBarColor(colorHex: String) {
                            post {
                                try {
                                    statusBarColor = Color(android.graphics.Color.parseColor(colorHex))
                                } catch (e: Exception) {
                                    // ignore invalid hex
                                }
                            }
                        }

                        /** Web (thẻ cơ sở trong app) → chọn cơ sở này bên native rồi về trang chủ. */
                        @JavascriptInterface
                        fun selectBranch(branchId: String) {
                            val id = branchId.toLongOrNull() ?: return
                            post {
                                scope.launch {
                                    var branch = BranchRepository.branches.value.firstOrNull { it.id == id }
                                    if (branch == null) { // cơ sở vừa tạo trên web → tải lại danh sách
                                        BranchRepository.load()
                                        branch = BranchRepository.branches.value.firstOrNull { it.id == id }
                                    }
                                    if (branch?.selectable != true) return@launch
                                    BranchRepository.select(branch)
                                    if (!embedded) latestOnClose()
                                }
                            }
                        }

                        @JavascriptInterface
                        fun reloadPage() {
                            post {
                                // Tải lại thành công thì bỏ các mục lỗi/offline.html khỏi lịch sử Back
                                clearHistoryOnLoad = true
                                hasError = false
                                isLoading = true
                                loadUrl(latestUrl)
                            }
                        }
                    }, "YadoVietNative")

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            filePathCallback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?
                        ): Boolean {
                            // Huỷ lượt chọn trước nếu còn treo (WebView chỉ cho một lượt một lúc)
                            fileCallback?.onReceiveValue(null)
                            fileCallback = filePathCallback
                            return try {
                                if (fileChooserParams?.isCaptureEnabled == true) {
                                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                    val file = File(dir, "meter_${System.currentTimeMillis()}.jpg")
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    cameraUri = uri
                                    takePictureLauncher.launch(uri)
                                } else {
                                    pickFileLauncher.launch(fileChooserParams!!.createIntent())
                                }
                                true
                            } catch (e: Exception) {
                                fileCallback = null
                                cameraUri = null
                                Toast.makeText(context, "Không mở được camera / trình chọn ảnh", Toast.LENGTH_SHORT).show()
                                false
                            }
                        }

                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress / 100f
                            if (newProgress >= 100) {
                                // Dự phòng khi web không gửi "web_ready" (trang ngoài, trang lỗi...)
                                postDelayed({
                                    isLoading = false
                                }, 1500)
                            }
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            if (url?.startsWith("file:///android_asset") != true) {
                                isLoading = true
                                hasError = false
                                url?.let { currentUrl = it }
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (url?.startsWith("file:///android_asset") != true) {
                                url?.let { currentUrl = it }
                                if (clearHistoryOnLoad) {
                                    view?.clearHistory()
                                    clearHistoryOnLoad = false
                                }
                                // Dự phòng; bình thường web gửi "web_ready" ngay khi hiển thị xong
                                postDelayed({
                                    isLoading = false
                                }, 1500)
                            } else {
                                isLoading = false
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                isLoading = false
                                hasError = true
                                // Load offline.html asset directly into the WebView
                                view?.loadUrl("file:///android_asset/offline.html")
                            }
                        }

                        // Chuyển trang trong SPA (không tải lại) cũng cập nhật URL hiện tại
                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            super.doUpdateVisitedHistory(view, url, isReload)
                            if (url != null && !url.startsWith("file:///android_asset")) currentUrl = url
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            return false
                        }
                    }

                    loadUrl(initialUrl)
                    webView = this
                }
            },
            update = {
                // WebView vẽ trên lớp riêng: phải ẩn hẳn khi tab không hoạt động, nếu không sẽ đè lên tab khác
                it.visibility = if (active) android.view.View.VISIBLE else android.view.View.GONE
            },
            modifier = Modifier.fillMaxSize()
        )

        // Asset HTML Loading Overlay Layer (Đồng bộ 100% Web engine WebView)
        AnimatedVisibility(
            visible = active && isLoading && !hasError,
            enter = androidx.compose.animation.EnterTransition.None,
            exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(durationMillis = 150))
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            allowFileAccess = true
                            userAgentString = customUserAgent
                        }
                        setBackgroundColor(android.graphics.Color.WHITE)
                        loadUrl("file:///android_asset/loading.html")
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Floating Capsule Control Bar directly OVER the WebView (Top Right)
        if (!embedded) Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color.Black.copy(alpha = 0.08f),
                    spotColor = Color.Black.copy(alpha = 0.14f)
                )
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.95f))
                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Menu Button (...)
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Text(
                        text = "•••",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1E293B),
                        letterSpacing = (-1).sp
                    )
                }

                // Vertical Divider Line + nút ✕ (ẩn khi bắt buộc tạo cơ sở đầu tiên)
                if (!mustCreateBranch) Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(14.dp)
                        .background(Color(0xFFCBD5E1))
                )

                // Close Button (X)
                if (!mustCreateBranch) IconButton(
                    onClick = onCloseClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Text(
                        text = "✕",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                }
            }

            // Dropdown Menu for "..."
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                modifier = Modifier.background(Color.White)
            ) {
                DropdownMenuItem(
                    text = { Text("Tải lại", fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                    onClick = {
                        showMenu = false
                        hasError = false
                        webView?.reload()
                    }
                )
            }
        }
    }
}
