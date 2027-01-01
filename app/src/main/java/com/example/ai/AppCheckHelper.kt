package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val APP_CHECK_META_PREFS = "elite_app_check_meta"
private const val KEY_DEBUG_TOKEN_FROM_INTENT = "debug_token_from_intent"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

data class FirebaseInitStatus(
    val ready: Boolean,
    val diagnostic: String
)

@Volatile
var lastAppCheckDiagnostic: String = "not_initialized"
    private set

private fun readFirebaseStringResource(context: Context, name: String): String {
    val packagesToCheck = linkedSetOf(
        context.packageName,
        runCatching { context.resources.getResourcePackageName(R.string.app_name) }.getOrDefault(""),
        BuildConfig.APPLICATION_ID
    ).filter { it.isNotBlank() }

    for (pkg in packagesToCheck) {
        val resId = context.resources.getIdentifier(name, "string", pkg)
        if (resId != 0) {
            val value = runCatching { context.getString(resId).trim() }.getOrDefault("")
            if (value.isNotBlank()) return value
        }
    }
    return ""
}

fun ensureFirebaseAppStatus(context: Context): FirebaseInitStatus {
    val appCtx = context.applicationContext ?: context
    if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
        return FirebaseInitStatus(ready = true, diagnostic = "already_initialized")
    }

    val pkg = appCtx.packageName
    val resPkg = runCatching { appCtx.resources.getResourcePackageName(R.string.app_name) }.getOrDefault("none")
    val appId = readFirebaseStringResource(appCtx, "google_app_id")
    val apiKey = readFirebaseStringResource(appCtx, "google_api_key")
    val projectId = readFirebaseStringResource(appCtx, "project_id")
    val storageBucket = readFirebaseStringResource(appCtx, "google_storage_bucket")
    val senderId = readFirebaseStringResource(appCtx, "gcm_defaultSenderId")
    val dbUrl = readFirebaseStringResource(appCtx, "firebase_database_url")

    val resSummary = "pkg=$pkg, resPkg=$resPkg, appId=${if (appId.isNotBlank()) "ok" else "missing"}, apiKey=${if (apiKey.isNotBlank()) "ok" else "missing"}, proj=${if (projectId.isNotBlank()) projectId else "missing"}"

    // 1. Try standard Firebase resource initialization first
    val stdInitError = try {
        val initialized = FirebaseApp.initializeApp(appCtx)
        if (initialized != null || FirebaseApp.getApps(appCtx).isNotEmpty()) {
            return FirebaseInitStatus(ready = true, diagnostic = "initialized_default")
        }
        "initializeApp_returned_null"
    } catch (t: Throwable) {
        Log.e(TAG, "Default FirebaseApp.initializeApp threw ($resSummary)", t)
        t.javaClass.simpleName + ":" + t.message.orEmpty().take(80)
    }

    // 2. Fallback: build FirebaseOptions explicitly from generated string resources (no hardcoded keys)
    if (appId.isNotBlank() && apiKey.isNotBlank()) {
        return try {
            val builder = FirebaseOptions.Builder()
                .setApplicationId(appId)
                .setApiKey(apiKey)
            if (projectId.isNotBlank()) builder.setProjectId(projectId)
            if (storageBucket.isNotBlank()) builder.setStorageBucket(storageBucket)
            if (senderId.isNotBlank()) builder.setGcmSenderId(senderId)
            if (dbUrl.isNotBlank()) builder.setDatabaseUrl(dbUrl)
            FirebaseApp.initializeApp(appCtx, builder.build())
            FirebaseInitStatus(ready = true, diagnostic = "initialized_options")
        } catch (t: Throwable) {
            Log.e(TAG, "Explicit FirebaseOptions initialization failed ($resSummary)", t)
            FirebaseInitStatus(
                ready = false,
                diagnostic = "$resSummary, std=$stdInitError, optErr=${t.javaClass.simpleName}:${t.message.orEmpty().take(80)}"
            )
        }
    }

    Log.e(TAG, "Firebase resources missing ($resSummary, std=$stdInitError)")
    return FirebaseInitStatus(ready = false, diagnostic = "$resSummary, std=$stdInitError")
}

fun ensureFirebaseAppInitialized(context: Context): Boolean {
    return ensureFirebaseAppStatus(context).ready
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val status = ensureFirebaseAppStatus(context)
        if (!status.ready) {
            lastAppCheckDiagnostic = "firebase_not_ready:${status.diagnostic}"
            Log.e(TAG, "Skipping App Check setup because FirebaseApp is not ready: ${status.diagnostic}")
            return
        }

        val siteKey = readFirebaseStringResource(context, RECAPTCHA_SITE_KEY_RES)

        if (BuildConfig.DEBUG) {
            val metaPrefs = context.getSharedPreferences(APP_CHECK_META_PREFS, Context.MODE_PRIVATE)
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
                metaPrefs.edit()
                    .putBoolean(KEY_DEBUG_TOKEN_FROM_INTENT, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            val hasInjectedDebugToken = metaPrefs.getBoolean(KEY_DEBUG_TOKEN_FROM_INTENT, false)
            if (hasInjectedDebugToken || siteKey.isBlank()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                lastAppCheckDiagnostic = if (hasInjectedDebugToken) {
                    "debug_provider_injected"
                } else {
                    "debug_provider_missing_recaptcha_key"
                }
                Log.d(TAG, "DebugAppCheckProviderFactory installed (injectedToken=$hasInjectedDebugToken, siteKeyPresent=${siteKey.isNotBlank()}).")
            } else {
                // On physical devices running a sideloaded debug APK without an injected debug token,
                // DebugAppCheckProviderFactory generates an unregistered UUID and fails with HTTP 403.
                // Use the provisioned reCAPTCHA Enterprise key so App Check attests cleanly.
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                lastAppCheckDiagnostic = "recaptcha_debug_sideloaded"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for sideloaded debug APK.")
            }
        } else {
            if (siteKey.isNotBlank()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                lastAppCheckDiagnostic = "recaptcha_release"
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                lastAppCheckDiagnostic = "release_missing_recaptcha_key"
                Log.e(TAG, "recaptcha_site_key string resource is blank or missing.")
            }
        }
    } catch (e: Exception) {
        lastAppCheckDiagnostic = "init_error:${e.javaClass.simpleName}:${e.message.orEmpty().take(60)}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
