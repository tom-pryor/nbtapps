// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store

import android.app.Application
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.ServiceLoader

/** Text made outside composition, including status messages shared by screens and notifications. */
internal interface StringSource {
    fun string(@StringRes id: Int, vararg args: Any?): String
    fun quantity(@PluralsRes id: Int, count: Int, vararg args: Any?): String
}

internal object AppStrings {
    @Volatile private var android: StringSource? = null

    // Local JVM tests have no Application. Only their classpath supplies a provider.
    private val host by lazy { ServiceLoader.load(StringSource::class.java).single() }
    val source: StringSource get() = android ?: host

    fun initialize(app: Application) {
        android = object : StringSource {
            override fun string(id: Int, vararg args: Any?): String =
                if (args.isEmpty()) app.getString(id) else app.getString(id, *args)

            override fun quantity(id: Int, count: Int, vararg args: Any?): String =
                app.resources.getQuantityString(id, count, *args)
        }
    }
}

internal fun appString(@StringRes id: Int, vararg args: Any?): String = AppStrings.source.string(id, *args)

internal fun quantityText(@PluralsRes id: Int, count: Int, vararg args: Any?): String =
    AppStrings.source.quantity(id, count, *args)
