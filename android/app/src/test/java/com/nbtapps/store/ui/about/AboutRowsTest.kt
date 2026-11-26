// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.ui.about

import com.nbtapps.store.GITHUB_BUILD
import com.nbtapps.store.MainDispatcherRule
import com.nbtapps.store.PLAY_BUILD
import com.nbtapps.store.data.update.RUNNING
import com.nbtapps.store.data.whatsnew.VersionNotes
import com.nbtapps.store.ui.catalogue.longReleaseDate
import com.nbtapps.store.ui.catalogue.whatsNewByline
import com.nbtapps.store.ui.catalogue.whatsNewTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The words of the About page and of the pages opened from it: the rows, what they say and where they go, and
 * their view model; the title of what is new and the line under it, with the release date in long form, as the sheet
 * and the page show them, and what the page says with no notes; and the line over a licence's text that names the
 * projects under it.
 */
class AboutRowsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val notes = VersionNotes(900, "0.9.0", "2026-11-23", listOf("A terminal on the head unit"))

    private fun state(version: String = "0.9.0", notes: VersionNotes? = this.notes) = AboutUiState(version, notes)

    @Test
    fun `the version row gives the version name only, and opens nothing`() {
        assertEquals(AboutRow("Version", "0.9.0"), aboutRows(state()).first())
        assertEquals(AboutRow("Version", "0.9.0-trial"), aboutRows(state(version = "0.9.0-trial")).first())
    }

    @Test
    fun `what's new opens the page of the notes where the phone has them, and the changelog where it has none`() {
        assertEquals(
            AboutRow("What's new", "The notes of version 0.9.0", AboutTarget.WhatsNew),
            aboutRows(state()).last(),
        )
        assertEquals(
            AboutRow(
                "What's new",
                "The changelog on GitHub",
                AboutTarget.WebPage("https://github.com/tom-pryor/nbtapps/blob/main/CHANGELOG.md"),
            ),
            aboutRows(state(notes = null)).last(),
        )
    }

    @Test
    fun `under More are the licences and the app's page on GitHub, and no way into the set-up`() {
        assertEquals(
            listOf(
                AboutRow("Open-source licences", "The code this app includes", AboutTarget.Licences),
                AboutRow("NBTApps on GitHub", "Source, issues and releases", AboutTarget.WebPage("https://github.com/tom-pryor/nbtapps")),
            ),
            moreRows(GITHUB_BUILD),
        )
    }

    @Test
    fun `in the Play build the page on GitHub is for the source and issues, as its releases are not there`() {
        assertEquals(
            listOf(
                AboutRow("Open-source licences", "The code this app includes", AboutTarget.Licences),
                AboutRow("NBTApps on GitHub", "Source and issues", AboutTarget.WebPage("https://github.com/tom-pryor/nbtapps")),
            ),
            moreRows(PLAY_BUILD),
        )
    }

    @Test
    fun `the title and the line over the notes, with the release date where there is one`() {
        assertEquals("What's new in 0.9.0", whatsNewTitle(notes))
        assertEquals("NBTApps 0.9.0 · 23 November 2026", whatsNewByline("NBTApps", notes))
        assertEquals("NBTApps 0.9.0", whatsNewByline("NBTApps", notes.copy(released = null)))
        assertEquals("NBTApps 0.9.0", whatsNewByline("NBTApps", notes.copy(released = "")))
        assertEquals("NBTApps 0.9.0", whatsNewByline("NBTApps", notes.copy(released = " ")))
        assertEquals("The notes of version 0.9.0-trial aren't on this phone yet.", noNotesText("0.9.0-trial"))
    }

    @Test
    fun `a plain release date is written out in English, and anything else is shown as it comes`() {
        assertEquals("23 November 2026", longReleaseDate("2026-11-23"))
        assertEquals("5 January 2027", longReleaseDate("2027-01-05"))
        assertEquals("NBTApps 0.9.0 · 5 January 2027", whatsNewByline("NBTApps", notes.copy(released = "2027-01-05")))
        assertEquals("November 2026", longReleaseDate("November 2026"))
        assertEquals("2026-11-31", longReleaseDate("2026-11-31"))
        assertEquals("2026-11-23T10:00:00Z", longReleaseDate("2026-11-23T10:00:00Z"))
        assertEquals("NBTApps 0.9.0 · soon", whatsNewByline("NBTApps", notes.copy(released = "soon")))
    }

    @Test
    fun `the view model gives the version and the notes`() = runTest {
        val notesFlow = MutableStateFlow<VersionNotes?>(null)
        val viewModel = mainDispatcherRule.track(AboutViewModel(RUNNING, notesFlow))
        backgroundScope.launch(mainDispatcherRule.testDispatcher) { viewModel.uiState.collect {} }

        assertEquals(AboutUiState("0.1.0", notes = null), viewModel.uiState.value)
        notesFlow.value = notes
        assertEquals(AboutUiState("0.1.0", notes), viewModel.uiState.value)
    }

    @Test
    fun `a licence's line names the projects under it`() {
        assertEquals("The licence of Okio.", licenceUsedBy(listOf("Okio")))
        assertEquals("The licence of AndroidX, Okio and JSpecify.", licenceUsedBy(listOf("AndroidX", "Okio", "JSpecify")))
        assertEquals("", licenceUsedBy(emptyList()))
    }
}
