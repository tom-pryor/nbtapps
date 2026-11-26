// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import android.content.Intent
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The GitHub build's update as the screens use it: what it offers, and that starting it is the updater's update. */
class GithubSelfUpdateTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val body = apkBytes("0.2.0")
    private val newer = release("0.2.0", 200, body)
    private val installer = FakeApkInstaller()
    private val updater by lazy {
        AppUpdater(
            source = ApkSource(body),
            installed = RUNNING,
            dir = File(folder.root, "update"),
            inspector = { ApkFacts(APP_PACKAGE, 200, RELEASE_CERT) },
            installer = installer,
            busy = { false },
            scope = scope,
        )
    }
    private val selfUpdate by lazy { GithubSelfUpdate(updater, MutableStateFlow<Intent?>(null)) }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `it offers what the catalogue's release is to the copy that runs`() {
        assertEquals(AppUpdateOffer.Available(newer), selfUpdate.offer(newer, RUNNING))
        assertEquals(
            AppUpdateOffer.Blocked(newer, AppUpdateOffer.Reason.OTHER_KEY),
            selfUpdate.offer(newer, RUNNING.copy(certSha256 = OTHER_CERT)),
        )
        assertNull(selfUpdate.offer(release("0.1.0", 100), RUNNING))
        assertNull(selfUpdate.offer(null, RUNNING))
    }

    @Test
    fun `starting it downloads the release and hands it to Android, and its state is the updater's`() = runBlocking {
        assertEquals(UpdateState.Idle, selfUpdate.state.value)

        selfUpdate.start(newer)
        // The updater works on its own scope, in real time: each wait ends as soon as what it waits for is there.
        withTimeoutOrNull(10_000) {
            selfUpdate.state.first { it == UpdateState.Installing }
            installer.count.first { it == 1 }
        } ?: throw AssertionError("never handed to Android; the state was ${selfUpdate.state.value}")
        assertArrayEquals(body, installer.handed.single())
        assertEquals(updater.state.value, selfUpdate.state.value)
    }
}
