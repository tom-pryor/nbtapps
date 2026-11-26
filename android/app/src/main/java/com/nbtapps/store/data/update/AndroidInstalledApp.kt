// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.nbtapps.store.data.crypto.sha256Hex

/** SHA-256 of the one certificate a package is signed with, or null when there is not exactly one to name. */
internal fun PackageInfo.certSha256(): String? {
    val signing = signingInfo ?: return null
    if (signing.hasMultipleSigners()) return null
    return signing.apkContentsSigners?.singleOrNull()?.let { sha256Hex(it.toByteArray()) }
}

/** The copy of the app that is running, as Android has it. */
fun installedApp(context: Context): InstalledApp {
    val info = context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
    )
    return InstalledApp(
        packageName = context.packageName,
        versionCode = info.longVersionCode,
        versionName = info.versionName.orEmpty(),
        certSha256 = info.certSha256(),
        sdk = Build.VERSION.SDK_INT,
        firstInstallTime = info.firstInstallTime,
        lastUpdateTime = info.lastUpdateTime,
    )
}
