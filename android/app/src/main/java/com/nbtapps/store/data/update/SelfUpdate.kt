// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import androidx.activity.ComponentActivity
import com.nbtapps.store.model.AppRelease
import kotlinx.coroutines.flow.StateFlow

/** Where the app's update of itself stands. */
sealed interface UpdateState {
    /** Nothing is under way. */
    data object Idle : UpdateState

    /**
     * Android does not yet let this app install apps. The user allows that for each app, once, in Android's own
     * settings; the update goes on by itself when the app is back in front and it is allowed.
     */
    data object NeedsPermission : UpdateState

    data class Downloading(val bytes: Long, val total: Long) : UpdateState

    /** The download was what the catalogue described, and Android has it. */
    data object Installing : UpdateState

    /** Android is asking the user, on a screen of its own. */
    data object Confirming : UpdateState

    /** [reason] is for the user. Another try starts from the beginning. */
    data class Failed(val reason: String) : UpdateState
}

/**
 * The app's update of itself, as the screens see it. Each build has its own: the GitHub build (the debug and release
 * build types) updates itself from the release the official catalogue names, with `GithubSelfUpdate` in src/github/;
 * the Play build is updated by Play, and its `PlaySelfUpdate` in src/play/ offers nothing and does nothing.
 */
interface SelfUpdate {
    /**
     * What the catalogue's [release] of the app is to the copy that runs, [installed]: null where there is nothing
     * to offer, which in the Play build is always, since the catalogue names a release before Play has it.
     */
    fun offer(release: AppRelease?, installed: InstalledApp): AppUpdateOffer?

    /** How the update that was started last goes. */
    val state: StateFlow<UpdateState>

    /** Starts updating to [release], unless an update is under way. How it goes is in [state]. */
    fun start(release: AppRelease)

    /**
     * Lets the update use [activity], from its `onCreate`, for as long as it lives: Android lets only an app that
     * is in front open its screens, and the user may come back to it from Android's settings.
     */
    fun attach(activity: ComponentActivity)
}
