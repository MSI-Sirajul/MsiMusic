/*
 * Copyright (c) 2026 MSi Martínez Alvarado
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.msi.music.core.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.os.Process
import com.msi.music.BuildConfig
import java.security.MessageDigest
import java.util.Locale
import kotlin.system.exitProcess

/**
 * Runtime integrity checks for release builds.
 *
 * - Repackaged APKs (signing certificate mismatch) are terminated.
 * - Attached debuggers and hooking frameworks (Frida, Xposed, Zygisk, ...) are terminated.
 * - Rooted devices are only flagged via [isDeviceRooted]; legitimate rooted users are not blocked.
 */
object SecurityGuard {
    private const val FLAG_ROOTED = 1 shl 0
    private const val FLAG_DEBUGGED = 1 shl 1
    private const val FLAG_HOOKED = 1 shl 2

    @Volatile
    var isDeviceRooted: Boolean = false
        private set

    fun install(context: Context) {
        if (BuildConfig.DEBUG) return

        val environment = try {
            NativeGuard.checkEnvironment()
        } catch (error: Throwable) {
            terminate()
        }

        isDeviceRooted = environment and FLAG_ROOTED != 0

        val debuggerDetected = environment and FLAG_DEBUGGED != 0 ||
            Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        val hookDetected = environment and FLAG_HOOKED != 0
        val signatureValid = signingCertificateSha256(context)?.let { certHash ->
            try {
                NativeGuard.verifySignature(certHash, BuildConfig.SIGNING_CERT_SHA256)
            } catch (error: Throwable) {
                false
            }
        } ?: false

        if (!signatureValid || debuggerDetected || hookDetected) {
            terminate()
        }
    }

    private fun signingCertificateSha256(context: Context): String? {
        return try {
            val packageManager = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                ).signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                ).signatures
            }
            val certificate = signatures?.firstOrNull()?.toByteArray() ?: return null
            MessageDigest.getInstance("SHA-256")
                .digest(certificate)
                .joinToString(separator = "") { String.format(Locale.US, "%02x", it) }
        } catch (error: Throwable) {
            null
        }
    }

    private fun terminate(): Nothing {
        Process.killProcess(Process.myPid())
        exitProcess(0)
    }
}
