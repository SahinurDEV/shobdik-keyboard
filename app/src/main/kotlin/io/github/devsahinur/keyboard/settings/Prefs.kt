package io.github.devsahinur.keyboard.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Every setting, kept in one SharedPreferences file on the phone.
 * The keyboard reads these synchronously when it opens, so nothing here is async.
 */
class Prefs(context: Context) {
    val sp: SharedPreferences = context.applicationContext.getSharedPreferences("typenova", Context.MODE_PRIVATE) // file name kept so settings survive the rename

    /** Layouts in switching order. At most [MAX_LAYOUTS], at least one. */
    var enabledLayouts: List<String>
        get() = sp.getString(K_LAYOUTS, null)?.split(',')?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_LAYOUTS
        set(v) = sp.edit().putString(K_LAYOUTS, v.distinct().take(MAX_LAYOUTS).joinToString(",")).apply()

    var currentLayout: String
        get() = sp.getString(K_CURRENT, null) ?: enabledLayouts.first()
        set(v) = sp.edit().putString(K_CURRENT, v).apply()

    var themeId by string("theme", "modern_light")
    var followSystemTheme by bool("theme_follow_system", true)
    var darkThemeId by string("theme_dark", "modern_dark")

    var numberRow by bool("number_row", false)
    var banglaDigits by bool("bangla_digits", true)
    var showGlobe by bool("show_globe", false)
    var showEmojiKey by bool("show_emoji_key", true)
    var keyHints by bool("key_hints", true)
    var spaceSwipeSwitch by bool("space_swipe_switch", true)
    var keyPreview by bool("key_preview", true)
    /** Key press, popup and panel animations (also off when the phone turns animations off). */
    var animations by bool("animations", true)
    var keySound by bool("key_sound", false)
    var soundVolume by float("sound_volume", 0.4f)
    var vibrate by bool("vibrate", true)
    var vibrateMs by int("vibrate_ms", 15)
    var longPressMs by int("long_press_ms", 350)
    /** Keyboard height, percent of the default. */
    var heightPercent by int("height_percent", 100)
    var heightPercentLandscape by int("height_percent_land", 100)
    var keyGapScale by int("key_gap_percent", 100)
    var keyRadius by int("key_radius_dp", 10)
    var oneHanded by string("one_handed", "off") // off | left | right

    var autoCapitalize by bool("auto_capitalize", true)
    var doubleSpacePeriod by bool("double_space_period", true)
    var suggestions by bool("suggestions", true)
    var learnWords by bool("learn_words", true)
    var phoneticDictionary by bool("phonetic_dictionary", true)
    var autoSpaceAfterPick by bool("auto_space_after_pick", true)
    var nextWord by bool("next_word", true)
    var autoCorrect by bool("auto_correct", true)
    var blockOffensive by bool("block_offensive", true)

    var deleteSwipeWord by bool("gesture_delete_swipe", true)
    var symbolShortcuts by bool("gesture_symbol_shortcuts", true)
    var spaceCursorMove by bool("gesture_space_cursor", true)
    var swipeUpShift by bool("gesture_swipe_up_shift", false)
    var volumeCursor by bool("volume_cursor", false)

    var clipboardHistory by bool("clipboard_history", true)
    var clipboardKeepHours by int("clipboard_keep_hours", 24)

    /** Toolbar buttons in order, from [ToolbarItem]. */
    var toolbar: List<String>
        get() = sp.getString("toolbar", null)?.split(',')?.filter { it.isNotBlank() } ?: DEFAULT_TOOLBAR
        set(v) = sp.edit().putString("toolbar", v.joinToString(",")).apply()

    /** Emoji used lately, newest first. */
    var recentEmoji: List<String>
        get() = sp.getString("recent_emoji", null)?.split('\u0001')?.filter { it.isNotEmpty() }.orEmpty()
        set(v) = sp.edit().putString("recent_emoji", v.distinct().take(32).joinToString("\u0001")).apply()

    var onboardingDone by bool("onboarding_done", false)

    // ---- tiny delegates ----
    private fun string(key: String, def: String) = Delegate({ sp.getString(key, def) ?: def }, { sp.edit().putString(key, it).apply() })
    private fun bool(key: String, def: Boolean) = Delegate({ sp.getBoolean(key, def) }, { sp.edit().putBoolean(key, it).apply() })
    private fun int(key: String, def: Int) = Delegate({ sp.getInt(key, def) }, { sp.edit().putInt(key, it).apply() })
    private fun float(key: String, def: Float) = Delegate({ sp.getFloat(key, def) }, { sp.edit().putFloat(key, it).apply() })

    class Delegate<T>(private val get: () -> T, private val set: (T) -> Unit) {
        operator fun getValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>): T = get()
        operator fun setValue(thisRef: Any?, p: kotlin.reflect.KProperty<*>, value: T) = set(value)
    }

    companion object {
        const val MAX_LAYOUTS = 3
        const val K_LAYOUTS = "enabled_layouts"
        const val K_CURRENT = "current_layout"
        val DEFAULT_LAYOUTS = listOf("en_qwerty", "bn_avro", "bn_jatiyo")
        val DEFAULT_TOOLBAR = listOf("layouts", "clipboard", "emoji", "cursor", "theme", "settings", "voice")
        val ALL_TOOLBAR = listOf("layouts", "clipboard", "emoji", "theme", "numpad", "cursor", "settings", "voice", "hide")
    }
}
