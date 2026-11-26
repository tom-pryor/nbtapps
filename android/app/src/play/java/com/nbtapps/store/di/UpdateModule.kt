// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.di

import com.nbtapps.store.data.update.PlaySelfUpdate
import com.nbtapps.store.data.update.SelfUpdate
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The Play build has no update of its own: Play updates it. The GitHub build has a module of the same name that does. */
@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {
    @Provides
    fun provideSelfUpdate(): SelfUpdate = PlaySelfUpdate
}
