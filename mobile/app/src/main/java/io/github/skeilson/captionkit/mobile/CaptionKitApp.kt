package io.github.skeilson.captionkit.mobile

import android.app.Application

class CaptionKitApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}
