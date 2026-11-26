// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store

/** Which of the app's two builds from the one source this is. This is the GitHub build's, the debug build's too. */
object AppBuild {
    /**
     * "github" for the build that is released on GitHub and updates itself, and "play" for the build on Google Play,
     * which Play updates. Copy diagnostics names it, and the About page goes by it.
     */
    const val NAME = GITHUB_BUILD
}
