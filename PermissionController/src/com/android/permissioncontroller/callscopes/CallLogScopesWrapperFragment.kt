package com.android.permissioncontroller.callscopes

import androidx.preference.PreferenceFragmentCompat
import com.android.permissioncontroller.permission.ui.handheld.PermissionsCollapsingToolbarBaseFragment

class CallLogScopesWrapperFragment : PermissionsCollapsingToolbarBaseFragment() {

    override fun createPreferenceFragment():
            PreferenceFragmentCompat {

        return CallLogScopesFragment()
    }
}