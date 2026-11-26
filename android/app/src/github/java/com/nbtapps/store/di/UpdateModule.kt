// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.di

import android.content.Context
import com.nbtapps.store.data.catalogue.CatalogueSource
import com.nbtapps.store.data.jobs.JobRepository
import com.nbtapps.store.data.ssh.SshPort
import com.nbtapps.store.data.terminal.TerminalRepository
import com.nbtapps.store.data.update.ApkInstaller
import com.nbtapps.store.data.update.AppUpdater
import com.nbtapps.store.data.update.GithubSelfUpdate
import com.nbtapps.store.data.update.InstalledApp
import com.nbtapps.store.data.update.PackageManagerApkInspector
import com.nbtapps.store.data.update.SelfUpdate
import com.nbtapps.store.data.update.SessionApkInstaller
import com.nbtapps.store.data.whatsnew.WhatsNewRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope

/**
 * The GitHub build's update of itself: from the release the official catalogue names, it downloads its own APK and
 * hands it to Android through a [SessionApkInstaller]. The Play build has a module of the same name that offers none.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class UpdateModule {

    @Binds
    abstract fun bindApkInstaller(impl: SessionApkInstaller): ApkInstaller

    companion object {
        /** The app's update of itself. Its download is in the cache folder: it is of no use once it is installed. */
        @Provides
        @Singleton
        fun provideAppUpdater(
            @ApplicationContext context: Context,
            source: CatalogueSource,
            installed: InstalledApp,
            installer: ApkInstaller,
            jobs: JobRepository,
            terminal: TerminalRepository,
            port: SshPort,
            whatsNew: WhatsNewRepository,
            @ApplicationScope scope: CoroutineScope,
        ): AppUpdater = AppUpdater(
            source = source,
            installed = installed,
            dir = File(context.cacheDir, "update"),
            inspector = PackageManagerApkInspector(context),
            installer = installer,
            busy = { jobs.job.value?.needsPhone == true },
            scope = scope,
            terminalOpen = { terminal.state.value.active },
            portOn = { port.state.value.active },
            saveNotes = whatsNew::saveNotes,
        )

        /** What the screens use: the catalogue's release offered, the updater, and Android's questions. */
        @Provides
        @Singleton
        fun provideSelfUpdate(updater: AppUpdater, installer: SessionApkInstaller): SelfUpdate =
            GithubSelfUpdate(updater, installer.confirmation)
    }
}
