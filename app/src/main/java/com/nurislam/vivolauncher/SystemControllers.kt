package com.nurislam.vivolauncher

import android.app.Activity
import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.core.graphics.drawable.toBitmap
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppInfo(
    val name: String,
    val packageName: String,
    val icon: Bitmap
)

data class UpdateInfo(
    val latestVersion: String,
    val releaseTitle: String,
    val apkUrl: String?,
    val pageUrl: String,
    val error: String? = null
)

object SystemControllers {

    // ---------- Apps ----------
    fun loadInstalledApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        return pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.packageName != context.packageName && pm.getLaunchIntentForPackage(it.packageName) != null }
            .map { app ->
                val icon = try {
                    pm.getApplicationIcon(app).toBitmap(96, 96)
                } catch (_: Exception) {
                    Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                }
                AppInfo(
                    name = pm.getApplicationLabel(app).toString(),
                    packageName = app.packageName,
                    icon = icon
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openAppInfo(context: Context, packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun uninstallApp(context: Context, packageName: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openSystemIntent(context: Context, intent: Intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    // ---------- Dock dynamic apps ----------
    data class DockApp(val packageName: String, val label: String, val icon: Bitmap?)

    fun resolveDockApps(context: Context, allApps: List<AppInfo>): List<DockApp> {
        val pm = context.packageManager
        val result = mutableListOf<DockApp>()

        fun iconFor(pkg: String): Bitmap? = try {
            pm.getApplicationIcon(pkg).toBitmap(64, 64)
        } catch (_: Exception) {
            null
        }

        fun labelFor(pkg: String): String = try {
            val ai = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg
        }

        // Phone
        val dial = Intent(Intent.ACTION_DIAL)
        val phonePkg = dial.resolveActivity(pm)?.packageName
            ?: allApps.firstOrNull { it.name.contains("Phone", true) || it.name.contains("Dialer", true) }?.packageName
        phonePkg?.let {
            result.add(DockApp(it, labelFor(it), iconFor(it)))
        }

        // Messages
        val msg = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
        val msgPkg = msg.resolveActivity(pm)?.packageName
            ?: allApps.firstOrNull {
                it.name.contains("Message", true) || it.name.contains("SMS", true) || it.name.contains("MMS", true)
            }?.packageName
        if (msgPkg != null && result.none { it.packageName == msgPkg }) {
            result.add(DockApp(msgPkg, labelFor(msgPkg), iconFor(msgPkg)))
        }

        // Browser
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        val webPkg = web.resolveActivity(pm)?.packageName
            ?: allApps.firstOrNull {
                it.name.contains("Chrome", true) || it.name.contains("Browser", true) || it.name.contains("Firefox", true)
            }?.packageName
        if (webPkg != null && result.none { it.packageName == webPkg }) {
            result.add(DockApp(webPkg, labelFor(webPkg), iconFor(webPkg)))
        }

        // Camera
        val cam = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        val camPkg = cam.resolveActivity(pm)?.packageName
            ?: allApps.firstOrNull { it.name.contains("Camera", true) }?.packageName
        if (camPkg != null && result.none { it.packageName == camPkg }) {
            result.add(DockApp(camPkg, labelFor(camPkg), iconFor(camPkg)))
        }

        return result
    }

    // ---------- Torch ----------
    fun toggleTorch(context: Context, enable: Boolean): Boolean {
        return try {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull { camId ->
                cm.getCameraCharacteristics(camId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(id, enable)
            true
        } catch (_: Exception) {
            false
        }
    }

    // ---------- Audio ----------
    fun getMusicVolume(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.getStreamVolume(AudioManager.STREAM_MUSIC)
    }

    fun getMaxMusicVolume(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }

    fun setMusicVolume(context: Context, value: Int) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.setStreamVolume(AudioManager.STREAM_MUSIC, value.coerceIn(0, getMaxMusicVolume(context)), 0)
        } catch (_: Exception) {
        }
    }

    fun isSilentMode(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    fun toggleSilentMode(context: Context) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.ringerMode = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                AudioManager.RINGER_MODE_VIBRATE
            } else {
                AudioManager.RINGER_MODE_NORMAL
            }
        } catch (_: Exception) {
        }
    }

    // ---------- Brightness ----------
    fun canWriteSettings(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.System.canWrite(context)
        } else true
    }

    fun getSystemBrightness(context: Context): Int {
        return try {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        } catch (_: Exception) {
            128
        }
    }

    fun applyBrightness(activity: Activity, value: Int) {
        val clamped = value.coerceIn(1, 255)
        try {
            val lp = activity.window.attributes
            lp.screenBrightness = clamped / 255f
            activity.window.attributes = lp
        } catch (_: Exception) {
        }
        if (canWriteSettings(activity)) {
            try {
                Settings.System.putInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS, clamped)
            } catch (_: Exception) {
            }
        }
    }

    // ---------- Wallpaper ----------
    private fun wallpaperFile(context: Context): File = File(context.filesDir, "launcher_wallpaper.jpg")

    fun saveCustomWallpaper(context: Context, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            val bitmap = BitmapFactory.decodeStream(input)
            input.close()
            if (bitmap == null) return false
            FileOutputStream(wallpaperFile(context)).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun loadCustomWallpaper(context: Context): Bitmap? {
        return try {
            val f = wallpaperFile(context)
            if (!f.exists()) null else BitmapFactory.decodeFile(f.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun clearCustomWallpaper(context: Context) {
        try {
            wallpaperFile(context).delete()
        } catch (_: Exception) {
        }
    }

    fun setAsSystemWallpaper(context: Context, uri: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return false
            WallpaperManager.getInstance(context).setStream(input)
            input.close()
            true
        } catch (_: Exception) {
            false
        }
    }

    // ---------- Notification access ----------
    fun isNotificationAccessGranted(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(context.packageName)
    }

    // ---------- Update check (real GitHub API) ----------
    fun checkForUpdate(): UpdateInfo {
        val apiUrl = "https://api.github.com/repos/Nurislam2840/vivo-launcher/releases/latest"
        return try {
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "VivoLauncher-App")
            }
            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                return UpdateInfo(
                    latestVersion = "",
                    releaseTitle = "",
                    apkUrl = null,
                    pageUrl = "https://github.com/Nurislam2840/vivo-launcher/releases",
                    error = "HTTP $code (রিলিজ না থাকলে বা প্রাইভেট রিপো হলে 404 আসে)"
                )
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "unknown")
            val title = json.optString("name", tag)
            val page = json.optString("html_url", "https://github.com/Nurislam2840/vivo-launcher/releases")
            val assets = json.optJSONArray("assets")
            var apk: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name", "")
                    if (name.endsWith(".apk", true)) {
                        apk = a.optString("browser_download_url", null)
                        break
                    }
                }
            }
            UpdateInfo(tag, title, apk, page, null)
        } catch (e: Exception) {
            UpdateInfo(
                latestVersion = "",
                releaseTitle = "",
                apkUrl = null,
                pageUrl = "https://github.com/Nurislam2840/vivo-launcher/releases",
                error = e.message ?: "নেটওয়ার্ক সমস্যা"
            )
        }
    }
}