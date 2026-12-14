package com.android.permissioncontroller.locscopes

import android.Manifest
import android.content.Context
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.os.UserHandle
import com.android.permissioncontroller.ext.ScopesUtils

private val PERMISSION_GROUPS = setOf(
        Manifest.permission_group.LOCATION
)

object LocationScopesUtils {
    fun isLocationPermissionGroup(name: String) = PERMISSION_GROUPS.contains(name)

    @JvmStatic
    fun isLocationScopesEnabled(packageName: String, user: UserHandle): Boolean {
        return isLocationScopesEnabled(GosPackageState.get(packageName, user))
    }

    fun isLocationScopesEnabled(ps: GosPackageState): Boolean {
        return ps.hasFlag(GosPackageStateFlag.LOCATION_SCOPES_ENABLED)
    }

    fun revokeLocationPermissions(ctx: Context, pkgName: String): Boolean {
        val perms = ScopesUtils.getGroupPerms(PERMISSION_GROUPS)
        return ScopesUtils.revokePermissions(ctx, pkgName, perms)
    }
}
