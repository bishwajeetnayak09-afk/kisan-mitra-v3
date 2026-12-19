package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

internal fun installPlatformAppCheckProvider(context: Context, intent: Intent?): AppCheckInitStatus {
    if (!BuildConfig.DEBUG) {
        return try {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
            AppCheckInitStatus(installed = true, providerName = "play_integrity")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to install Play Integrity App Check provider", e)
            AppCheckInitStatus(installed = false, providerName = "none", errorDetail = e.javaClass.simpleName)
        }
    }

    return try {
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
        if (!debugToken.isNullOrBlank()) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            // Synchronous commit() ensures DebugAppCheckProviderFactory reads the token immediately.
            prefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken.trim())
                .commit()
            Log.d(TAG, "App Check debug secret configured from launch Intent.")
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
        Log.d(TAG, "DebugAppCheckProviderFactory installed for debug build.")
        AppCheckInitStatus(installed = true, providerName = "debug")
    } catch (e: Exception) {
        Log.w(TAG, "DebugAppCheckProviderFactory failed to install", e)
        AppCheckInitStatus(installed = false, providerName = "none", errorDetail = e.javaClass.simpleName)
    }
}
