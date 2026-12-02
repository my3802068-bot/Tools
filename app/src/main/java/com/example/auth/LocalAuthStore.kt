package com.example.auth

import android.content.Context
import android.content.SharedPreferences

const val ADMIN_PASSWORD_TARGET = "Shakib1290@#"

class LocalAuthStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAdminLoggedIn(): Boolean {
        return prefs.getBoolean(KEY_ADMIN_LOGGED_IN, false)
    }

    fun setAdminLoggedIn(loggedIn: Boolean) {
        prefs.edit().putBoolean(KEY_ADMIN_LOGGED_IN, loggedIn).apply()
    }

    fun verifyPassword(input: String): Boolean {
        return input.trim() == ADMIN_PASSWORD_TARGET
    }

    companion object {
        private const val PREFS_NAME = "elite_local_auth_store_v2"
        private const val KEY_ADMIN_LOGGED_IN = "admin_logged_in"
    }
}
