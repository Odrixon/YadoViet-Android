package com.odrixon.yadoviet

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.webkit.CookieManager
import com.odrixon.yadoviet.data.AuthRepository
import com.odrixon.yadoviet.data.BranchRepository

class YadoVietApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthRepository.init(this)
        BranchRepository.init(this)

        // Web trong WebView tự xoay vòng refresh_token (mỗi lần refresh cookie cũ bị vô hiệu).
        // CookieManager chỉ ghi xuống đĩa định kỳ → tắt app ngay sau đó thì lần mở sau còn cookie CŨ
        // → refresh 401 → bị đăng xuất. Ghi cookie xuống đĩa mỗi khi một màn hình rời foreground.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityPaused(activity: Activity) = flushCookies()
            override fun onActivityStopped(activity: Activity) = flushCookies()
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    private fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
    }
}
