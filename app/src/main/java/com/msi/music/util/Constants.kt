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

package com.msi.music.util

import com.msi.music.BuildConfig

object Constants {
    // Support Email
    const val SUPPORT_EMAIL = "ksa.sirajul.2026@gmail.com"

    // App-related URLs
    const val WEBSITE_LINK = "https://md-sirajul-islam.vercel.app"
    const val CHANGELOG_LINK = "https://github.com/msi-dev/MsiMusic"
    const val TERMS_OF_SERVICE_LINK = "https://github.com/msi-dev/MsiMusic"
    const val PRIVACY_POLICY_LINK = "https://github.com/msi-dev/MsiMusic"

    const val AUTHOR_GITHUB_URL = "https://github.com/msi-dev"
    const val APP_GITHUB_URL = "https://github.com/msi-dev/MsiMusic"
    const val ISSUE_TRACKER_LINK = "https://github.com/msi-dev/MsiMusic"
    const val COMMUNITY_LINK = "https://github.com/msi-dev/MsiMusic"
    const val FAQ_LINK = "https://github.com/msi-dev/MsiMusic"

    const val TRANSLATIONS_LINK = "https://github.com/msi-dev/MsiMusic"
    const val TELEGRAM_LINK = "https://t.me/sirajul26"

    // External Links
    const val DOWNLOAD_URL = BuildConfig.DOWNLOAD_URL
    const val DONATION_LINK = BuildConfig.DONATION_LINK

    const val USER_AGENT = "MSiMusic/${BuildConfig.VERSION_NAME} ($APP_GITHUB_URL)"
    const val SIMPLE_USER_AGENT = "MSiMusic/${BuildConfig.VERSION_NAME}"
}
