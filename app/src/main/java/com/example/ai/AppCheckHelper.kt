package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun ensureFirebaseAppInitialized(context: Context): Boolean {
    val appCtx = context.applicationContext ?: context
    if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
        return true
    }
    val appIdRes = appCtx.resources.getIdentifier("google_app_id", "string", appCtx.packageName)
    val apiKeyRes = appCtx.resources.getIdentifier("google_api_key", "string", appCtx.packageName)
    val hasAppId = appIdRes != 0 && runCatching { appCtx.getString(appIdRes).isNotBlank() }.getOrDefault(false)
    val hasApiKey = apiKeyRes != 0 && runCatching { appCtx.getString(apiKeyRes).isNotBlank() }.getOrDefault(false)
    if (!hasAppId || !hasApiKey) {
        Log.e(
            TAG,
            "Firebase resources missing (google_app_id=$hasAppId, google_api_key=$hasApiKey) for ${appCtx.packageName}. Ensure app/google-services.json is included and matches applicationId."
        )
        return false
    }
    val initialized = FirebaseApp.initializeApp(appCtx)
    if (initialized == null && FirebaseApp.getApps(appCtx).isEmpty()) {
        Log.e(TAG, "FirebaseApp.initializeApp returned null for ${appCtx.packageName}.")
        return false
    }
    return true
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (!ensureFirebaseAppInitialized(context)) {
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit() is required before DebugAppCheckProviderFactory initializes.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
