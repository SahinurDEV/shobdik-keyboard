package io.github.devsahinur.keyboard.ime.panel

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.bangla.BanglaText
import io.github.devsahinur.keyboard.ime.layout.LayoutDef
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import io.github.devsahinur.keyboard.settings.Prefs

/**
 * Turn layouts on and off without leaving the keyboard. At most three can be on;
 * those are the ones the space-bar swipe and the globe key cycle through.
 */
@SuppressLint("ViewConstructor", "UseSwitchCompatOrMaterialCode")
class LayoutsPanel(
    context: Context,
    private val prefs: Prefs,
    private val all: List<LayoutDef>,
    private val theme: KeyboardTheme,
    private val onChanged: () -> Unit,
) : ScrollView(context) {

    private val dp = resources.displayMetrics.density
    private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val counter = TextView(context)
    private val switches = HashMap<String, Switch>()

    init {
        setBackgroundColor(theme.bg)
        addView(list)
        counter.apply {
            setTextColor(theme.hintText)
            textSize = 13f
            setPadding((16 * dp).toInt(), (8 * dp).toInt(), (16 * dp).toInt(), (4 * dp).toInt())
        }
        list.addView(counter)
        all.forEach { list.addView(row(it)) }
        updateCounter()
    }

    private fun row(layout: LayoutDef): LinearLayout {
        val sw = Switch(context).apply {
            isChecked = layout.id in prefs.enabledLayouts
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(theme.keyAccent, theme.keyFnText))
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(theme.keyAccent, theme.keyFn))
            setOnCheckedChangeListener { b, on -> toggle(layout, on) { b.isChecked = it } }
        }
        switches[layout.id] = sw
        val title = TextView(context).apply {
            text = layout.name
            textSize = 16f
            setTextColor(theme.keyText)
        }
        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(title)
            if (layout.beta) addView(badge(context.getString(R.string.badge_beta)))
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((16 * dp).toInt(), (6 * dp).toInt(), (12 * dp).toInt(), (6 * dp).toInt())
            minimumHeight = (52 * dp).toInt()
            addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(sw)
            setOnClickListener { sw.toggle() }
        }
    }

    private fun badge(text: String) = TextView(context).apply {
        this.text = text
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(theme.keyAccentText)
        background = GradientDrawable().apply { cornerRadius = 8 * dp; setColor(theme.keyAccent) }
        setPadding((6 * dp).toInt(), (1 * dp).toInt(), (6 * dp).toInt(), (1 * dp).toInt())
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = (8 * dp).toInt()
        }
    }

    private var reverting = false

    private fun toggle(layout: LayoutDef, on: Boolean, revert: (Boolean) -> Unit) {
        if (reverting) return
        val current = prefs.enabledLayouts.toMutableList()
        if (on && layout.id !in current) {
            if (current.size >= Prefs.MAX_LAYOUTS) {
                reverting = true; revert(false); reverting = false
                Toast.makeText(context, R.string.layouts_limit_toast, Toast.LENGTH_SHORT).show()
                return
            }
            current += layout.id
        } else if (!on) {
            if (current.size <= 1) {
                reverting = true; revert(true); reverting = false
                Toast.makeText(context, R.string.layouts_min_toast, Toast.LENGTH_SHORT).show()
                return
            }
            current -= layout.id
        }
        prefs.enabledLayouts = current
        updateCounter()
        onChanged()
    }

    private fun updateCounter() {
        val n = prefs.enabledLayouts.size
        val bn = resources.configuration.locales[0].language == "bn"
        fun num(i: Int) = if (bn) BanglaText.toBanglaDigits(i.toString()) else i.toString()
        val nText = num(n)
        val maxText = num(Prefs.MAX_LAYOUTS)
        counter.text = context.getString(R.string.layouts_counter, nText, maxText)
    }
}
