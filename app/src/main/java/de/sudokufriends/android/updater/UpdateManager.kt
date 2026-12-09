package de.sudokufriends.android.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val tag: String,
    val version: String,
    val name: String,
    val url: String,
    val size: Long,
    val notes: String,
    val digest: String?,
)

/** Prüft GitHub Releases, lädt die APK und startet den Installer. */
class UpdateManager(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("sudokufriends_updates", Context.MODE_PRIVATE)
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun currentVersion(): String = try {
        @Suppress("DEPRECATION")
        app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "0"
    } catch (_: Exception) {
        "0"
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || app.packageManager.canRequestPackageInstalls()

    fun shouldAutoCheck(): Boolean =
        System.currentTimeMillis() - prefs.getLong(KEY_LAST_CHECK, 0L) > CHECK_INTERVAL_MS

    fun markChecked() {
        prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
    }

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(RELEASES_URL)
            .header("User-Agent", "SudokuFriends-Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body ?: return@withContext null
            val release = JSONObject(body.string())
            val tag = release.optString("tag_name").ifBlank { return@withContext null }
            val version = tag.removePrefix("v")
            if (!isNewer(version, currentVersion())) return@withContext null

            val assets = release.optJSONArray("assets") ?: return@withContext null
            var asset: JSONObject? = null
            for (i in 0 until assets.length()) {
                val candidate = assets.getJSONObject(i)
                if (candidate.optString("name").endsWith(".apk", ignoreCase = true)) {
                    asset = candidate
                    break
                }
            }
            val found = asset ?: return@withContext null
            val digest = found.optString("digest").ifBlank { null }
            UpdateInfo(
                tag = tag,
                version = version,
                name = found.optString("name", "SudokuFriends.apk"),
                url = found.optString("browser_download_url"),
                size = found.optLong("size"),
                notes = release.optString("body"),
                digest = digest,
            )
        }
    }

    private fun isNewer(candidate: String, current: String): Boolean {
        val a = parseVersion(candidate)
        val b = parseVersion(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av > bv
        }
        return false
    }

    private fun parseVersion(value: String): List<Int> =
        Regex("\\d+").findAll(value).map { it.value.toIntOrNull() ?: 0 }.toList()

    suspend fun download(info: UpdateInfo, onProgress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            val directory = File(
                app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "updates",
            ).apply { mkdirs() }
            val target = File(directory, info.name)
            val temporary = File(target.path + ".part")
            if (temporary.exists()) temporary.delete()

            val request = Request.Builder()
                .url(info.url)
                .header("User-Agent", "SudokuFriends-Android")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Download fehlgeschlagen (HTTP ${response.code})")
                }
                val body = response.body ?: throw IllegalStateException("Leere Antwort")
                val total = body.contentLength()
                FileOutputStream(temporary).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        var done = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            done += read
                            if (total > 0) onProgress((done * 100 / total).toInt().coerceIn(0, 100))
                        }
                    }
                }
            }
            if (!matchesDigest(temporary, info.digest)) {
                temporary.delete()
                throw IllegalStateException("Prüfsumme der Datei stimmt nicht")
            }
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                throw IllegalStateException("APK konnte nicht gespeichert werden")
            }
            onProgress(100)
            target
        }

    private fun matchesDigest(file: File, digest: String?): Boolean {
        if (digest.isNullOrBlank()) return true
        val expected = digest.removePrefix("sha256:").lowercase()
        val actual = MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes())
            .joinToString("") { "%02x".format(it) }
        return actual == expected
    }

    /** Vergleicht das Signaturzertifikat der installierten App mit dem der heruntergeladenen APK. */
    @Suppress("DEPRECATION")
    fun signaturesMatch(file: File): Boolean = try {
        val installed = app.packageManager.getPackageInfo(
            app.packageName,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
        val downloaded = app.packageManager.getPackageArchiveInfo(
            file.path,
            PackageManager.GET_SIGNING_CERTIFICATES,
        )
        val installedCerts = installed.signingInfo?.apkContentsSigners
            ?.map { it.toCharsString() }
            .orEmpty()
        val newCerts = downloaded?.signingInfo?.apkContentsSigners
            ?.map { it.toCharsString() }
            .orEmpty()
        installedCerts.isNotEmpty() && installedCerts == newCerts
    } catch (_: Exception) {
        true // Prüfung nicht möglich -> Installer entscheidet.
    }

    fun openUninstallSettings() {
        val intent = Intent(
            Intent.ACTION_UNINSTALL_PACKAGE,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
    }

    fun install(file: File) {
        val uri: Uri = FileProvider.getUriForFile(
            app,
            "${app.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        app.startActivity(intent)
    }

    fun openInstallSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${app.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(intent)
    }

    private companion object {
        const val RELEASES_URL =
            "https://api.github.com/repos/trstnjmn/sudokufriends-android/releases/latest"
        const val KEY_LAST_CHECK = "last_update_check"
        const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
    }
}
