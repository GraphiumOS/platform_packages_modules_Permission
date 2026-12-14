package com.android.permissioncontroller.calscopes

import android.content.Intent
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.ext.calscopes.CalendarScope
import android.ext.calscopes.CalendarScopesApi
import android.ext.calscopes.CalendarScopesStorage
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.core.view.MenuProvider
import androidx.preference.PreferenceCategory
import com.android.permissioncontroller.R
import com.android.permissioncontroller.ext.PackageExtraConfigFragment
import com.android.permissioncontroller.ext.PreferenceWithImageButton
import com.android.permissioncontroller.ext.addMenuItem
import com.android.permissioncontroller.ext.addOrRemove
import com.android.permissioncontroller.ext.createCategory
import com.android.permissioncontroller.ext.createFooterPreference
import com.android.permissioncontroller.permission.ui.handheld.pressBack
import com.android.settingslib.widget.ActionButtonsPreference
import com.android.settingslib.widget.FooterPreference
import com.android.settingslib.widget.MainSwitchPreference
import java.util.function.Function

class CalendarScopesFragment : PackageExtraConfigFragment(), MenuProvider {
    lateinit var mainSwitch: MainSwitchPreference
    lateinit var actionButtons: ActionButtonsPreference

    lateinit var categories: Array<PreferenceCategory>

    lateinit var footer: FooterPreference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainSwitch = MainSwitchPreference(context_).apply {
            setTitle(R.string.calscopes_enable)
            setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) {
                    setCalendarScopesEnabled(true)
                }
                true
            }
        }

        actionButtons = ActionButtonsPreference(context).apply {
            setButton1Text(R.string.calscopes_btn_add_calendar)
            setButton1Icon(R.drawable.ic_calscopes_calendar)
            setButton1OnClickListener {
                showPickerDialog(CalendarScope.TYPE_CALENDAR)
            }

            setButton2Text(R.string.calscopes_btn_add_event)
            setButton2Icon(R.drawable.ic_calscopes_event)
            setButton2OnClickListener {
                showPickerDialog(CalendarScope.TYPE_EVENT)
            }
        }

        categories = arrayOf(
            createScopeTypeCategory(CalendarScope.TYPE_CALENDAR, R.string.calscopes_calendars),
            createScopeTypeCategory(CalendarScope.TYPE_EVENT, R.string.calscopes_events),
        )

        footer = createFooterPreference()

        requireActivity().addMenuProvider(this, this)

        update()
    }

    private fun createScopeTypeCategory(type: Int, label: Int): PreferenceCategory {
        return createCategory(label).apply {
            key = type.toString()
        }
    }

    override fun update() {
        val gosPackageState = getGosPackageState()
        val enabled = gosPackageState.hasFlag(GosPackageStateFlag.CALENDAR_SCOPES_ENABLED)

        addOrRemove(mainSwitch, !enabled)
        if (!enabled) {
            mainSwitch.isChecked = false
        }

        addOrRemove(actionButtons, enabled)

        categories.forEach { addOrRemove(it, enabled) }

        if (enabled) {
            updateCategories()
        }

        var footerSummary = 0

        if (enabled) {
            if (CalendarScopesStorage.isEmpty(gosPackageState)) {
                footerSummary = R.string.calscopes_empty_footer
            }
        } else {
            footerSummary = R.string.calscopes_disabled_footer
        }

        if (footerSummary != 0) {
            footer.setSummary(footerSummary)
        }

        addOrRemove(footer, footerSummary != 0)

        requireActivity().invalidateMenu()
    }

    fun updateCategories() {
        val model = callScopedCalendarProvider(CalendarScopesApi.METHOD_GET_VIEW_MODEL, arg = pkgName)

        if (model == null) {
            pressBack()
            return
        }

        for (category in categories) {
            category.removeAll()

            val typeStr: String = category.key
            val scopes = model.getParcelableArrayList(typeStr, CalendarScope::class.java)

            category.isVisible = scopes != null

            if (scopes == null) {
                continue
            }

            val type = typeStr.toInt()

            for (scope in scopes) {
                PreferenceWithImageButton(context).apply {
                    val scopeId = scope.id
                    val scopeTitle = scope.title
                    if (scopeTitle != null) {
                        title = scopeTitle
                        scope.summary?.let { summary = it }
                    } else {
                        title = getString(R.string.cscope_missing_item, scopeId)
                    }
                    setupButton(R.drawable.ic_item_remove, getText(R.string.cscope_btn_remove)) {
                        removeScope(type, scopeId)
                    }
                    isSelectable = false
                    key = "${type}_${scopeId}"
                }.let {
                    category.addPreference(it)
                }
            }
        }
    }

    /** Multi-choice dialog for adding and removing calendars or events. */
    fun showPickerDialog(type: Int) {
        val method = if (type == CalendarScope.TYPE_CALENDAR) {
            CalendarScopesApi.METHOD_GET_CALENDARS
        } else {
            CalendarScopesApi.METHOD_GET_UPCOMING_EVENTS
        }
        val res = callScopedCalendarProvider(method) ?: return
        val items = res.getParcelableArrayList(CalendarScopesApi.KEY_RESULT, CalendarScope::class.java)
                ?: return

        if (items.isEmpty()) {
            toastManager.showToast(if (type == CalendarScope.TYPE_CALENDAR)
                R.string.calscopes_no_calendars else R.string.calscopes_no_events)
            return
        }

        val alreadyAdded = CalendarScopesStorage.deserialize(getGosPackageState())
                .getIds(type).toSet()

        val labels = items.map {
            val summary = it.summary
            if (summary.isNullOrEmpty()) it.title ?: "" else "${it.title}\n$summary"
        }.toTypedArray<CharSequence>()
        val checked = BooleanArray(items.size) { alreadyAdded.contains(items[it].id) }

        AlertDialog.Builder(context_).run {
            setTitle(if (type == CalendarScope.TYPE_CALENDAR)
                R.string.calscopes_pick_calendar else R.string.calscopes_pick_event)
            setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            setPositiveButton(android.R.string.ok) { _, _ ->
                updateStorage { storage ->
                    var changed = false
                    for (i in items.indices) {
                        val id = items[i].id
                        if (checked[i]) {
                            if (alreadyAdded.contains(id)) {
                                continue
                            }
                            if (storage.count >= CalendarScopesStorage.MAX_COUNT_PER_PACKAGE) {
                                toastManager.showToast(R.string.scopes_list_is_full)
                                break
                            }
                            if (storage.add(type, id)) {
                                changed = true
                            }
                        } else if (alreadyAdded.contains(id)) {
                            if (storage.remove(type, id)) {
                                changed = true
                            }
                        }
                    }
                    changed
                }
            }
            setNegativeButton(android.R.string.cancel, null)
            show()
        }
    }

    fun callScopedCalendarProvider(method: String, args: Bundle? = null, arg: String? = null): Bundle? {
        return context_.contentResolver.call(
                CalendarScopesApi.SCOPED_CALENDAR_PROVIDER_AUTHORITY, method, arg, args)
    }

    fun removeScope(type: Int, id: Long) {
        updateStorage {
            val res = it.remove(type, id)
            if (!res) {
                // GosPackageState was racily modified elsewhere
                update()
            }
            res
        }
    }

    fun notifyContentObservers() {
        val i = Intent(CalendarScopesApi.ACTION_NOTIFY_CONTENT_OBSERVERS)
        i.`package` = pkgName
        context_.sendBroadcast(i)
    }

    fun updateStorage(action: Function<CalendarScopesStorage, Boolean>) {
        val packageState = getGosPackageState()
        val storage = CalendarScopesStorage.deserialize(packageState)

        if (!action.apply(storage)) {
            return
        }

        packageState.createEditor(pkgName, context_.user).run {
            setCalendarScopes(storage.serialize())
            applyOrPressBack()
        }

        notifyContentObservers()
    }

    fun setCalendarScopesEnabled(enabled: Boolean) {
        if (enabled) {
            if (CalendarScopesUtils.revokeCalendarPermissions(context_, pkgName)) {
                toastManager.showToast(R.string.calscopes_toast_all_calendar_permissions_denied)
            }
        }

        GosPackageState.edit(pkgName, context_.user).run {
            setFlagState(GosPackageStateFlag.CALENDAR_SCOPES_ENABLED, enabled)
            setCalendarScopes(null)
            setKillUidAfterApply(!enabled)
            setNotifyUidAfterApply(true)
            applyOrPressBack()
        }
    }

    override fun getTitle() = getText(R.string.calendar_scopes)

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        if (mainSwitch.parent == null) {
            val item = addMenuItem(R.string.cscopes_turn_off, menu)
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.string.cscopes_turn_off -> {
                val storage = CalendarScopesStorage.deserialize(getGosPackageState())
                if (storage.count == 0) {
                    setCalendarScopesEnabled(false)
                } else {
                    AlertDialog.Builder(context_).run {
                        setMessage(R.string.calscopes_turn_off_confirmation)
                        setPositiveButton(R.string.cscopes_turn_off) { _, _ ->
                            setCalendarScopesEnabled(false)
                            requireActivity().invalidateOptionsMenu()
                        }
                        show()
                    }
                }
            }

            else -> return false
        }

        return true
    }
}
