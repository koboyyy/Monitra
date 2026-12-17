package com.example.monitra.api

import android.content.Context
import android.content.SharedPreferences

object TokenStore {

    private const val PREF_NAME = "monitra_session"
    private const val KEY_ACCESS_TOKEN = "access_token"
    private const val KEY_REFRESH_TOKEN = "refresh_token"
    private const val KEY_EXPIRES_IN = "expires_in"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"

    @Volatile
    private var prefs: SharedPreferences? = null

    fun initialize(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun getAccessToken(): String? = preferences().getString(KEY_ACCESS_TOKEN, null)

    fun getRefreshToken(): String? = preferences().getString(KEY_REFRESH_TOKEN, null)

    fun saveTokens(accessToken: String, refreshToken: String, expiresIn: Int) {
        preferences().edit()
            .putString(KEY_ACCESS_TOKEN, accessToken)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putInt(KEY_EXPIRES_IN, expiresIn)
            .apply()
    }

    fun clearAuthentication() {
        preferences().edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_IN)
            .putBoolean(KEY_IS_LOGGED_IN, false)
            .apply()
    }

    private fun preferences(): SharedPreferences =
        checkNotNull(prefs) { "TokenStore must be initialized before use." }
}