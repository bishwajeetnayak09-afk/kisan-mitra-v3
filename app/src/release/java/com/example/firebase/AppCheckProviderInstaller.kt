package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

private const val TAG = "AppCheckInit"

internal fun installPlatformAppCheckProvider(
    @Suppress("UNUSED_PARAMETER") context: Context,
    @Suppress("UNUSED_PARAMETER") intent: Intent?
): AppCheckInitStatus {
    return try {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "PlayIntegrityAppCheckProviderFactory installed for release build.")
        AppCheckInitStatus(installed = true, providerName = "play_integrity")
    } catch (e: Exception) {
        Log.w(TAG, "Failed to install Play Integrity App Check provider", e)
        AppCheckInitStatus(installed = false, providerName = "none", errorDetail = e.javaClass.simpleName)
    }
}
