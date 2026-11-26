package com.android.permissioncontroller.callscopes

import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem

import androidx.core.view.MenuProvider

import com.android.permissioncontroller.R
import com.android.permissioncontroller.ext.PackageExtraConfigFragment
import com.android.permissioncontroller.ext.addMenuItem
import com.android.permissioncontroller.ext.addOrRemove
import com.android.permissioncontroller.ext.createFooterPreference
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.MainSwitchPreference

class CallLogScopesFragment : PackageExtraConfigFragment(), MenuProvider {

    lateinit var mainSwitch: MainSwitchPreference

    lateinit var footer: FooterPreference

    override fun onCreate(
        savedInstanceState: Bundle?
    ) {

        super.onCreate(
            savedInstanceState
        )

        mainSwitch = MainSwitchPreference(
            context_
        ).apply {

            setTitle(
                R.string.calllogscopes_enable
            )

            setOnPreferenceChangeListener { _, newValue ->

                setCallLogScopesEnabled(
                    newValue == true
                )

                true
            }
        }

        footer = createFooterPreference()

        requireActivity().addMenuProvider(
            this, this
        )

        update()
    }

    override fun update() {

        val state = getGosPackageState()

        val enabled = state.hasFlag(
            GosPackageStateFlag.CALL_LOG_SCOPES_ENABLED
        )

        mainSwitch.isChecked = enabled

        addOrRemove(
            mainSwitch, true
        )

        footer.summary = if (enabled) {

            getText(
                R.string.calllog_spoof_enabled
            )

        } else {

            getText(
                R.string.calllog_spoof_disabled
            )
        }

        addOrRemove(
            footer, true
        )

        requireActivity().invalidateMenu()
    }

    fun setCallLogScopesEnabled(
        enabled: Boolean
    ) {
        if (enabled) {

            CallLogScopesUtils.revokeCallLogPermissions(
                context_, pkgName
            )
        }
        GosPackageState.edit(
            pkgName, context_.user
        ).run {

            setFlagState(
                GosPackageStateFlag.CALL_LOG_SCOPES_ENABLED, enabled
            )

            setKillUidAfterApply(
                true
            )

            setNotifyUidAfterApply(
                true
            )

            applyOrPressBack()
        }
    }

    override fun getTitle() = getText(
        R.string.call_log_spoofing
    )

    override fun onCreateMenu(
        menu: Menu, inflater: MenuInflater
    ) {

        val item = addMenuItem(
            R.string.cscopes_turn_off, menu
        )

        item.setShowAsAction(
            MenuItem.SHOW_AS_ACTION_ALWAYS
        )
    }

    override fun onMenuItemSelected(
        item: MenuItem
    ): Boolean {

        when (item.itemId) {

            R.string.cscopes_turn_off -> {

                setCallLogScopesEnabled(
                    false
                )
            }

            else -> return false
        }

        return true
    }
}