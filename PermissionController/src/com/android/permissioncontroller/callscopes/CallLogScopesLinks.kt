package com.android.permissioncontroller.callscopes

import android.Manifest
import android.content.Context
import android.content.pm.GosPackageState
import android.ext.callscopes.CallLogScopesApi
import android.os.UserHandle
import android.widget.Button
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AlertDialog
import com.android.permissioncontroller.R
import com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
import com.android.permissioncontroller.permission.ui.handheld.ExtraPermissionLink

object CallLogScopesLinks : ExtraPermissionLink() {

    override fun isVisible(
        ctx: Context,
        groupName: String,
        packageName: String,
        user: UserHandle
    ): Boolean {

        if (
            !CallLogScopesUtils
                .isCallLogPermissionGroup(
                    groupName
                )
        ) {
            return false
        }

        return packageName !=
                "com.google.android.dialer"
    }

    override fun setupDialogButton(
        button: Button
    ) {

        button.setText(
            R.string.call_log_scopes
        )
    }

    override fun onDialogButtonClick(
        activity: GrantPermissionsActivity,
        packageName: String
    ) {

        val intent =
            CallLogScopesApi
                .createConfigActivityIntent(
                    packageName
                )

        @Suppress("DEPRECATION")
        activity.startActivityForResult(
            intent,
            GrantPermissionsActivity
                .REQ_CODE_SETUP_CALL_LOG_SCOPES
        )
    }

    override fun
            isAllowPermissionSettingsButtonBlocked(
        ctx: Context,
        packageName: String,
        user: UserHandle
    ): Boolean {

        return CallLogScopesUtils
            .isCallLogScopesEnabled(
                packageName,
                user
            )
    }

    override fun
            onAllowPermissionSettingsButtonClick(
        ctx: Context
    ) {

        AlertDialog
            .Builder(ctx)
            .run {

                setMessage(
                   "Call Log spoofing is enabled"
                )

                show()
            }
    }

    override fun
            getSettingsDeniedRadioButtonSuffix(
        ctx: Context,
        packageState: GosPackageState
    ): String? {

        if (
            !CallLogScopesUtils
                .isCallLogScopesEnabled(
                    packageState
                )
        ) {
            return null
        }

        return " (+ Spoofed)"
    }

    override fun
            getSettingsLinkText(
        ctx: Context
    ): CharSequence {

        return ctx.getText(
            R.string.call_log_scopes
        )
    }

    @RequiresPermission(
        Manifest.permission
            .INTERACT_ACROSS_USERS
    )
    override fun onSettingsLinkClick(
        ctx: Context,
        packageName: String,
        user: UserHandle
    ) {

        val intent =
            CallLogScopesApi
                .createConfigActivityIntent(
                    packageName
                )

        ctx.startActivityAsUser(
            intent,
            user
        )
    }
}