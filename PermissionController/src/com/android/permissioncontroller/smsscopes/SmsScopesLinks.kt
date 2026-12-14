package com.android.permissioncontroller.smsscopes

import android.content.Context
import android.content.pm.GosPackageState
import android.ext.smsscopes.SmsScopesApi
import android.os.UserHandle
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.android.permissioncontroller.R
import com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
import com.android.permissioncontroller.permission.ui.handheld.ExtraPermissionLink

object SmsScopesLinks : ExtraPermissionLink() {

    override fun isVisible(ctx: Context, groupName: String, packageName: String, user: UserHandle): Boolean {
        if (!SmsScopesUtils.isSmsPermissionGroup(groupName)) {
            return false
        }
        // the default SMS app manages the message store and needs full access
        return packageName != android.provider.Telephony.Sms.getDefaultSmsPackage(ctx)
    }

    override fun setupDialogButton(button: Button) {
        button.setText(R.string.setup_sms_scopes)
    }

    override fun onDialogButtonClick(activity: GrantPermissionsActivity, packageName: String) {
        val intent = SmsScopesApi.createConfigActivityIntent(packageName)
        @Suppress("DEPRECATION")
        activity.startActivityForResult(intent, GrantPermissionsActivity.REQ_CODE_SETUP_SMS_SCOPES)
    }

    override fun isAllowPermissionSettingsButtonBlocked(ctx: Context, packageName: String,
                                                        user: UserHandle): Boolean {
        return SmsScopesUtils.isSmsScopesEnabled(packageName, user)
    }

    override fun onAllowPermissionSettingsButtonClick(ctx: Context) {
        AlertDialog.Builder(ctx).run {
            setMessage(R.string.smsscopes_allow_sms_permission_blocked_msg)
            show()
        }
    }

    override fun getSettingsDeniedRadioButtonSuffix(ctx: Context, packageState: GosPackageState): String? {
        if (!SmsScopesUtils.isSmsScopesEnabled(packageState)) {
            return null
        }
        val scopes = ctx.getString(R.string.sms_scopes)
        return " (+ $scopes)"
    }

    override fun getSettingsLinkText(ctx: Context): CharSequence {
        return ctx.getText(R.string.sms_scopes)
    }

    override fun onSettingsLinkClick(ctx: Context, packageName: String, user: UserHandle) {
        val intent = SmsScopesApi.createConfigActivityIntent(packageName)
        ctx.startActivityAsUser(intent, user)
    }
}
