// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** Android, as far as an install goes: it keeps what it was handed, and the test says what it answers. */
class FakeApkInstaller : ApkInstaller {
    /** No buffer: an answer is not sent until the updater has come for it, so it has dealt with the one before. */
    override val events = MutableSharedFlow<InstallEvent>()
    val handed = mutableListOf<ByteArray>()

    /** How many files it has been handed. The updater says it is installing a moment before the file is here. */
    val count = MutableStateFlow(0)
    var refusal: IOException? = null

    /** Whether the user has allowed the app to install apps. */
    var allowed = true

    override fun allowed() = allowed

    override suspend fun install(apk: File) {
        refusal?.let { throw it }
        handed += apk.readBytes()
        count.value = handed.size
    }
}
