package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppCheckInit"

data class AppCheckInitStatus(
    val installed: Boolean,
    val providerName: String,
    val errorDetail: String? = null
)

object AppCheckStateHolder {
    private val _status = MutableStateFlow<AppCheckInitStatus?>(null)
    val status: StateFlow<AppCheckInitStatus?> = _status.asStateFlow()

    internal fun update(status: AppCheckInitStatus) {
        _status.value = status
    }
}

fun configureAppCheck(context: Context, intent: Intent?): AppCheckInitStatus {
    val result = try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        installPlatformAppCheckProvider(context, intent)
    } catch (e: Exception) {
        Log.w(TAG, "Failed to initialize Firebase App Check", e)
        AppCheckInitStatus(
            installed = false,
            providerName = "none",
            errorDetail = e.javaClass.simpleName
        )
    }
    AppCheckStateHolder.update(result)
    return result
}
