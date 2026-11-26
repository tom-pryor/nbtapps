// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import androidx.activity.ComponentActivity
import com.nbtapps.store.model.AppRelease
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Play build's update of itself, which is none: Play updates it. Nothing is offered, not even a release that
 * this copy is older than, because the catalogue names a release before Play's review of it is done, and so before
 * Play can update to it. The build has no permission to install apps either (src/play/AndroidManifest.xml).
 */
object PlaySelfUpdate : SelfUpdate {
    private val idle: StateFlow<UpdateState> = MutableStateFlow<UpdateState>(UpdateState.Idle).asStateFlow()

    override fun offer(release: AppRelease?, installed: InstalledApp): AppUpdateOffer? = null

    override val state: StateFlow<UpdateState> = idle

    override fun start(release: AppRelease) = Unit

    override fun attach(activity: ComponentActivity) = Unit
}
