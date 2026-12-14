package com.android.permissioncontroller.smsscopes

import android.Manifest
import android.content.Context
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.os.UserHandle
import com.android.permissioncontroller.ext.ScopesUtils

private val PERMISSION_GROUPS = setOf(
        Manifest.permission_group.SMS
)

object SmsScopesUtils {
    fun isSmsPermissionGroup(name: String) = PERMISSION_GROUPS.contains(name)

    @JvmStatic
    fun isSmsScopesEnabled(packageName: String, user: UserHandle): Boolean {
        return isSmsScopesEnabled(GosPackageState.get(packageName, user))
    }

    fun isSmsScopesEnabled(ps: GosPackageState): Boolean {
        return ps.hasFlag(GosPackageStateFlag.SMS_SCOPES_ENABLED)
    }

    // SMS Scopes covers reading messages only. Sending and receiving SMS keep their own
    // permissions, which some apps (e.g. for verification codes) need.
    fun revokeSmsPermissions(ctx: Context, pkgName: String): Boolean {
        return ScopesUtils.revokePermissions(ctx, pkgName, listOf(Manifest.permission.READ_SMS))
    }
}
