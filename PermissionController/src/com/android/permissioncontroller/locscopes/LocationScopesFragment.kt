package com.android.permissioncontroller.locscopes

import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.ext.locscopes.LocationScope
import android.os.Bundle
import android.text.InputType
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.view.MenuProvider
import androidx.preference.Preference
import com.android.permissioncontroller.R
import com.android.permissioncontroller.ext.PackageExtraConfigFragment
import com.android.permissioncontroller.ext.addMenuItem
import com.android.permissioncontroller.ext.addOrRemove
import com.android.permissioncontroller.ext.createFooterPreference
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.MainSwitchPreference
import java.util.Locale

/**
 * GraphiumOS Location Scopes: the app is told that it has the location permission, and gets the
 * location that is set here instead of the real one.
 */
class LocationScopesFragment : PackageExtraConfigFragment(), MenuProvider {
    lateinit var mainSwitch: MainSwitchPreference
    lateinit var locationPref: Preference
    lateinit var footer: FooterPreference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainSwitch = MainSwitchPreference(context_).apply {
            setTitle(R.string.locscopes_enable)
            setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) {
                    setLocationScopesEnabled(true)
                }
                true
            }
        }

        locationPref = Preference(context_).apply {
            key = "location"
            setTitle(R.string.locscopes_location)
            setOnPreferenceClickListener {
                showLocationDialog()
                true
            }
        }

        footer = createFooterPreference()

        requireActivity().addMenuProvider(this, this)

        update()
    }

    override fun update() {
        val ps = getGosPackageState()
        val enabled = ps.hasFlag(GosPackageStateFlag.LOCATION_SCOPES_ENABLED)

        addOrRemove(mainSwitch, !enabled)
        if (!enabled) {
            mainSwitch.isChecked = false
        }
        addOrRemove(locationPref, enabled)

        val scope = LocationScope.deserialize(ps)
        locationPref.summary = if (scope != null) {
            getString(R.string.locscopes_location_summary,
                    format(scope.latitude), format(scope.longitude), scope.accuracyMeters.toInt())
        } else {
            getString(R.string.locscopes_location_not_set)
        }

        footer.setSummary(if (enabled) R.string.locscopes_enabled_footer
                else R.string.locscopes_disabled_footer)
        addOrRemove(footer, true)

        requireActivity().invalidateMenu()
    }

    private fun format(v: Double) = String.format(Locale.ROOT, "%.5f", v)

    private fun showLocationDialog() {
        val current = LocationScope.deserialize(getGosPackageState())

        fun field(hint: Int, value: String?, signed: Boolean) = EditText(context_).apply {
            setHint(hint)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or
                    (if (signed) InputType.TYPE_NUMBER_FLAG_SIGNED else 0)
            value?.let { setText(it) }
        }

        val lat = field(R.string.locscopes_latitude, current?.let { format(it.latitude) }, true)
        val lon = field(R.string.locscopes_longitude, current?.let { format(it.longitude) }, true)
        val acc = field(R.string.locscopes_accuracy,
                (current?.accuracyMeters?.toInt() ?: DEFAULT_ACCURACY_METERS).toString(), false)

        val layout = LinearLayout(context_).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (resources.displayMetrics.density * 24).toInt()
            setPadding(pad, pad / 2, pad, 0)
            addView(lat)
            addView(lon)
            addView(acc)
        }

        AlertDialog.Builder(context_).run {
            setTitle(R.string.locscopes_location)
            setView(layout)
            setPositiveButton(android.R.string.ok) { _, _ ->
                val la = lat.text.toString().toDoubleOrNull()
                val lo = lon.text.toString().toDoubleOrNull()
                val ac = acc.text.toString().toFloatOrNull()
                if (la == null || lo == null || ac == null || !LocationScope.isValid(la, lo, ac)) {
                    toastManager.showToast(R.string.locscopes_invalid_location)
                    return@setPositiveButton
                }
                setLocation(LocationScope(la, lo, ac))
            }
            setNeutralButton(R.string.locscopes_clear_location) { _, _ ->
                setLocation(null)
            }
            setNegativeButton(android.R.string.cancel, null)
            show()
        }
    }

    private fun setLocation(scope: LocationScope?) {
        getGosPackageState().createEditor(pkgName, context_.user).run {
            setLocationScopes(scope?.serialize())
            applyOrPressBack()
        }
        update()
    }

    fun setLocationScopesEnabled(enabled: Boolean) {
        if (enabled) {
            if (LocationScopesUtils.revokeLocationPermissions(context_, pkgName)) {
                toastManager.showToast(R.string.locscopes_toast_location_permission_denied)
            }
        }

        GosPackageState.edit(pkgName, context_.user).run {
            setFlagState(GosPackageStateFlag.LOCATION_SCOPES_ENABLED, enabled)
            setLocationScopes(null)
            setKillUidAfterApply(true)
            setNotifyUidAfterApply(true)
            applyOrPressBack()
        }
    }

    override fun getTitle() = getText(R.string.location_scopes)

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        if (mainSwitch.parent == null) {
            val item = addMenuItem(R.string.cscopes_turn_off, menu)
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.string.cscopes_turn_off) {
            setLocationScopesEnabled(false)
            requireActivity().invalidateOptionsMenu()
            return true
        }
        return false
    }

    private companion object {
        const val DEFAULT_ACCURACY_METERS = 100
    }
}
