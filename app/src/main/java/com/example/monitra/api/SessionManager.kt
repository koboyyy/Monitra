package com.example.monitra.api

import android.content.Context
import android.content.SharedPreferences

class SessionManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    init {
        TokenStore.initialize(context)
    }

    companion object {
        private const val PREF_NAME = "monitra_session"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_USERNAME = "user_username"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_PHONE = "user_phone"
        private const val KEY_USER_ROLE = "user_role"
        private const val KEY_MUST_CHANGE_PASS = "must_change_password"
    }

    fun saveSession(
        accessToken: String,
        refreshToken: String,
        expiresIn: Int,
        user: UserData
    ) {
        ApiClient.clearCache()
        prefs.edit().apply {
            putBoolean(KEY_IS_LOGGED_IN, true)
            putInt(KEY_USER_ID, user.id)
            putString(KEY_USER_NAME, user.name)
            putString(KEY_USER_USERNAME, user.username)
            putString(KEY_USER_EMAIL, user.email)
            putString(KEY_USER_PHONE, user.phone)
            putString(KEY_USER_ROLE, user.role)
            putBoolean(KEY_MUST_CHANGE_PASS, user.mustChangePassword)
            apply()
        }
        TokenStore.saveTokens(accessToken, refreshToken, expiresIn)
    }

    fun getAccessToken(): String? = TokenStore.getAccessToken()

    fun getRefreshToken(): String? = TokenStore.getRefreshToken()

    fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_IS_LOGGED_IN, false)

    fun getUser(): UserData? {
        if (!isLoggedIn()) return null
        return UserData(
            id = prefs.getInt(KEY_USER_ID, 0),
            name = prefs.getString(KEY_USER_NAME, "") ?: "",
            username = prefs.getString(KEY_USER_USERNAME, "") ?: "",
            email = prefs.getString(KEY_USER_EMAIL, null),
            phone = prefs.getString(KEY_USER_PHONE, null),
            role = prefs.getString(KEY_USER_ROLE, "wali") ?: "wali",
            isActive = true,
            mustChangePassword = prefs.getBoolean(KEY_MUST_CHANGE_PASS, false)
        )
    }

    fun clearSession() {
        ApiClient.clearCache()
        prefs.edit().clear().apply()
    }
}
