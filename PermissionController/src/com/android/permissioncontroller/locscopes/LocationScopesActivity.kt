package com.android.permissioncontroller.locscopes

import com.android.permissioncontroller.R
import com.android.permissioncontroller.ext.PackageExtraConfigActivity

class LocationScopesActivity : PackageExtraConfigActivity() {
    override fun getNavGraphStart() = R.id.location_scopes
}
