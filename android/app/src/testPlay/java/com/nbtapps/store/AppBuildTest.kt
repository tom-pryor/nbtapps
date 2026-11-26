// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store

import com.nbtapps.store.ui.about.moreRows
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Play build by its name, and on the About page, which does not send its users to GitHub for releases. */
class AppBuildTest {

    @Test
    fun `the build is the Play build, and About gives GitHub for the source and issues only`() {
        assertEquals("play", AppBuild.NAME)
        assertEquals("Source and issues", moreRows().last().detail)
    }
}
