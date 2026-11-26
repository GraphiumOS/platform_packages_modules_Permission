package com.android.permissioncontroller.callscopes

import com.android.permissioncontroller.R
import com.android.permissioncontroller.ext.PackageExtraConfigActivity

class CallLogScopesActivity : PackageExtraConfigActivity() {

    override fun getNavGraphStart() =
            R.id.call_log_scopes
}