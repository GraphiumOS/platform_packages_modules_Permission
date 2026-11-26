package com.android.permissioncontroller.callscopes

import android.Manifest
import android.content.Context
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.os.UserHandle

import com.android.permissioncontroller.ext.ScopesUtils

private val PERMISSION_GROUPS =
    setOf(
        Manifest.permission_group.CALL_LOG
    )

object CallLogScopesUtils {

    fun isCallLogPermissionGroup(
        name: String
    ): Boolean {

        return PERMISSION_GROUPS.contains(
            name
        )
    }

    @JvmStatic
    fun isCallLogScopesEnabled(
        packageName: String,
        user: UserHandle
    ): Boolean {

        return isCallLogScopesEnabled(
            GosPackageState.get(
                packageName,
                user
            )
        )
    }

    fun isCallLogScopesEnabled(
        ps: GosPackageState
    ): Boolean {

        return ps.hasFlag(
            GosPackageStateFlag
                .CALL_LOG_SCOPES_ENABLED
        )
    }

    fun revokeCallLogPermissions(
        ctx: Context,
        pkgName: String
    ): Boolean {

        val perms =
            ScopesUtils
                .getGroupPerms(
                    PERMISSION_GROUPS
                )

        return ScopesUtils
            .revokePermissions(
                ctx,
                pkgName,
                perms
            )
    }
}