package com.superbazaar.admin.utils

import android.net.Uri
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object ImageUploader {
    
    suspend fun uploadImageToCloudinary(imageUri: Uri): String? {
        return suspendCancellableCoroutine { continuation ->
            MediaManager.get().upload(imageUri)
                .unsigned("superbazaar_profiles")
                .callback(object : UploadCallback {
                    override fun onStart(requestId: String) {}
                    
                    override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}
                    
                    override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                        val secureUrl = resultData["secure_url"] as? String
                        if (continuation.isActive) {
                            continuation.resume(secureUrl)
                        }
                    }
                    
                    override fun onError(requestId: String, error: ErrorInfo) {
                        if (continuation.isActive) {
                            continuation.resume(null) // Return null on failure so the app doesn't crash
                        }
                    }
                    
                    override fun onReschedule(requestId: String, error: ErrorInfo) {}
                })
                .dispatch()
        }
    }
}
