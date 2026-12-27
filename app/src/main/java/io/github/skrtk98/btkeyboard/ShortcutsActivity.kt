package io.github.skrtk98.btkeyboard

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView

/** ショートカットバーのボタンを選び、並べ替える画面。 */
class ShortcutsActivity : SettingsScreen(R.layout.activity_shortcuts) {
    private var dialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        findViewById<View>(R.id.add).setOnClickListener { chooseShortcut() }
        findViewById<View>(R.id.reset).setOnClickListener { confirmReset() }
        showList()
    }

    override fun onDestroy() {
        dialog?.dismiss()
        super.onDestroy()
    }

    private fun save(shortcuts: List<Shortcut>) {
        preferences.shortcuts = shortcuts
        showList()
    }

    private fun showList() {
        val shortcuts = preferences.shortcuts
        list.removeAllViews()
        shortcuts.forEachIndexed { i, shortcut ->
            val row = layoutInflater.inflate(R.layout.shortcut_row, list, false)
            val name = shortcut.label(this, preferences)
            row.findViewById<TextView>(R.id.name).text = name
            shortcut.icon?.let { row.findViewById<ImageView>(R.id.icon).setImageResource(it) }
            fun button(id: Int, enabled: Boolean, change: (MutableList<Shortcut>) -> Unit) {
                row.findViewById<TextView>(id).run {
                    contentDescription = "$name $text"
                    isEnabled = enabled
                    setOnClickListener { save(shortcuts.toMutableList().also(change)) }
                }
            }
            button(R.id.move_up, i > 0) { it.add(i - 1, it.removeAt(i)) }
            button(R.id.move_down, i < shortcuts.lastIndex) { it.add(i + 1, it.removeAt(i)) }
            button(R.id.remove, true) { it.removeAt(i) }
            list.addView(row)
        }
        if (shortcuts.isEmpty()) {
            layoutInflater.inflate(R.layout.shortcut_empty, list, true)
        }
        findViewById<View>(R.id.add).isEnabled = shortcuts.size < MAX_SHORTCUTS
    }

    private fun chooseShortcut() {
        val rest = Preset.entries - preferences.shortcuts.toSet()
        val names = listOf(getString(R.string.custom_keys)) + rest.map { it.label(this, preferences) }
        dialog = AlertDialog.Builder(this)
            .setTitle(R.string.add)
            .setItems(names.toTypedArray()) { _, i ->
                if (i == 0) enterKeys() else save(preferences.shortcuts + rest[i - 1])
            }
            .show()
    }

    private fun enterKeys() {
        val content = layoutInflater.inflate(R.layout.dialog_keys, null)
        val boxes = Keys.modifierNames(preferences.mac).mapValues { (_, name) ->
            CheckBox(this).apply { text = name }
        }
        content.findViewById<LinearLayout>(R.id.modifiers).run { boxes.values.forEach(::addView) }
        val layout = preferences.layout
        val usages = layout.shortcutKeys.map { it.usage }
        val spinner = content.findViewById<Spinner>(R.id.key)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, usages.map(layout::keyName))
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        spinner.setSelection(usages.indexOf(letter('A')))
        dialog = AlertDialog.Builder(this)
            .setTitle(R.string.custom_keys)
            .setView(content)
            .setPositiveButton(R.string.add) { _, _ ->
                val modifiers = boxes.filterValues { it.isChecked }.keys.sum()
                save((preferences.shortcuts + Keys(modifiers, usages[spinner.selectedItemPosition])).distinct())
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmReset() {
        dialog = AlertDialog.Builder(this)
            .setMessage(R.string.reset_confirm)
            .setPositiveButton(R.string.reset) { _, _ -> save(Shortcut.DEFAULT) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private companion object {
        /** これより多いと、ボタンが指より小さくなる。 */
        const val MAX_SHORTCUTS = 16
    }
}
