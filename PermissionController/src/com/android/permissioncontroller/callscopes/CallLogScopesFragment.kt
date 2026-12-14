package com.android.permissioncontroller.callscopes

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.ext.callscopes.CallLogScope
import android.ext.callscopes.CallLogScopesApi
import android.ext.callscopes.CallLogScopesStorage
import android.net.Uri
import android.os.Bundle
import android.provider.BaseColumns
import android.provider.ContactsContract
import android.provider.ContactsPickerSessionContract
import android.util.SparseArray
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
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

class CallLogScopesFragment : PackageExtraConfigFragment(), MenuProvider {
    lateinit var mainSwitch: MainSwitchPreference
    lateinit var actionButtons: ActionButtonsPreference

    lateinit var categories: Array<PreferenceCategory>

    lateinit var footer: FooterPreference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainSwitch = MainSwitchPreference(context_).apply {
            setTitle(R.string.calllogscopes_enable)
            setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) {
                    setCallLogScopesEnabled(true)
                }
                true
            }
        }

        actionButtons = ActionButtonsPreference(context).apply {
            setButton1Text(R.string.calllogscopes_btn_add_call)
            setButton1Icon(R.drawable.ic_history)
            setButton1OnClickListener {
                showRecentCallsDialog()
            }

            setButton2Text(R.string.calllogscopes_btn_add_contact)
            setButton2Icon(R.drawable.ic_cscopes_contact)
            setButton2OnClickListener {
                launchPicker(CallLogScope.TYPE_CONTACT)
            }

            setButton3Text(R.string.calllogscopes_btn_add_number)
            setButton3Icon(R.drawable.ic_cscopes_number)
            setButton3OnClickListener {
                launchPicker(CallLogScope.TYPE_NUMBER)
            }
        }

        categories = arrayOf(
            createScopeTypeCategory(CallLogScope.TYPE_CALL, R.string.calllogscopes_calls),
            createScopeTypeCategory(CallLogScope.TYPE_CONTACT, R.string.calllogscopes_contacts),
            createScopeTypeCategory(CallLogScope.TYPE_NUMBER, R.string.calllogscopes_numbers),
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
        val enabled = gosPackageState.hasFlag(GosPackageStateFlag.CALL_LOG_SCOPES_ENABLED)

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
            if (CallLogScopesStorage.isEmpty(gosPackageState)) {
                footerSummary = R.string.calllogscopes_empty_footer
            }
        } else {
            footerSummary = R.string.calllogscopes_disabled_footer
        }

        if (footerSummary != 0) {
            footer.setSummary(footerSummary)
        }

        addOrRemove(footer, footerSummary != 0)

        requireActivity().invalidateMenu()
    }

    fun updateCategories() {
        val model = callScopedCallLogProvider(CallLogScopesApi.METHOD_GET_VIEW_MODEL, arg = pkgName)

        if (model == null) {
            pressBack()
            return
        }

        for (category in categories) {
            category.removeAll()

            val typeStr: String = category.key
            val scopes = model.getParcelableArrayList(typeStr, CallLogScope::class.java)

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
                    val detailsUri = scope.detailsUri
                    if (detailsUri != null) {
                        setOnPreferenceClickListener {
                            launchIntentView(detailsUri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)
                            true
                        }
                    } else {
                        isSelectable = false
                    }
                    key = "${type}_${scopeId}"
                }.let {
                    category.addPreference(it)
                }
            }
        }
    }

    fun launchIntentView(uri: Uri, type: String) {
        Intent(Intent.ACTION_VIEW).run {
            setDataAndType(uri, type)
            startActivityOrToast(this)
        }
    }

    fun showRecentCallsDialog() {
        val res = callScopedCallLogProvider(CallLogScopesApi.METHOD_GET_RECENT_CALLS) ?: return
        val calls = res.getParcelableArrayList(CallLogScopesApi.KEY_RESULT, CallLogScope::class.java)
                ?: return

        if (calls.isEmpty()) {
            toastManager.showToast(R.string.calllogscopes_no_calls)
            return
        }

        val alreadyAdded = CallLogScopesStorage.deserialize(getGosPackageState())
                .getIds(CallLogScope.TYPE_CALL).toSet()

        val items = calls.map { "${it.title}\n${it.summary}" }.toTypedArray<CharSequence>()
        val checked = BooleanArray(calls.size) { alreadyAdded.contains(calls[it].id) }

        AlertDialog.Builder(context_).run {
            setTitle(R.string.calllogscopes_pick_call)
            setMultiChoiceItems(items, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            setPositiveButton(android.R.string.ok) { _, _ ->
                updateStorage { storage ->
                    var changed = false
                    for (i in calls.indices) {
                        val id = calls[i].id
                        if (checked[i]) {
                            if (alreadyAdded.contains(id)) {
                                continue
                            }
                            if (storage.count >= CallLogScopesStorage.MAX_COUNT_PER_PACKAGE) {
                                toastManager.showToast(R.string.scopes_list_is_full)
                                break
                            }
                            if (storage.add(CallLogScope.TYPE_CALL, id)) {
                                changed = true
                            }
                        } else if (alreadyAdded.contains(id)) {
                            if (storage.remove(CallLogScope.TYPE_CALL, id)) {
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

    fun onPickerResult(type: Int, intent: Intent?) {
        if (intent == null) {
            return
        }

        val uris = ArrayList<Uri>()
        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i).uri?.let { uris.add(it) }
            }
        } else {
            intent.data?.let { uris.add(it) }
        }

        if (uris.isEmpty()) {
            return
        }

        val ids = getIdsFromUris(uris)

        if (ids == null) {
            val template = resources.getQuantityText(
                    R.plurals.calllogscopes_toast_unknown_scope, uris.size).toString()
            toastManager.showToast(String.format(template, uris.joinToString()))
            return
        }

        updateStorage { storage ->
            var res = false
            for (id in ids) {
                if (storage.count >= CallLogScopesStorage.MAX_COUNT_PER_PACKAGE) {
                    toastManager.showToast(R.string.scopes_list_is_full)
                    break
                }
                if (storage.add(type, id)) {
                    res = true
                }
            }
            res
        }
    }

    fun getIdsFromUris(uris: List<Uri>): LongArray? {
        val proj = arrayOf(BaseColumns._ID)
        val ids = arrayListOf<Long>()
        uris.forEach { uri ->
            context_.contentResolver.query(uri, proj, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    ids.add(cursor.getLong(0))
                }
            }
        }
        if (ids.isEmpty()) {
            return null
        }
        return ids.toLongArray()
    }

    fun callScopedCallLogProvider(method: String, args: Bundle? = null, arg: String? = null): Bundle? {
        return context_.contentResolver.call(
                CallLogScopesApi.SCOPED_CALL_LOG_PROVIDER_AUTHORITY, method, arg, args)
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
        val i = Intent(CallLogScopesApi.ACTION_NOTIFY_CONTENT_OBSERVERS)
        i.`package` = pkgName
        context_.sendBroadcast(i)
    }

    fun updateStorage(action: Function<CallLogScopesStorage, Boolean>) {
        val packageState = getGosPackageState()
        val storage = CallLogScopesStorage.deserialize(packageState)

        if (!action.apply(storage)) {
            return
        }

        packageState.createEditor(pkgName, context_.user).run {
            setCallLogScopes(storage.serialize())
            applyOrPressBack()
        }

        notifyContentObservers()
    }

    fun setCallLogScopesEnabled(enabled: Boolean) {
        if (enabled) {
            if (CallLogScopesUtils.revokeCallLogPermissions(context_, pkgName)) {
                toastManager.showToast(R.string.calllogscopes_toast_all_calllog_permissions_denied)
            }
        }

        GosPackageState.edit(pkgName, context_.user).run {
            setFlagState(GosPackageStateFlag.CALL_LOG_SCOPES_ENABLED, enabled)
            setCallLogScopes(null)
            setKillUidAfterApply(!enabled)
            setNotifyUidAfterApply(true)
            applyOrPressBack()
        }
    }

    override fun getTitle() = getText(R.string.call_log_scopes)

    class PickerActivityContract(val dataType: String, val scopeType: Int)
        : ActivityResultContract<Unit, Intent?>() {
        override fun createIntent(context: Context, input: Unit): Intent {
            if (scopeType == CallLogScope.TYPE_CONTACT) {
                return Intent(Intent.ACTION_PICK).apply {
                    type = dataType
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    putExtra(Intent.EXTRA_USE_SYSTEM_CONTACTS_PICKER, true)
                }
            } else {
                return Intent(ContactsPickerSessionContract.ACTION_PICK_CONTACTS).apply {
                    putStringArrayListExtra(
                        ContactsPickerSessionContract.EXTRA_PICK_CONTACTS_REQUESTED_DATA_FIELDS,
                        arrayListOf(dataType))
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
        }

        override fun parseResult(resultCode: Int, intent: Intent?): Intent? {
            return if (resultCode == Activity.RESULT_OK) intent else null
        }
    }

    val pickerLaunchers = run {
        val pairs = arrayOf(
            CallLogScope.TYPE_CONTACT to ContactsContract.Contacts.CONTENT_TYPE,
            CallLogScope.TYPE_NUMBER to ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE,
        )

        val launchers = SparseArray<ActivityResultLauncher<Unit>>()

        pairs.forEach {
            val scopeType = it.first
            val dataType = it.second

            val launcher = registerForActivityResult(PickerActivityContract(dataType, scopeType)) { intent ->
                onPickerResult(scopeType, intent)
            }

            launchers.put(scopeType, launcher)
        }

        launchers
    }

    fun launchPicker(scopeType: Int) {
        try {
            pickerLaunchers[scopeType].launch(Unit)
        } catch (e: ActivityNotFoundException) {
            toastManager.showToast(R.string.calllogscopes_toast_contacts_app_not_found)
        }
    }

    fun startActivityOrToast(i: Intent) {
        try {
            startActivity(i)
        } catch (e: ActivityNotFoundException) {
            toastManager.showToast(R.string.calllogscopes_toast_contacts_app_not_found)
        }
    }

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        if (mainSwitch.parent == null) {
            val item = addMenuItem(R.string.cscopes_turn_off, menu)
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.string.cscopes_turn_off -> {
                val storage = CallLogScopesStorage.deserialize(getGosPackageState())
                if (storage.count == 0) {
                    setCallLogScopesEnabled(false)
                } else {
                    AlertDialog.Builder(context_).run {
                        setMessage(R.string.calllogscopes_turn_off_confirmation)
                        setPositiveButton(R.string.cscopes_turn_off) { _, _ ->
                            setCallLogScopesEnabled(false)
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
