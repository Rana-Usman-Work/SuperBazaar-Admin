package com.superbazaar.admin

import android.app.Application
import com.cloudinary.android.MediaManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SuperBazaarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        val config = mapOf(
            "cloud_name" to "ddtvfnkh3" // Unsigned uploads use only the cloud name
        )
        
        try {
            MediaManager.init(this, config)
        } catch (e: Exception) {
            // Ignore if already initialized
        }
    }
}
