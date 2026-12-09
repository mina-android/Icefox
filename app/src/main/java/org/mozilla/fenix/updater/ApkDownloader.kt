/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.mozilla.fenix.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads an Icefox release APK into `cacheDir/updates/`, verifies its SHA-256 checksum,
 * and launches the Android package installer.
 */
object ApkDownloader {

    private const val UPDATES_CACHE_DIR = "updates"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val BUFFER_SIZE = 16 * 1024

    sealed class DownloadResult {
        data class Success(val apkFile: File) : DownloadResult()
        data class ChecksumMismatch(val expected: String, val actual: String) : DownloadResult()
        data class Error(val message: String) : DownloadResult()
    }

    /**
     * Downloads [info.apkDownloadUrl] into `cacheDir/updates/` and verifies its SHA-256 digest
     * if [info.checksumsUrl] is present.
     */
    suspend fun downloadAndVerify(
        context: Context,
        info: UpdateInfo,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): DownloadResult = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, UPDATES_CACHE_DIR).apply {
            if (exists()) {
                listFiles()?.forEach { it.delete() }
            } else {
                mkdirs()
            }
        }
        val targetFile = File(updatesDir, info.apkAssetName)

        try {
            val expectedHash = info.checksumsUrl?.let { checksumsUrl ->
                fetchExpectedSha256(checksumsUrl, info.apkAssetName)
            }

            val connection = (URL(info.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "Icefox/${BuildConfig.VERSION_NAME}")
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                connection.disconnect()
                return@withContext DownloadResult.Error("HTTP $responseCode")
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: info.apkSizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var lastReportedPercent = -1
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloadedBytes += read

                        val percent = if (totalBytes > 0L) {
                            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            -1
                        }
                        if (percent != lastReportedPercent || percent == 100) {
                            lastReportedPercent = percent
                            withContext(Dispatchers.Main) {
                                onProgress(percent, downloadedBytes, totalBytes)
                            }
                        }
                    }
                }
            }
            connection.disconnect()

            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (expectedHash != null && !actualHash.equals(expectedHash, ignoreCase = true)) {
                targetFile.delete()
                return@withContext DownloadResult.ChecksumMismatch(
                    expected = expectedHash,
                    actual = actualHash,
                )
            }

            DownloadResult.Success(targetFile)
        } catch (e: CancellationException) {
            targetFile.delete()
            throw e
        } catch (e: Exception) {
            targetFile.delete()
            DownloadResult.Error(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun fetchExpectedSha256(checksumsUrl: String, assetName: String): String? {
        val connection = (URL(checksumsUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "Icefox/${BuildConfig.VERSION_NAME}")
        }
        return try {
            if (connection.responseCode !in 200..299) {
                null
            } else {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                UpdateChecker.parseExpectedSha256(body, assetName)
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Returns `true` if the app is permitted to launch the package installer on this device.
     */
    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    /**
     * Opens the system "Install unknown apps" settings screen for Icefox.
     */
    fun createInstallPermissionIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /**
     * Launches the Android package installer for [apkFile] via [FileProvider].
     */
    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
