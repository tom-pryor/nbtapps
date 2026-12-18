// SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
// Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
package com.nbtapps.store.model

import com.nbtapps.store.R
import com.nbtapps.store.appString

/**
 * The app's own words for the protocol's codes. The agent sends an English message with every error, but that
 * one is for logs: what the user reads comes from here, so it can say what to do next.
 */
object AgentText {

    /** For the `error` of a response. */
    fun request(code: String): String = when (code) {
        "busy" -> appString(R.string.agent_busy)
        "not-found" -> appString(R.string.agent_plan_missing)
        "plan-stale" -> appString(R.string.agent_plan_stale)
        "too-late" -> appString(R.string.agent_too_late)
        "unsupported" -> appString(R.string.agent_unsupported)
        "unsupported-version" -> appString(R.string.agent_protocol_version)
        "forbidden" -> appString(R.string.agent_forbidden)
        "bad-request", "bad-state", "out-of-range" -> appString(R.string.agent_request_rejected)
        "unauthenticated", "auth-failed" -> appString(R.string.agent_unknown_phone)
        "rejected" -> appString(R.string.agent_declined)
        "try-later" -> appString(R.string.agent_try_later)
        else -> appString(R.string.agent_fault)
    }

    /** Why the agent cannot be started with the car, for the `reason` of [Autostart]: one of [AutostartReason]'s. */
    fun autostartReason(reason: String?): String = when (reason) {
        AutostartReason.PLUGIN_MISSING -> appString(R.string.plugin_missing)
        AutostartReason.PLUGIN_TOO_OLD -> appString(R.string.plugin_too_old)
        AutostartReason.NO_LAUNCHER -> appString(R.string.no_launcher)
        else -> appString(R.string.no_autostart)
    }

    /** For the `error` of `autostart.set`. */
    fun autostart(code: String): String = when (code) {
        AutostartReason.PLUGIN_MISSING, AutostartReason.PLUGIN_TOO_OLD, AutostartReason.NO_LAUNCHER -> autostartReason(code)
        "busy" -> appString(R.string.agent_updating)
        "io-error" -> appString(R.string.agent_write_error)
        "unsupported" -> appString(R.string.agent_switch_unsupported)
        else -> request(code)
    }

    /** For the `error` of `checks.run` and `checks.fix`. */
    fun check(code: String): String = when (code) {
        "stale" -> appString(R.string.check_stale)
        "busy" -> appString(R.string.job_busy)
        "not-found" -> appString(R.string.check_unknown)
        "unsupported" -> appString(R.string.check_remove_unsupported)
        "io-error" -> appString(R.string.check_remove_failed)
        "forbidden" -> appString(R.string.check_forbidden)
        else -> request(code)
    }

    /** For the `error` of `serial.reset`. */
    fun serialReset(code: String): String = when (code) {
        "busy" -> appString(R.string.job_busy)
        "io-error" -> appString(R.string.reset_failed)
        "unsupported" -> appString(R.string.reset_unsupported)
        else -> request(code)
    }

    /**
     * For the `error` of `system.restart`: the agent refuses it as `busy` while a job runs, while a restart is on its
     * way and while the agent is on trial.
     */
    fun restartRefusal(code: String): String = when (code) {
        "busy" -> appString(R.string.restart_busy)
        else -> request(code)
    }

    /**
     * For the `error` of `settings.get` and `settings.set`, where the app has no state of its own for it: `busy`,
     * `unsupported`, `not-found` and `invalid` each have one, with its own words (see
     * [com.nbtapps.store.data.settings.SettingsFailure]), and never come here.
     */
    fun settings(code: String): String = when (code) {
        "io-error" -> appString(R.string.settings_io_error)
        else -> request(code)
    }

    /** Where on the car's screen a phone is paired: what the agent repo's plugin calls its menu and the row in it. */
    val PAIR_ON_CAR: String get() = appString(R.string.pair_on_car)

    /** For the `error` of `pairing.issue`, which carries the code from the car's screen. */
    fun pairing(code: String): String = when (code) {
        "forbidden" -> appString(R.string.code_not_showing, PAIR_ON_CAR)
        "rejected" -> appString(R.string.code_mismatch)
        "bad-request" -> appString(R.string.code_length)
        "unsupported" -> appString(R.string.agent_pair_unsupported)
        else -> request(code)
    }

    /** For a `problems` entry of a plan and for the `error` of a failed step. [id] is the package it is about. */
    fun problem(code: String, id: String): String {
        val pkg = id.ifEmpty { appString(R.string.unnamed_package) }
        return when (code) {
            "no-offer" -> appString(R.string.package_download_first, pkg)
            "fetch-failed" -> appString(R.string.package_transfer_failed, pkg)
            "bad-manifest", "offer-mismatch", "bad-archive" -> appString(R.string.package_archive_mismatch, pkg)
            "unsupported-manifest", "agent-too-old" -> appString(R.string.package_needs_agent, pkg)
            "bad-signature" -> appString(R.string.package_untrusted, pkg)
            "reserved-id" -> appString(R.string.package_reserved, pkg)
            "key-mismatch" -> appString(R.string.package_different_source, pkg)
            "downgrade" -> appString(R.string.package_newer_installed, pkg)
            "already-installed" -> appString(R.string.package_already_installed, pkg)
            "not-installed" -> appString(R.string.package_not_installed, pkg)
            "required-by" -> appString(R.string.package_required, pkg)
            "conflict" -> appString(R.string.package_conflict, pkg)
            "file-owned" -> appString(R.string.package_would_overwrite, pkg)
            "stock-mismatch" -> appString(R.string.package_firmware_mismatch, pkg)
            "hmi-id-taken" -> appString(R.string.package_menu_id_taken, pkg)
            "no-space" -> appString(R.string.package_no_space)
            "hook-failed" -> appString(R.string.package_script_failed, pkg)
            "hook-timeout" -> appString(R.string.package_script_timeout, pkg)
            "io-error" -> appString(R.string.agent_write_error)
            "interrupted" -> appString(R.string.package_power_lost)
            else -> appString(R.string.package_fault, pkg)
        }
    }

    fun phase(phase: String?): String = when (phase) {
        "fetch" -> appString(R.string.transferring)
        "verify" -> appString(R.string.checking)
        "pre-install" -> appString(R.string.preparing)
        "backup" -> appString(R.string.backing_up)
        "files" -> appString(R.string.copying_files)
        "post-install" -> appString(R.string.finishing)
        "record" -> appString(R.string.recording)
        "pre-remove" -> appString(R.string.preparing_to_remove)
        "remove" -> appString(R.string.removing_files)
        "post-remove" -> appString(R.string.cleaning_up)
        "rollback" -> appString(R.string.undoing)
        else -> appString(R.string.job_working)
    }

    fun state(state: String): String = when (state) {
        JobState.FETCHING -> appString(R.string.transferring_to_the_head_unit)
        JobState.PAUSED -> appString(R.string.paused_the_link_dropped)
        JobState.INSTALLING -> appString(R.string.installing)
        JobState.RESTARTING -> appString(R.string.the_agent_is_restarting)
        JobState.SUCCEEDED -> appString(R.string.done)
        JobState.FAILED -> appString(R.string.failed)
        JobState.CANCELLED -> appString(R.string.stopped)
        else -> state
    }

    /** For the `reason` of `link.closing`: why the agent ended the link, and what there is to do about it. */
    fun closing(reason: String): String = when (reason) {
        LinkClosing.RESTARTING -> appString(R.string.agent_restarting)
        LinkClosing.STOPPING -> appString(R.string.agent_stopped)
        LinkClosing.FORGOTTEN -> appString(R.string.unknown_phone)
        LinkClosing.REPLACED -> appString(R.string.link_replaced)
        LinkClosing.SILENT -> appString(R.string.link_silent)
        LinkClosing.RESET -> appString(R.string.link_reset)
        LinkClosing.OTHER_LINK -> appString(R.string.link_superseded)
        else -> appString(R.string.link_closed_by_agent)
    }

    /** What a step does, such as "Upgrade Hello NBT 1.1.0 to 1.2.0". [name] is the package's display name. */
    fun step(action: String, name: String, version: String, oldVersion: String?): String = when (action) {
        "remove" -> appString(R.string.step_remove, name, version).trim()
        "upgrade" -> if (oldVersion != null) appString(R.string.step_upgrade_from, name, oldVersion, version) else appString(R.string.step_upgrade, name, version)
        else -> appString(R.string.step_install, name, version)
    }

    fun stepResult(result: String): String = when (result) {
        "done" -> appString(R.string.done)
        "failed" -> appString(R.string.failed_and_undone)
        "broken" -> appString(R.string.failed_and_could_not_be_fully_undone)
        "skipped" -> appString(R.string.not_attempted)
        else -> result
    }

    fun restart(kind: String): String? = when (kind) {
        RestartKind.HMI -> appString(R.string.restart_idrive_required)
        RestartKind.REBOOT -> appString(R.string.reboot_required)
        else -> null
    }
}
