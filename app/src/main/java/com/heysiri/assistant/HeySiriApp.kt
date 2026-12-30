package com.heysiri.assistant

import android.app.Application
import com.heysiri.assistant.service.ServiceNotificationHelper

class HeySiriApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceNotificationHelper.createChannels(this)
    }
}
