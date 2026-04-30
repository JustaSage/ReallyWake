package com.justasage.reallywake

import android.app.Application
import org.osmdroid.config.Configuration

class ReallyWakeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // osmdroid requires a unique user-agent — anonymous "android" UAs are
        // blocked by the public OpenStreetMap tile servers. The app id is fine.
        Configuration.getInstance().userAgentValue = packageName
        Configuration.getInstance().load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
    }
}
