package com.android.permissioncontroller.calscopes

import android.content.Context
import android.content.pm.GosPackageState
import android.ext.calscopes.CalendarScopesApi
import android.os.UserHandle
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.android.permissioncontroller.R
import com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
import com.android.permissioncontroller.permission.ui.handheld.ExtraPermissionLink

object CalendarScopesLinks : ExtraPermissionLink() {

    override fun isVisible(ctx: Context, groupName: String, packageName: String, user: UserHandle): Boolean {
        return CalendarScopesUtils.isCalendarPermissionGroup(groupName)
    }

    override fun setupDialogButton(button: Button) {
        button.setText(R.string.setup_calendar_scopes)
    }

    override fun onDialogButtonClick(activity: GrantPermissionsActivity, packageName: String) {
        val intent = CalendarScopesApi.createConfigActivityIntent(packageName)
        @Suppress("DEPRECATION")
        activity.startActivityForResult(intent, GrantPermissionsActivity.REQ_CODE_SETUP_CALENDAR_SCOPES)
    }

    override fun isAllowPermissionSettingsButtonBlocked(ctx: Context, packageName: String,
                                                        user: UserHandle): Boolean {
        return CalendarScopesUtils.isCalendarScopesEnabled(packageName, user)
    }

    override fun onAllowPermissionSettingsButtonClick(ctx: Context) {
        AlertDialog.Builder(ctx).run {
            setMessage(R.string.calscopes_allow_calendar_permission_blocked_msg)
            show()
        }
    }

    override fun getSettingsDeniedRadioButtonSuffix(ctx: Context, packageState: GosPackageState): String? {
        if (!CalendarScopesUtils.isCalendarScopesEnabled(packageState)) {
            return null
        }
        val scopes = ctx.getString(R.string.calendar_scopes)
        return " (+ $scopes)"
    }

    override fun getSettingsLinkText(ctx: Context): CharSequence {
        return ctx.getText(R.string.calendar_scopes)
    }

    override fun onSettingsLinkClick(ctx: Context, packageName: String, user: UserHandle) {
        val intent = CalendarScopesApi.createConfigActivityIntent(packageName)
        ctx.startActivityAsUser(intent, user)
    }
}
