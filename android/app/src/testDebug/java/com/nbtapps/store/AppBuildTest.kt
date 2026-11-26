// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store

import com.nbtapps.store.ui.about.moreRows
import org.junit.Assert.assertEquals
import org.junit.Test

/** The debug build is the GitHub build, as the release build is: by its name, and on the About page. */
class AppBuildTest {

    @Test
    fun `the build is the GitHub build, and About says GitHub has its releases`() {
        assertEquals("github", AppBuild.NAME)
        assertEquals("Source, issues and releases", moreRows().last().detail)
    }
}
