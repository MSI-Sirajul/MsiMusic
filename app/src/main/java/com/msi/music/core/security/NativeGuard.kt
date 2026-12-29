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

/**
 * JNI bridge to libmsiguard.so.
 *
 * Native methods are registered in JNI_OnLoad, so this class name and the
 * method signatures must stay in sync with app/src/main/cpp/native_guard.cpp.
 * The class is kept from obfuscation in proguard-rules.pro.
 */
internal object NativeGuard {
    init {
        System.loadLibrary("msiguard")
    }

    /** Returns a bitmask of environment findings (1 = rooted, 2 = debugged, 4 = hooked). */
    external fun checkEnvironment(): Int

    /**
     * Compares the APK signing certificate SHA-256 with the certificate configured
     * for this build and the known trusted release certificates.
     */
    external fun verifySignature(certSha256: String, configuredSha256: String): Boolean
}
