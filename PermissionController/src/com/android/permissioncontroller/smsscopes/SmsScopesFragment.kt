package com.android.permissioncontroller.smsscopes

import android.content.Intent
import android.content.pm.GosPackageState
import android.content.pm.GosPackageStateFlag
import android.ext.smsscopes.SmsScope
import android.ext.smsscopes.SmsScopesApi
import android.ext.smsscopes.SmsScopesStorage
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

/** GraphiumOS SMS Scopes: read-only access to chosen conversations and to the app's messages. */
class SmsScopesFragment : PackageExtraConfigFragment(), MenuProvider {
    lateinit var mainSwitch: MainSwitchPreference
    lateinit var actionButtons: ActionButtonsPreference
    lateinit var categories: Array<PreferenceCategory>
    lateinit var footer: FooterPreference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mainSwitch = MainSwitchPreference(context_).apply {
            setTitle(R.string.smsscopes_enable)
            setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) {
                    setSmsScopesEnabled(true)
                }
                true
            }
        }

        actionButtons = ActionButtonsPreference(context).apply {
            setButton1Text(R.string.smsscopes_btn_add_conversation)
            setButton1Icon(R.drawable.ic_history)
            setButton1OnClickListener {
                showConversationsDialog()
            }

            setButton2Text(R.string.smsscopes_btn_own_messages)
            setButton2Icon(R.drawable.ic_cscopes_number)
            setButton2OnClickListener {
                addOwnMessagesScope()
            }
        }

        categories = arrayOf(
            createCategory(R.string.smsscopes_conversations).apply {
                key = SmsScope.TYPE_THREAD.toString()
            },
            createCategory(R.string.smsscopes_own_messages_category).apply {
                key = SmsScope.TYPE_OWN_MESSAGES.toString()
            },
        )

        footer = createFooterPreference()

        requireActivity().addMenuProvider(this, this)

        update()
    }

    override fun update() {
        val ps = getGosPackageState()
        val enabled = ps.hasFlag(GosPackageStateFlag.SMS_SCOPES_ENABLED)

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
            if (SmsScopesStorage.isEmpty(ps)) {
                footerSummary = R.string.smsscopes_empty_footer
            }
        } else {
            footerSummary = R.string.smsscopes_disabled_footer
        }
        if (footerSummary != 0) {
            footer.setSummary(footerSummary)
        }
        addOrRemove(footer, footerSummary != 0)

        requireActivity().invalidateMenu()
    }

    fun updateCategories() {
        val model = callScopedProvider(SmsScopesApi.METHOD_GET_VIEW_MODEL, arg = pkgName)
        if (model == null) {
            pressBack()
            return
        }

        for (category in categories) {
            category.removeAll()
            val typeStr: String = category.key
            val scopes = model.getParcelableArrayList(typeStr, SmsScope::class.java)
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

    fun showConversationsDialog() {
        val res = callScopedProvider(SmsScopesApi.METHOD_GET_THREADS) ?: return
        val threads = res.getParcelableArrayList(SmsScopesApi.KEY_RESULT, SmsScope::class.java)
                ?: return
        if (threads.isEmpty()) {
            toastManager.showToast(R.string.smsscopes_no_conversations)
            return
        }

        val alreadyAdded = SmsScopesStorage.deserialize(getGosPackageState())
                .getIds(SmsScope.TYPE_THREAD).toSet()
        val labels = threads.map {
            val summary = it.summary
            if (summary.isNullOrEmpty()) it.title ?: "" else "${it.title}\n$summary"
        }.toTypedArray<CharSequence>()
        val checked = BooleanArray(threads.size) { alreadyAdded.contains(threads[it].id) }

        AlertDialog.Builder(context_).run {
            setTitle(R.string.smsscopes_pick_conversation)
            setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            setPositiveButton(android.R.string.ok) { _, _ ->
                updateStorage { storage ->
                    var changed = false
                    for (i in threads.indices) {
                        val id = threads[i].id
                        if (checked[i]) {
                            if (alreadyAdded.contains(id)) {
                                continue
                            }
                            if (storage.count >= SmsScopesStorage.MAX_COUNT_PER_PACKAGE) {
                                toastManager.showToast(R.string.scopes_list_is_full)
                                break
                            }
                            if (storage.add(SmsScope.TYPE_THREAD, id)) {
                                changed = true
                            }
                        } else if (alreadyAdded.contains(id)) {
                            if (storage.remove(SmsScope.TYPE_THREAD, id)) {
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

    private fun addOwnMessagesScope() {
        updateStorage {
            if (it.getIds(SmsScope.TYPE_OWN_MESSAGES).isNotEmpty()) {
                return@updateStorage false
            }
            if (it.count >= SmsScopesStorage.MAX_COUNT_PER_PACKAGE) {
                toastManager.showToast(R.string.scopes_list_is_full)
                return@updateStorage false
            }
            // the ID is unused for this scope type
            it.add(SmsScope.TYPE_OWN_MESSAGES, 0L)
        }
    }

    fun callScopedProvider(method: String, args: Bundle? = null, arg: String? = null): Bundle? {
        return context_.contentResolver.call(
                SmsScopesApi.SCOPED_MMS_SMS_PROVIDER_AUTHORITY, method, arg, args)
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
        val i = Intent(SmsScopesApi.ACTION_NOTIFY_CONTENT_OBSERVERS)
        i.`package` = pkgName
        context_.sendBroadcast(i)
    }

    fun updateStorage(action: Function<SmsScopesStorage, Boolean>) {
        val packageState = getGosPackageState()
        val storage = SmsScopesStorage.deserialize(packageState)
        if (!action.apply(storage)) {
            return
        }
        packageState.createEditor(pkgName, context_.user).run {
            setSmsScopes(storage.serialize())
            applyOrPressBack()
        }
        notifyContentObservers()
    }

    fun setSmsScopesEnabled(enabled: Boolean) {
        if (enabled) {
            if (SmsScopesUtils.revokeSmsPermissions(context_, pkgName)) {
                toastManager.showToast(R.string.smsscopes_toast_read_sms_permission_denied)
            }
        }
        GosPackageState.edit(pkgName, context_.user).run {
            setFlagState(GosPackageStateFlag.SMS_SCOPES_ENABLED, enabled)
            setSmsScopes(null)
            setKillUidAfterApply(!enabled)
            setNotifyUidAfterApply(true)
            applyOrPressBack()
        }
    }

    override fun getTitle() = getText(R.string.sms_scopes)

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        if (mainSwitch.parent == null) {
            val item = addMenuItem(R.string.cscopes_turn_off, menu)
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        if (item.itemId != R.string.cscopes_turn_off) {
            return false
        }
        val storage = SmsScopesStorage.deserialize(getGosPackageState())
        if (storage.count == 0) {
            setSmsScopesEnabled(false)
        } else {
            AlertDialog.Builder(context_).run {
                setMessage(R.string.smsscopes_turn_off_confirmation)
                setPositiveButton(R.string.cscopes_turn_off) { _, _ ->
                    setSmsScopesEnabled(false)
                    requireActivity().invalidateOptionsMenu()
                }
                show()
            }
        }
        return true
    }
}
