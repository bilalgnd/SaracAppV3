package com.bilalgnd.saracapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object AppUpdater {
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/bilalgnd/SaracAppV3/releases/latest"
    private const val AUTHORITY = "com.bilalgnd.saracapp.provider"
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private const val AUTO_CHECK_COOLDOWN_MS = 10L * 60L * 1000L
    @Volatile private var lastCheckAtMs: Long = 0L
    @Volatile private var checkInFlight: Boolean = false
    @Volatile private var isDialogShowing: Boolean = false
    @Volatile private var dismissedVersion: String? = null

    fun checkOnLaunch(activity: Activity) {
        if (checkInFlight || isDialogShowing) return
        dismissedVersion = null
        check(activity, manual = false)
    }

    fun checkIfDue(activity: Activity) {
        if (checkInFlight || isDialogShowing) return
        if (System.currentTimeMillis() - lastCheckAtMs < AUTO_CHECK_COOLDOWN_MS) return
        check(activity, manual = false)
    }

    fun check(activity: Activity, manual: Boolean = true) {
        synchronized(this) {
            if (checkInFlight) return
            checkInFlight = true
            lastCheckAtMs = System.currentTimeMillis()
        }
        if (manual) {
            dismissedVersion = null
            mainHandler.post {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    Toast.makeText(activity, "Güncelleme kontrol ediliyor...", Toast.LENGTH_SHORT).show()
                }
            }
        }
        executor.execute {
            try {
                val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "SaracApp-Android-Updater")
                }
                if (conn.responseCode != 200) {
                    conn.disconnect()
                    if (manual) mainHandler.post { Toast.makeText(activity, "Güncelleme kontrol edilemedi.", Toast.LENGTH_SHORT).show() }
                    return@execute
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").trim()
                val remoteVersion = tagName.removePrefix("v").removePrefix("V")
                val notes = json.optString("body", "").trim()
                val currentVersion = try {
                    activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "0.0.0"
                } catch (_: Exception) { "0.0.0" }

                if (!isNewerVersion(remoteVersion, currentVersion)) {
                    if (manual) mainHandler.post { Toast.makeText(activity, "Uygulama güncel (v$currentVersion).", Toast.LENGTH_SHORT).show() }
                    return@execute
                }

                val assets = json.optJSONArray("assets") ?: return@execute
                var apkUrl: String? = null
                var apkName: String? = null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    val name = a.optString("name", "")
                    if (name.startsWith("SaracApp-v", ignoreCase = true) &&
                        !name.contains("TV", ignoreCase = true) &&
                        name.endsWith(".apk", ignoreCase = true)
                    ) {
                        apkUrl = a.optString("browser_download_url", "")
                        apkName = name
                        break
                    }
                }
                if (apkUrl.isNullOrBlank()) return@execute
                if (!manual && remoteVersion == dismissedVersion) return@execute

                mainHandler.post {
                    if (activity.isFinishing || activity.isDestroyed) return@post
                    showUpdateDialog(activity, currentVersion, remoteVersion, notes, apkUrl, apkName ?: "SaracApp-update.apk")
                }
            } catch (_: Exception) {
                if (manual) mainHandler.post { Toast.makeText(activity, "Bağlantı hatası: güncelleme kontrol edilemedi.", Toast.LENGTH_SHORT).show() }
            } finally {
                checkInFlight = false
            }
        }
    }

    private fun showUpdateDialog(
        activity: Activity,
        currentVersion: String,
        remoteVersion: String,
        notes: String,
        apkUrl: String,
        apkName: String
    ) {
        if (isDialogShowing) return
        isDialogShowing = true
        val summary = buildString {
            append("Mevcut sürüm: v$currentVersion\nYeni sürüm: v$remoteVersion")
            if (notes.isNotBlank()) {
                append("\n\n")
                append(notes.take(400))
            }
        }
        AlertDialog.Builder(activity)
            .setTitle("Yeni Güncelleme (v$remoteVersion)")
            .setMessage(summary)
            .setPositiveButton("İndir ve Yükle") { _, _ ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
                    Toast.makeText(activity, "Lütfen bu uygulama için 'Bilinmeyen uygulamaları yükle' iznini açın.", Toast.LENGTH_LONG).show()
                    try {
                        activity.startActivity(
                            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
                        )
                    } catch (_: Exception) {}
                    return@setPositiveButton
                }
                downloadAndInstall(activity, apkUrl, apkName)
            }
            .setNegativeButton("Sonra") { _, _ ->
                dismissedVersion = remoteVersion
            }
            .setOnDismissListener {
                isDialogShowing = false
            }
            .show()
    }

    private fun downloadAndInstall(activity: Activity, apkUrl: String, apkName: String) {
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 36, 56, 20)
        }
        val statusTxt = TextView(activity).apply {
            text = "Güncelleme indiriliyor... %0"
            textSize = 14f
        }
        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            progress = 0
        }
        container.addView(statusTxt)
        container.addView(progressBar)

        val dlg = AlertDialog.Builder(activity)
            .setTitle("İndiriliyor")
            .setView(container)
            .setCancelable(false)
            .create()
        dlg.show()

        executor.execute {
            try {
                val updatesDir = File(activity.cacheDir, "updates").apply { mkdirs() }
                val outFile = File(updatesDir, apkName)
                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "SaracApp-Android-Updater")
                }
                val totalLen = conn.contentLengthLong
                var downloaded = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var read: Int
                        var lastPct = -1
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            if (totalLen > 0) {
                                val pct = ((downloaded * 100) / totalLen).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    mainHandler.post {
                                        progressBar.progress = pct
                                        statusTxt.text = "Güncelleme indiriliyor... %$pct"
                                    }
                                }
                            }
                        }
                    }
                }
                conn.disconnect()

                mainHandler.post {
                    try { dlg.dismiss() } catch (_: Exception) {}
                    try {
                        val uri = FileProvider.getUriForFile(activity, AUTHORITY, outFile)
                        val installIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        activity.startActivity(installIntent)
                    } catch (e: Exception) {
                        Toast.makeText(activity, "Kurulum başlatılamadı: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    try { dlg.dismiss() } catch (_: Exception) {}
                    Toast.makeText(activity, "İndirme hatası: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        if (remote.isBlank()) return false
        val rParts = remote.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val cParts = current.split(".").mapNotNull { it.filter { ch -> ch.isDigit() }.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }
}
