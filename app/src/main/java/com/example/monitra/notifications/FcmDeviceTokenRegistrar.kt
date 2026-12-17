package com.example.monitra.notifications

import android.content.Context
import android.util.Log
import com.example.monitra.api.ApiClient
import com.example.monitra.api.ApiResult
import com.example.monitra.api.SessionManager
import com.google.firebase.messaging.FirebaseMessaging

object FcmDeviceTokenRegistrar {

    private const val TAG = "FcmDeviceToken"

    @Suppress("DEPRECATION")
    fun registerCurrentToken(context: Context) {
        val appContext = context.applicationContext
        if (!isWaliSignedIn(appContext)) return

        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (token.isBlank()) {
                    Log.e(TAG, "Firebase returned an empty registration token")
                    return@addOnSuccessListener
                }
                registerTokenIfWali(appContext, token)
            }
            .addOnFailureListener { error ->
                Log.e(TAG, "Failed to retrieve the FCM registration token", error)
            }
    }

    fun registerTokenIfWali(context: Context, token: String) {
        if (token.isBlank() || !isWaliSignedIn(context)) return

        ApiClient.registerDeviceToken(token) { result ->
            when (result) {
                is ApiResult.Success -> {
                    if (result.data) {
                        Log.i(TAG, "FCM device token registration succeeded")
                    } else {
                        Log.e(TAG, "API did not confirm FCM device token registration")
                    }
                }
                is ApiResult.Error -> {
                    Log.e(
                        TAG,
                        "FCM device token registration failed (${result.error.code}): ${result.error.message}"
                    )
                }
            }
        }
    }

    private fun isWaliSignedIn(context: Context): Boolean {
        val session = SessionManager(context)
        return session.isLoggedIn() &&
            session.getUser()?.role?.equals("wali", ignoreCase = true) == true
    }
}
