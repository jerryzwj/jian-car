package com.jerryzwj.jiancar

import android.app.Application

class JianCarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Update.init(cacheDir)
    }
}