package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

data class InstalledFacebookApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isClone: Boolean = false,
    val isLite: Boolean = false,
    val isOfficial: Boolean = false
)

object FacebookAppHelper {
    private val KNOWN_FB_PACKAGES = listOf(
        "com.facebook.katana",      // Facebook
        "com.facebook.lite",        // Facebook Lite
        "com.facebook.orca",        // Messenger
        "com.facebook.mlite",       // Messenger Lite
        "com.facebook.work",        // Workplace
        "com.facebook.pages.app"    // Meta Business Suite
    )

    private fun isFacebookRelatedApp(pkg: String, label: String): Boolean {
        val p = pkg.lowercase()
        val l = label.lowercase()
        return p in KNOWN_FB_PACKAGES ||
            p.contains("facebook") ||
            p.contains("katana") ||
            p.contains("fblite") ||
            p.contains("fb.lite") ||
            p.contains("com.fb.") ||
            l.contains("facebook") ||
            l == "fb" ||
            l.startsWith("fb ") ||
            l.endsWith(" fb") ||
            l.contains("fb lite") ||
            l.contains("fblite") ||
            l.contains("messenger")
    }

    private fun isLitePackageOrLabel(pkg: String, label: String): Boolean {
        val p = pkg.lowercase()
        val l = label.lowercase()
        return p.contains("lite") || l.contains("lite")
    }

    fun discoverInstalledFacebookApps(context: Context): List<InstalledFacebookApp> {
        val pm = context.packageManager
        val discovered = linkedMapOf<String, InstalledFacebookApp>()

        fun tryAddPackage(pkg: String, labelOverride: String? = null, isCloneHint: Boolean = false) {
            if (pkg == context.packageName || discovered.containsKey(pkg)) return
            try {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(pkg, 0)
                }
                val label = labelOverride?.takeIf { it.isNotBlank() }
                    ?: pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                val drawable = try {
                    pm.getApplicationIcon(appInfo)
                } catch (_: Throwable) {
                    null
                }
                discovered[pkg] = InstalledFacebookApp(
                    packageName = pkg,
                    label = label,
                    icon = drawable?.toSafeImageBitmap(),
                    isClone = isCloneHint || (pkg !in KNOWN_FB_PACKAGES),
                    isLite = isLitePackageOrLabel(pkg, label),
                    isOfficial = pkg == "com.facebook.katana"
                )
            } catch (_: Throwable) {
                // Not installed or not visible
            }
        }

        // 1. Check known official Facebook packages
        KNOWN_FB_PACKAGES.forEach { tryAddPackage(it) }

        // 2. Query launcher activities (finds all cloned, dual-space, parallel, and modded Facebook apps on Android 11+)
        try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val launcherMatches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
            for (ri in launcherMatches) {
                val pkg = ri.activityInfo?.packageName ?: continue
                val label = ri.loadLabel(pm).toString()
                if (isFacebookRelatedApp(pkg, label)) {
                    tryAddPackage(pkg, labelOverride = label, isCloneHint = pkg !in KNOWN_FB_PACKAGES)
                }
            }
        } catch (_: Throwable) {
        }

        // 3. Query handlers for fb:// and Facebook web URLs
        val probeIntents = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("fb://facewebmodal/f?href=https://m.facebook.com/")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://m.facebook.com/")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://fb.com/"))
        )
        for (probe in probeIntents) {
            try {
                val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
                }
                for (ri in matches) {
                    val pkg = ri.activityInfo?.packageName ?: continue
                    val label = ri.loadLabel(pm).toString()
                    if (isFacebookRelatedApp(pkg, label)) {
                        tryAddPackage(pkg, labelOverride = label, isCloneHint = pkg !in KNOWN_FB_PACKAGES)
                    }
                }
            } catch (_: Throwable) {
            }
        }

        // 4. Scan visible installed applications fallback
        try {
            val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
            for (app in installed) {
                val pkg = app.packageName
                if (pkg == context.packageName || discovered.containsKey(pkg)) continue
                val label = pm.getApplicationLabel(app).toString()
                if (isFacebookRelatedApp(pkg, label)) {
                    tryAddPackage(pkg, labelOverride = label, isCloneHint = pkg !in KNOWN_FB_PACKAGES)
                }
            }
        } catch (_: Throwable) {
        }

        return discovered.values.sortedWith(
            compareByDescending<InstalledFacebookApp> { it.isOfficial }
                .thenBy { it.isClone }
                .thenBy { it.label.lowercase() }
        )
    }

    fun openInFacebookApp(
        context: Context,
        packageName: String,
        targetUrl: String? = null
    ): Boolean {
        val cleanUrl = targetUrl?.trim()?.takeIf { it.isNotBlank() } ?: "https://m.facebook.com/"

        // Try opening target URL inside the chosen Facebook package first
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                setPackage(packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            return true
        } catch (_: Throwable) {
        }

        // Try fb:// modal wrapper for Facebook / Katana / Lite
        if (cleanUrl.startsWith("http")) {
            try {
                val fbModalUri = Uri.parse("fb://facewebmodal/f?href=${Uri.encode(cleanUrl)}")
                val fbIntent = Intent(Intent.ACTION_VIEW, fbModalUri).apply {
                    setPackage(packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fbIntent)
                return true
            } catch (_: Throwable) {
            }
        }

        // Fallback to direct app launch
        return try {
            val launch = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                context.startActivity(launch)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun openTelegramProfile(context: Context, username: String = "shakib_Ahmed_007", prefillText: String? = null) {
        val cleanUser = username.removePrefix("@")
        val encodedText = prefillText?.takeIf { it.isNotBlank() }?.let { "&text=${Uri.encode(it)}" }.orEmpty()
        val tgUri = Uri.parse("tg://resolve?domain=$cleanUser$encodedText")
        val webUri = if (prefillText.isNullOrBlank()) {
            Uri.parse("https://t.me/$cleanUser")
        } else {
            Uri.parse("https://t.me/$cleanUser?text=${Uri.encode(prefillText)}")
        }
        try {
            val tgIntent = Intent(Intent.ACTION_VIEW, tgUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(tgIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            } catch (_: Throwable) {
            }
        } catch (_: Throwable) {
            try {
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            } catch (_: Throwable) {
            }
        }
    }

    private fun Drawable.toSafeImageBitmap(): ImageBitmap? {
        return try {
            if (this is BitmapDrawable && bitmap != null) {
                bitmap.asImageBitmap()
            } else {
                val w = intrinsicWidth.takeIf { it > 0 } ?: 96
                val h = intrinsicHeight.takeIf { it > 0 } ?: 96
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                setBounds(0, 0, canvas.width, canvas.height)
                draw(canvas)
                bmp.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }
}
