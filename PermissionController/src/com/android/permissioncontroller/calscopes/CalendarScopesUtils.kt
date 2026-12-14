package com.android.permissioncontroller.calscopes

import android.Manifest
import android.content.Context
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.os.UserHandle
import com.android.permissioncontroller.ext.ScopesUtils

private val PERMISSION_GROUPS = setOf(
        Manifest.permission_group.CALENDAR
)

object CalendarScopesUtils {
    fun isCalendarPermissionGroup(name: String) = PERMISSION_GROUPS.contains(name)

    @JvmStatic
    fun isCalendarScopesEnabled(packageName: String, user: UserHandle): Boolean {
        return isCalendarScopesEnabled(GosPackageState.get(packageName, user))
    }

    fun isCalendarScopesEnabled(ps: GosPackageState): Boolean {
        return ps.hasFlag(GosPackageStateFlag.CALENDAR_SCOPES_ENABLED)
    }

    fun revokeCalendarPermissions(ctx: Context, pkgName: String): Boolean {
        val perms = ScopesUtils.getGroupPerms(PERMISSION_GROUPS)
        return ScopesUtils.revokePermissions(ctx, pkgName, perms)
    }
}
