// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import android.content.pm.PackageInstaller
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the GitHub build says when Android does not install its update ([installFailure]). */
class AndroidUpdateTest {

    @Test
    fun `Android's refusals are put in words, with its own beside them`() {
        assertEquals("The update was cancelled.", installFailure(PackageInstaller.STATUS_FAILURE_ABORTED, "User rejected permissions"))
        assertEquals(
            "The update doesn't fit the app that is installed. (INSTALL_FAILED_UPDATE_INCOMPATIBLE)",
            installFailure(PackageInstaller.STATUS_FAILURE_CONFLICT, "INSTALL_FAILED_UPDATE_INCOMPATIBLE"),
        )
        assertEquals("The phone has no room for the update.", installFailure(PackageInstaller.STATUS_FAILURE_STORAGE, null))
        assertEquals("Android didn't install the update. (odd)", installFailure(PackageInstaller.STATUS_FAILURE, "odd"))
        assertEquals("Android didn't install the update.", installFailure(99, " "))
    }
}
