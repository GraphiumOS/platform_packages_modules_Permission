package com.android.permissioncontroller.smsscopes

import com.android.permissioncontroller.R
import com.android.permissioncontroller.ext.PackageExtraConfigActivity

class SmsScopesActivity : PackageExtraConfigActivity() {
    override fun getNavGraphStart() = R.id.sms_scopes
}
