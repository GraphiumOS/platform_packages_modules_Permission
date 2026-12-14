package com.android.permissioncontroller.callscopes

import android.content.Context
import android.content.pm.GosPackageState
import android.ext.callscopes.CallLogScopesApi
import android.os.UserHandle
import android.telecom.TelecomManager
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.android.permissioncontroller.R
import com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
import com.android.permissioncontroller.permission.ui.handheld.ExtraPermissionLink

object CallLogScopesLinks : ExtraPermissionLink() {

    override fun isVisible(ctx: Context, groupName: String, packageName: String, user: UserHandle): Boolean {
        if (!CallLogScopesUtils.isCallLogPermissionGroup(groupName)) {
            return false
        }

        // Dialer apps get call log access through the Dialer role and write to the call log,
        // which is fundamentally incompatible with Call Log Scopes
        val tm = ctx.getSystemService(TelecomManager::class.java)
        if (tm != null && (packageName == tm.systemDialerPackage
                        || packageName == tm.defaultDialerPackage)) {
            return false
        }
        return true
    }

    override fun setupDialogButton(button: Button) {
        button.setText(R.string.setup_call_log_scopes)
    }

    override fun onDialogButtonClick(activity: GrantPermissionsActivity, packageName: String) {
        val intent = CallLogScopesApi.createConfigActivityIntent(packageName)
        @Suppress("DEPRECATION")
        activity.startActivityForResult(intent, GrantPermissionsActivity.REQ_CODE_SETUP_CALL_LOG_SCOPES)
    }

    override fun isAllowPermissionSettingsButtonBlocked(ctx: Context, packageName: String,
                                                        user: UserHandle): Boolean {
        return CallLogScopesUtils.isCallLogScopesEnabled(packageName, user)
    }

    override fun onAllowPermissionSettingsButtonClick(ctx: Context) {
        AlertDialog.Builder(ctx).run {
            setMessage(R.string.calllogscopes_allow_calllog_permission_blocked_msg)
            show()
        }
    }

    override fun getSettingsDeniedRadioButtonSuffix(ctx: Context, packageState: GosPackageState): String? {
        if (!CallLogScopesUtils.isCallLogScopesEnabled(packageState)) {
            return null
        }

        val scopes = ctx.getString(R.string.call_log_scopes)
        return " (+ $scopes)"
    }

    override fun getSettingsLinkText(ctx: Context): CharSequence {
        return ctx.getText(R.string.call_log_scopes)
    }

    override fun onSettingsLinkClick(ctx: Context, packageName: String, user: UserHandle) {
        val intent = CallLogScopesApi.createConfigActivityIntent(packageName)
        ctx.startActivityAsUser(intent, user)
    }
}
