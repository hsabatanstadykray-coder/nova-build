package com.novabuild.app

import android.app.Application
import com.novabuild.app.notifications.NotificationHelper

class NovaBuildApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }
}
