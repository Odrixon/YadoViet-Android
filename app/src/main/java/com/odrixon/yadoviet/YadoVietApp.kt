package com.odrixon.yadoviet

import android.app.Application
import com.odrixon.yadoviet.data.AuthRepository

class YadoVietApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AuthRepository.init(this)
    }
}
