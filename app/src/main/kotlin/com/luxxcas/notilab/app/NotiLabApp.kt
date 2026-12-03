package com.luxxcas.notilab.app

import android.app.Application

class NotiLabApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
    }
}
