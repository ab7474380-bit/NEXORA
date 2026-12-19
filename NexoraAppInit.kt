package com.nexora.app

import android.app.Application

class NexoraAppInit : Application() {
    override fun onCreate() {
        super.onCreate()
        SupabaseApi.init(this)
    }
}
