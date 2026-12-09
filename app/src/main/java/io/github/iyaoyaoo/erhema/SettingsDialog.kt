package io.github.iyaoyaoo.erhema

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

object SettingsDialog {

    fun show(
        activity: Activity,
        prefs: AppPrefs,
        currentUa: String,
        onApply: (String) -> Unit
    ) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_settings, null)
        val group = view.findViewById<RadioGroup>(R.id.ua_group)
        val input = view.findViewById<EditText>(R.id.ua_input)
        val error = view.findViewById<TextView>(R.id.ua_error)
        val current = view.findViewById<TextView>(R.id.ua_current)

        current.text = activity.getString(R.string.ua_current, currentUa)
        input.setText(prefs.customUa)
        when (prefs.uaMode) {
            UaMode.DEFAULT -> group.check(R.id.ua_default)
            UaMode.DESKTOP -> group.check(R.id.ua_desktop)
            UaMode.CUSTOM -> group.check(R.id.ua_custom)
        }
        input.isEnabled = group.checkedRadioButtonId == R.id.ua_custom
        group.setOnCheckedChangeListener { _, checkedId ->
            input.isEnabled = checkedId == R.id.ua_custom
            error.visibility = View.GONE
        }

        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.ua_title)
            .setView(view)
            .setPositiveButton(R.string.ua_apply, null)
            .setNegativeButton(R.string.ua_cancel, null)
            .setNeutralButton(R.string.ua_reset, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val existingCustom = prefs.customUa
                when (group.checkedRadioButtonId) {
                    R.id.ua_custom -> {
                        val value = input.text.toString().trim()
                        if (value.isEmpty()) {
                            prefs.save(UaMode.DEFAULT, "")
                            Toast.makeText(activity, R.string.ua_fallback_default, Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                            onApply(prefs.effectiveUa(activity))
                            return@setOnClickListener
                        }
                        if (!AppPrefs.isValidUa(value)) {
                            error.visibility = View.VISIBLE
                            error.text = if (value.length > 512) {
                                activity.getString(R.string.ua_error_length)
                            } else {
                                activity.getString(R.string.ua_error_chars)
                            }
                            return@setOnClickListener
                        }
                        prefs.save(UaMode.CUSTOM, value)
                    }

                    R.id.ua_desktop -> prefs.save(UaMode.DESKTOP, existingCustom)
                    else -> prefs.save(UaMode.DEFAULT, existingCustom)
                }
                dialog.dismiss()
                onApply(prefs.effectiveUa(activity))
            }

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                prefs.reset()
                Toast.makeText(activity, R.string.ua_fallback_default, Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                onApply(prefs.effectiveUa(activity))
            }
        }

        dialog.show()
    }
}
