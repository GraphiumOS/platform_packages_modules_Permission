package com.android.permissioncontroller.locscopes

import android.content.Context
import android.content.pm.GosPackageState
import android.ext.locscopes.LocationScope
import android.os.UserHandle
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.android.permissioncontroller.R
import com.android.permissioncontroller.permission.ui.GrantPermissionsActivity
import com.android.permissioncontroller.permission.ui.handheld.ExtraPermissionLink

object LocationScopesLinks : ExtraPermissionLink() {

    override fun isVisible(ctx: Context, groupName: String, packageName: String, user: UserHandle): Boolean {
        return LocationScopesUtils.isLocationPermissionGroup(groupName)
    }

    override fun setupDialogButton(button: Button) {
        button.setText(R.string.setup_location_scopes)
    }

    override fun onDialogButtonClick(activity: GrantPermissionsActivity, packageName: String) {
        val intent = LocationScope.createConfigActivityIntent(packageName)
        @Suppress("DEPRECATION")
        activity.startActivityForResult(intent, GrantPermissionsActivity.REQ_CODE_SETUP_LOCATION_SCOPES)
    }

    override fun isAllowPermissionSettingsButtonBlocked(ctx: Context, packageName: String,
                                                        user: UserHandle): Boolean {
        return LocationScopesUtils.isLocationScopesEnabled(packageName, user)
    }

    override fun onAllowPermissionSettingsButtonClick(ctx: Context) {
        AlertDialog.Builder(ctx).run {
            setMessage(R.string.locscopes_allow_location_permission_blocked_msg)
            show()
        }
    }

    override fun getSettingsDeniedRadioButtonSuffix(ctx: Context, packageState: GosPackageState): String? {
        if (!LocationScopesUtils.isLocationScopesEnabled(packageState)) {
            return null
        }
        val scopes = ctx.getString(R.string.location_scopes)
        return " (+ $scopes)"
    }

    override fun getSettingsLinkText(ctx: Context): CharSequence {
        return ctx.getText(R.string.location_scopes)
    }

    override fun onSettingsLinkClick(ctx: Context, packageName: String, user: UserHandle) {
        val intent = LocationScope.createConfigActivityIntent(packageName)
        ctx.startActivityAsUser(intent, user)
    }
}
