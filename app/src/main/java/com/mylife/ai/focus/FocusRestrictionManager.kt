package com.mylife.ai.focus

import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.Context

data class FocusLockCapability(
    val isModeAPinningSupported: Boolean,
    val isCurrentlyPinned: Boolean,
    val isModeBDeviceOwner: Boolean,
    val isModeBLockTaskPermitted: Boolean,
    val summary: String
)

/**
 * Transparently inspects Android-supported lock capabilities without
 * secretly activating Device Admin or misrepresenting consumer app permissions.
 */
object FocusRestrictionManager {

    fun inspectCapabilities(context: Context): FocusLockCapability {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

        val pkg = context.packageName
        val isDeviceOwner = runCatching { dpm?.isDeviceOwnerApp(pkg) == true }.getOrDefault(false)
        val isLockTaskPermitted = runCatching { dpm?.isLockTaskPermitted(pkg) == true }.getOrDefault(false)
        val isPinned = runCatching {
            am != null && am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        }.getOrDefault(false)

        val summary = when {
            isDeviceOwner && isLockTaskPermitted ->
                "Mode B Active (Managed Device Owner LockTask permitted)."
            isPinned ->
                "Mode A Active (Android App Screen Pinning locked). Emergency exit always available."
            else ->
                "Mode A Ready (App-Level Focus Lock + Screen Pinning). Mode B full-device Kiosk requires managed Device Owner provisioning."
        }

        return FocusLockCapability(
            isModeAPinningSupported = true,
            isCurrentlyPinned = isPinned,
            isModeBDeviceOwner = isDeviceOwner,
            isModeBLockTaskPermitted = isLockTaskPermitted,
            summary = summary
        )
    }
}
