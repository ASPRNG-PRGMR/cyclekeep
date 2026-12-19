package dev.noobiegg.cyclekeep

import android.content.Context
import android.content.pm.PackageManager
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

data class ReleaseUpdate(val version: String, val tag: String, val apkUrl: String, val sha256: String, val size: Long)
data class DownloadedUpdate(val apk: File, val versionCode: Long)

/** Fetches only public release metadata and APKs. No history is sent to GitHub. */
object ReleaseUpdates {
    private const val API_URL = "https://api.github.com/repos/ASPRNG-PRGMR/cyclekeep/releases/latest"
    private const val MAX_APK_BYTES = 150L * 1024 * 1024
    private val versionPattern = Regex("v([0-9]+)\\.([0-9]+)\\.([0-9]+)")
    private val digestPattern = Regex("sha256:([0-9a-fA-F]{64})")

    fun parse(json: String, currentVersion: String): ReleaseUpdate? {
        val root = JSONObject(json)
        if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
        val tag = root.getString("tag_name")
        val match = versionPattern.matchEntire(tag) ?: return null
        val current = versionPattern.matchEntire("v$currentVersion") ?: return null
        val nextParts = match.groupValues.drop(1).map { it.toLongOrNull() ?: return null }
        val currentParts = current.groupValues.drop(1).map { it.toLongOrNull() ?: return null }
        val comparison = nextParts.zip(currentParts).map { (next, installed) -> next.compareTo(installed) }.firstOrNull { it != 0 } ?: 0
        if (comparison <= 0) return null
        val version = tag.removePrefix("v")
        val name = "cyclekeep-$version.apk"
        val assets = root.getJSONArray("assets")
        for (index in 0 until assets.length()) {
            val asset = assets.getJSONObject(index)
            if (asset.optString("name") != name || asset.optString("state") != "uploaded") continue
            val url = asset.getString("browser_download_url")
            if (url != "https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/$tag/$name") return null
            val size = asset.getLong("size")
            val digest = digestPattern.matchEntire(asset.optString("digest"))?.groupValues?.get(1) ?: return null
            if (size !in 1..MAX_APK_BYTES) return null
            return ReleaseUpdate(version, tag, url, digest.lowercase(), size)
        }
        return null
    }

    // Only a successful check with no update can suppress a later automatic check.
    fun canSkipCheck(installed: String, lastCurrentVersion: String?, elapsedMillis: Long): Boolean =
        installed == lastCurrentVersion && elapsedMillis in 0 until 24 * 60 * 60 * 1000L

    fun latest(installed: String, fetch: () -> String = ::fetchLatest): ReleaseUpdate? =
        parse(fetch(), installed)

    private fun fetchLatest(): String {
        val connection = URL(API_URL).openConnection() as HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.setRequestProperty("Cache-Control", "no-cache")
        connection.connectTimeout = 12_000
        connection.readTimeout = 12_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Cyclekeep-Android")
        return try {
            require(connection.responseCode == 200) { "GitHub update check is unavailable. Try again later." }
            val limit = 512 * 1024
            val bytes = connection.inputStream.use { it.readLimited(limit + 1) }
            require(bytes.size <= limit) { "The release information is too large." }
            bytes.toString(Charsets.UTF_8)
        } finally { connection.disconnect() }
    }

    private fun openDownload(url: String): HttpsURLConnection {
        var next = URL(url)
        repeat(4) {
            require(next.protocol == "https" && next.host in setOf("github.com", "release-assets.githubusercontent.com")) {
                "The release download was redirected to an unexpected host."
            }
            val connection = next.openConnection() as HttpsURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "Cyclekeep-Android")
            var downloading = false
            try {
                val code = connection.responseCode
                if (code == 200) {
                    downloading = true
                    return connection
                }
                val location = connection.getHeaderField("Location")
                require(code in 300..399 && location != null) { "Couldn’t download the release APK. Try again later." }
                next = URL(next, location)
            } finally {
                if (!downloading) connection.disconnect()
            }
        }
        throw IllegalArgumentException("The release download redirected too many times.")
    }

    fun downloadAndVerify(context: Context, update: ReleaseUpdate): DownloadedUpdate {
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(directory, "cyclekeep-update.apk")
        // The archive parser expects an APK file. Keep it outside the shared directory until verified.
        val partial = File.createTempFile("cyclekeep-download-", ".apk", context.cacheDir)
        val digest = MessageDigest.getInstance("SHA-256")
        try {
            val connection = openDownload(update.apkUrl)
            var length = 0L
            try {
                connection.inputStream.use { input ->
                    partial.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            length += count
                            require(length <= update.size && length <= MAX_APK_BYTES) { "The APK is larger than the release lists." }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }
            } finally { connection.disconnect() }
            require(length == update.size) { "The APK download is incomplete." }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            require(actual == update.sha256) { "The APK checksum does not match the release." }
            val versionCode = compatibleVersionCode(context, partial, update.version)
                ?: throw IllegalArgumentException("This APK does not match the release version, device, or installed app’s signing key.")
            require(partial.renameTo(target)) { "Couldn’t prepare the downloaded APK." }
            return DownloadedUpdate(target, versionCode)
        } finally {
            partial.delete()
        }
    }

    private fun compatibleVersionCode(context: Context, apk: File, version: String): Long? {
        val manager = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val installed = manager.getPackageInfo(context.packageName, flags)
        val downloaded = manager.getPackageArchiveInfo(apk.path, flags) ?: return null
        val currentSigners = installed.signingInfo?.apkContentsSigners ?: return null
        val newSigners = downloaded.signingInfo?.apkContentsSigners ?: return null
        val compatible = downloaded.packageName == context.packageName && downloaded.versionName == version &&
            downloaded.longVersionCode > installed.longVersionCode &&
            (downloaded.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) <= android.os.Build.VERSION.SDK_INT &&
            currentSigners.size == 1 && newSigners.size == 1 &&
            MessageDigest.isEqual(currentSigners[0].toByteArray(), newSigners[0].toByteArray())
        return downloaded.longVersionCode.takeIf { compatible }
    }
}
