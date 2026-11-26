// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.nbtapps.store.model.AppRelease
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The GitHub build's update of itself: it offers the catalogue's release of the app where this copy is older
 * ([appUpdate]), and [updater] downloads it and hands it to Android.
 */
class GithubSelfUpdate(
    private val updater: AppUpdater,
    /** Android's screen that asks the user about the update, until the activity has opened it: [SessionApkInstaller.confirmation]. */
    private val confirmation: MutableStateFlow<Intent?>,
) : SelfUpdate {

    override fun offer(release: AppRelease?, installed: InstalledApp): AppUpdateOffer? = appUpdate(release, installed)

    override val state: StateFlow<UpdateState> get() = updater.state

    override fun start(release: AppRelease) = updater.start(release)

    override fun attach(activity: ComponentActivity) {
        // Back from Android's settings, perhaps: an update that waited to be allowed goes on.
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) = updater.permissionMayHaveChanged()
        })
        // Android asks about an update of the app on a screen of its own, which only an app that is in front may
        // open. So it is opened from the activity, while it shows; a question that came while it did not waits
        // until it does.
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) {
                confirmation.collect { question ->
                    if (question != null) {
                        confirmation.value = null
                        activity.startActivity(question)
                    }
                }
            }
        }
    }
}
