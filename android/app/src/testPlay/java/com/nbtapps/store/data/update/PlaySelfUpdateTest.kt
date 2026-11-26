// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Play build's update, which is none: Play updates the app. */
class PlaySelfUpdateTest {

    @Test
    fun `nothing is offered, not even a newer release that this copy could take`() {
        val newer = release("0.2.0", 200)
        assertEquals(AppUpdateOffer.Available(newer), appUpdate(newer, RUNNING))
        assertNull(PlaySelfUpdate.offer(newer, RUNNING))
        assertNull(PlaySelfUpdate.offer(newer, RUNNING.copy(certSha256 = OTHER_CERT)))
        assertNull(PlaySelfUpdate.offer(null, RUNNING))
    }

    @Test
    fun `starting an update does nothing, and the state stays idle`() {
        assertEquals(UpdateState.Idle, PlaySelfUpdate.state.value)
        PlaySelfUpdate.start(release("0.2.0", 200))
        assertEquals(UpdateState.Idle, PlaySelfUpdate.state.value)
    }
}
