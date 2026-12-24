package io.github.devsahinur.keyboard.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.text.InputType
import android.view.animation.DecelerateInterpolator
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import android.widget.Toast
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.bangla.AutoCorrect
import io.github.devsahinur.keyboard.bangla.BanglaText
import io.github.devsahinur.keyboard.bangla.Phonetic
import io.github.devsahinur.keyboard.bangla.NextWordModel
import io.github.devsahinur.keyboard.bangla.PhoneticSuggester
import io.github.devsahinur.keyboard.ime.layout.Engine
import io.github.devsahinur.keyboard.ime.suggest.Dictionaries
import io.github.devsahinur.keyboard.ime.layout.BuildOptions
import io.github.devsahinur.keyboard.ime.layout.FieldKind
import io.github.devsahinur.keyboard.ime.layout.KeyDef
import io.github.devsahinur.keyboard.ime.layout.KeyType
import io.github.devsahinur.keyboard.ime.layout.KeyboardBuilder
import io.github.devsahinur.keyboard.ime.layout.KeyboardMode
import io.github.devsahinur.keyboard.ime.layout.LayoutDef
import io.github.devsahinur.keyboard.ime.layout.LayoutRepository
import io.github.devsahinur.keyboard.ime.clip.ClipboardStore
import io.github.devsahinur.keyboard.ime.panel.ClipboardPanel
import io.github.devsahinur.keyboard.ime.panel.CursorPanel
import io.github.devsahinur.keyboard.ime.panel.EmojiData
import io.github.devsahinur.keyboard.ime.panel.EmojiPanel
import io.github.devsahinur.keyboard.ime.panel.LayoutsPanel
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import io.github.devsahinur.keyboard.ime.view.Candidate
import io.github.devsahinur.keyboard.ime.view.CandidateBar
import io.github.devsahinur.keyboard.ime.view.EnterStyle
import io.github.devsahinur.keyboard.ime.view.KeyboardView
import io.github.devsahinur.keyboard.ime.view.OverlayView
import io.github.devsahinur.keyboard.ime.view.ShiftState
import io.github.devsahinur.keyboard.ime.view.Shortcut
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.settings.ThemeStore
import io.github.devsahinur.keyboard.ui.MainActivity

/**
 * The keyboard itself. Android binds to this service when Shobdik is the chosen keyboard.
 *
 * It has no network access (the app declares no INTERNET permission), and in password
 * or "no learning" fields it shows no suggestions and remembers nothing.
 */
class KeyboardService : InputMethodService(), KeyboardView.Listener, CandidateBar.Listener {

    private lateinit var prefs: Prefs
    private lateinit var layouts: LayoutRepository
    private lateinit var dicts: Dictionaries
    private lateinit var themes: ThemeStore

    /** Latin letters of the phonetic word being typed; shown in Bangla as composing text. */
    private val composing = StringBuilder()
    private var phonetic: PhoneticSuggester.Result? = null

    private object RawTag
    private object NextTag
    private class KarTag(val sign: String)
    private object SearchTag
    private object EmojiTag

    /** Set while typing an emoji search: the keys type into it, and the bar shows the results. */
    private var emojiQuery: StringBuilder? = null
    private var layoutBeforeSearch: LayoutDef? = null

    private lateinit var root: FrameLayout
    private lateinit var column: LinearLayout
    private lateinit var bar: CandidateBar
    private lateinit var keyboardView: KeyboardView
    private lateinit var overlay: OverlayView
    /** Holds the keys, or a panel (layouts, clipboard, emoji) in their place. */
    private lateinit var keysHost: FrameLayout
    private var panel: View? = null

    private var layout: LayoutDef? = null
    private var mode = KeyboardMode.ALPHA
    private var field = FieldKind.TEXT
    private var shift = ShiftState.OFF
    private var lastShiftTap = 0L
    private var lastSpaceTime = 0L

    /** Password or no-learning field: no suggestions, no history, nothing saved. */
    private var privateField = false
    private var passwordField = false
    private var enterAction = EditorInfo.IME_ACTION_NONE

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        layouts = LayoutRepository(this)
        dicts = Dictionaries.get(this)
        dicts.preload("en", "bn")
        // Reading every emoji and checking the font takes a moment; do it before the panel is opened.
        Thread { EmojiData.groups(applicationContext) }.start()
        themes = ThemeStore(this)
        clips = ClipboardStore.get(this)
        clipboard = getSystemService(ClipboardManager::class.java)
        clipboard?.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        clipboard?.removePrimaryClipChangedListener(clipListener)
        dicts.saveBlocking()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ clipboard history

    private lateinit var clips: ClipboardStore
    private var clipboard: ClipboardManager? = null

    /**
     * Android lets only the keyboard in use read the clipboard. Text is kept only when history
     * is on, the copy did not come from a password or private field, and the app did not mark
     * it sensitive (Android 13+ "sensitive content", used by password managers and banking apps).
     */
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!prefs.clipboardHistory || privateField) return@OnPrimaryClipChangedListener
        val clip = runCatching { clipboard?.primaryClip }.getOrNull() ?: return@OnPrimaryClipChangedListener
        val desc = clip.description
        val sensitive = desc?.extras?.getBoolean(EXTRA_IS_SENSITIVE) == true
        if (sensitive || clip.itemCount == 0) return@OnPrimaryClipChangedListener
        if (desc != null && !desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) && !desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)) return@OnPrimaryClipChangedListener
        val text = clip.getItemAt(0).text?.toString() ?: return@OnPrimaryClipChangedListener
        clips.add(text)
    }

    private fun commitFromPanel(text: String) {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) finishComposing()
        ic.commitText(text, 1)
        afterEdit()
    }

    private val isPhonetic get() = layout?.engine == Engine.PHONETIC && mode == KeyboardMode.ALPHA && !passwordField
    private val canLearn get() = !privateField && prefs.learnWords

    // ------------------------------------------------------------------ views

    override fun onCreateInputView(): View {
        overlay = OverlayView(this)
        bar = CandidateBar(this).also { it.listener = this; it.privateLabel = getString(R.string.private_mode_bar) }
        keyboardView = KeyboardView(this, overlay).also { it.listener = this }
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            keysHost = FrameLayout(this@KeyboardService).apply {
                addView(keyboardView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            addView(keysHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        root = FrameLayout(this).apply {
            addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(this@KeyboardService.overlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            // The popups draw above the top row, into the suggestion bar; nothing is clipped.
            clipChildren = false
        }
        // Keep the keys above the gesture bar on edge-to-edge devices.
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets -> applyNavPadding(insets); insets }
        root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                v.rootWindowInsets?.let { applyNavPadding(WindowInsetsCompat.toWindowInsetsCompat(it, v)) }
            }
            override fun onViewDetachedFromWindow(v: View) {}
        })
        applySettings()
        return root
    }

    private fun applyNavPadding(insets: WindowInsetsCompat) {
        // The IME's own back / switch buttons are taller than the gesture-bar inset,
        // so use whichever reaches higher.
        val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
        val tap = insets.getInsets(WindowInsetsCompat.Type.tappableElement())
        val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
        val bottom = maxOf(nav.bottom, tap.bottom)
        // In landscape the bar or a camera cut-out can sit at the side.
        val left = maxOf(nav.left, cut.left)
        val right = maxOf(nav.right, cut.right)
        if (root.paddingBottom != bottom || root.paddingLeft != left || root.paddingRight != right) {
            root.setPadding(left, 0, right, bottom)
        }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // Pick up layouts edited in the app since the keyboard last opened.
        layouts.invalidate()
        readField(info)
        root.post {
            root.rootWindowInsets?.let { applyNavPadding(WindowInsetsCompat.toWindowInsetsCompat(it, root)) }
        }
        applySettings()
        selectLayout()
        mode = when (field) {
            FieldKind.NUMBER, FieldKind.PHONE -> KeyboardMode.NUMPAD
            else -> KeyboardMode.ALPHA
        }
        shift = ShiftState.OFF
        rebuild()
        updateAutoShift()
        refreshSuggestions()
    }

    /** Never take over the whole screen in landscape: the app stays visible above the keys. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (emojiQuery != null) endEmojiSearch(reopen = false)
        finishComposing()
        closePanel()
        dicts.save()
        if (::keyboardView.isInitialized) keyboardView.cancelAll()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::keyboardView.isInitialized) { closePanel(); applySettings(); rebuild() }
    }

    private fun readField(info: EditorInfo) {
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        field = when {
            cls == InputType.TYPE_CLASS_NUMBER -> FieldKind.NUMBER
            cls == InputType.TYPE_CLASS_PHONE -> FieldKind.PHONE
            cls == InputType.TYPE_CLASS_DATETIME -> FieldKind.NUMBER
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> FieldKind.EMAIL
            variation == InputType.TYPE_TEXT_VARIATION_URI -> FieldKind.URL
            else -> FieldKind.TEXT
        }
        passwordField = (cls == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) ||
            (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val noLearning = info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        val noSuggestions = info.inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0
        privateField = passwordField || noLearning
        bar.privateMode = privateField
        suggestionsAllowed = !privateField && !noSuggestions && field == FieldKind.TEXT

        val noEnterAction = info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        val multiLine = info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
        enterAction = if (noEnterAction) EditorInfo.IME_ACTION_NONE else info.imeOptions and EditorInfo.IME_MASK_ACTION
        keyboardView.enterStyle = when {
            noEnterAction || (multiLine && enterAction == EditorInfo.IME_ACTION_NONE) -> EnterStyle.ENTER
            enterAction == EditorInfo.IME_ACTION_SEARCH -> EnterStyle.SEARCH
            enterAction == EditorInfo.IME_ACTION_SEND -> EnterStyle.SEND
            enterAction == EditorInfo.IME_ACTION_GO -> EnterStyle.GO
            enterAction == EditorInfo.IME_ACTION_NEXT -> EnterStyle.NEXT
            enterAction == EditorInfo.IME_ACTION_DONE -> EnterStyle.DONE
            else -> EnterStyle.ENTER
        }
    }

    private var suggestionsAllowed = true

    private fun applySettings() {
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val theme = currentTheme(night)
        keyboardView.theme = theme
        bar.theme = theme
        root.setBackgroundColor(theme.bg)
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        keyboardView.heightScale = (if (landscape) prefs.heightPercentLandscape else prefs.heightPercent) / 100f
        keyboardView.gapScale = prefs.keyGapScale / 100f
        keyboardView.keyRadiusDp = prefs.keyRadius.toFloat()
        keyboardView.longPressMs = prefs.longPressMs.toLong()
        keyboardView.keyPreview = prefs.keyPreview
        keyboardView.animations = prefs.animations
        bar.animations = prefs.animations
        keyboardView.spaceSwipe = prefs.spaceSwipeSwitch && enabledLayouts().size > 1
        keyboardView.spaceCursor = prefs.spaceCursorMove
        keyboardView.deleteSwipe = prefs.deleteSwipeWord
        keyboardView.symbolShortcuts = prefs.symbolShortcuts
        bar.toolbar = prefs.toolbar
    }

    private fun currentTheme(night: Boolean): KeyboardTheme {
        val id = if (prefs.followSystemTheme && night) prefs.darkThemeId else prefs.themeId
        return themes.get(id) ?: KeyboardTheme.presets.first()
    }

    private fun enabledLayouts(): List<String> =
        prefs.enabledLayouts.filter { layouts.get(it) != null }.ifEmpty { listOf("en_qwerty") }

    private fun selectLayout() {
        val enabled = enabledLayouts()
        // Passwords are typed in English: a Bangla password field is almost never what an app expects.
        val id = if (passwordField) "en_qwerty" else prefs.currentLayout.takeIf { it in enabled } ?: enabled.first()
        layout = layouts.get(id) ?: layouts.get("en_qwerty")
    }

    private fun rebuild() {
        val l = layout ?: return
        val opt = BuildOptions(
            numberRow = prefs.numberRow,
            banglaDigits = prefs.banglaDigits,
            showGlobe = prefs.showGlobe && enabledLayouts().size > 1 && !passwordField,
            showEmoji = prefs.showEmojiKey && !passwordField,
            hints = prefs.keyHints,
            field = field,
        )
        keyboardView.keyboard = KeyboardBuilder.build(l, mode, opt)
        keyboardView.spaceLabel = l.spaceLabel
        enabledLayouts().let { ids ->
            val i = ids.indexOf(l.id)
            if (i >= 0 && ids.size > 1) {
                keyboardView.spaceNext = layouts.get(ids[(i + 1) % ids.size])?.spaceLabel.orEmpty()
                keyboardView.spacePrev = layouts.get(ids[(i - 1 + ids.size) % ids.size])?.spaceLabel.orEmpty()
            }
        }
        keyboardView.spaceArrows = keyboardView.spaceSwipe && !passwordField
        keyboardView.shift = shift
    }

    // ------------------------------------------------------------------ feedback

    private val audio by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= 31) (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
    }

    override fun onKeyDown(key: KeyDef) {
        if (prefs.keySound) {
            val fx = when (key.type) {
                KeyType.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                KeyType.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyType.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            audio.playSoundEffect(fx, prefs.soundVolume)
        }
        if (prefs.vibrate) {
            val ms = prefs.vibrateMs.toLong().coerceIn(1, 80)
            runCatching { vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)) }
        }
    }

    // ------------------------------------------------------------------ key handling

    override fun onText(text: String) {
        emojiQuery?.let { q ->
            if (text.all { it.isLetterOrDigit() || it == ' ' }) { q.append(text.lowercase()); showEmojiResults() }
            if (shift == ShiftState.ON) setShift(ShiftState.OFF)
            return
        }
        val ic = currentInputConnection ?: return
        val l = layout ?: return
        lastCorrection = null
        if (isPhonetic && text.length == 1 && Phonetic.isPhoneticChar(text[0])) {
            composing.append(if (l.ignoreCase) text.lowercase() else text)
            updateComposing()
            if (shift == ShiftState.ON) setShift(ShiftState.OFF)
            return
        }
        if (composing.isNotEmpty()) commitComposing(null)
        else if (!text.first().let(BanglaText::isWordChar)) learnWordBeforeCursor()
        var out = text
        if (l.autoVowel && mode == KeyboardMode.ALPHA) {
            val before = ic.getTextBeforeCursor(1, 0)?.lastOrNull()
            out = BanglaText.resolveVowelSign(text, before)
        }
        ic.commitText(out, 1)
        if (shift == ShiftState.ON) setShift(ShiftState.OFF)
        afterEdit()
    }

    override fun onAction(type: KeyType) {
        val ic = currentInputConnection
        when (type) {
            KeyType.SHIFT -> {
                val now = SystemClock.uptimeMillis()
                setShift(when (shift) {
                    ShiftState.OFF -> ShiftState.ON
                    ShiftState.ON -> if (now - lastShiftTap < 350) ShiftState.LOCKED else ShiftState.OFF
                    ShiftState.LOCKED -> ShiftState.OFF
                })
                lastShiftTap = now
            }
            KeyType.DELETE -> {
                emojiQuery?.let { q -> if (q.isNotEmpty()) q.setLength(q.length - 1); showEmojiResults(); return }
                ic ?: return
                if (undoCorrection()) return
                if (composing.isNotEmpty()) {
                    composing.setLength(composing.length - 1)
                    if (composing.isEmpty()) { ic.setComposingText("", 1); ic.finishComposingText(); phonetic = null; refreshSuggestions() }
                    else updateComposing()
                    return
                }
                val selected = ic.getSelectedText(0)
                if (!selected.isNullOrEmpty()) ic.commitText("", 1)
                else sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                afterEdit()
            }
            KeyType.SPACE -> {
                emojiQuery?.let { q -> if (q.isNotEmpty() && !q.endsWith(" ")) q.append(' '); showEmojiResults(); return }
                ic ?: return
                if (composing.isNotEmpty()) {
                    commitComposing(null)
                    ic.commitText(" ", 1)
                    lastSpaceTime = SystemClock.uptimeMillis()
                    afterEdit()
                    return
                }
                autoCorrectBeforeCursor()
                learnWordBeforeCursor()
                val now = SystemClock.uptimeMillis()
                val before = ic.getTextBeforeCursor(2, 0)
                if (prefs.doubleSpacePeriod && now - lastSpaceTime < 600 && before != null && before.length == 2 &&
                    before[1] == ' ' && BanglaText.isWordChar(before[0]) && mode == KeyboardMode.ALPHA
                ) {
                    ic.deleteSurroundingText(1, 0)
                    ic.commitText(if (layout?.isBangla == true) "। " else ". ", 1)
                    lastSpaceTime = 0
                } else {
                    ic.commitText(" ", 1)
                    lastSpaceTime = now
                }
                afterEdit()
            }
            KeyType.ENTER -> {
                if (emojiQuery != null) { endEmojiSearch(reopen = true); return }
                ic ?: return
                lastCorrection = null
                if (composing.isNotEmpty()) commitComposing(null) else learnWordBeforeCursor()
                if (enterAction != EditorInfo.IME_ACTION_NONE && enterAction != EditorInfo.IME_ACTION_UNSPECIFIED) {
                    ic.performEditorAction(enterAction)
                } else sendKeyChar('\n')
                afterEdit()
            }
            KeyType.SYMBOLS -> { finishComposing(); mode = KeyboardMode.SYMBOLS; rebuild() }
            KeyType.SYMBOLS_MORE -> { mode = KeyboardMode.SYMBOLS_MORE; rebuild() }
            KeyType.ALPHA, KeyType.NUMPAD_ALPHA -> { mode = KeyboardMode.ALPHA; rebuild(); updateAutoShift() }
            KeyType.GLOBE -> switchLayout(1)
            KeyType.EMOJI -> onToolbar("emoji")
            KeyType.CHAR -> {}
        }
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            composing.clear(); phonetic = null
            ic.setComposingText("", 1); ic.finishComposingText()
            refreshSuggestions()
            return
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: return
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && BanglaText.isWordChar(before[i - 1])) i--
        if (i == before.length && i > 0) i-- // a lone symbol
        val n = before.length - i
        if (n > 0) ic.deleteSurroundingText(n, 0)
        afterEdit()
    }

    override fun onSpaceSwipe(direction: Int) = switchLayout(direction)

    private fun moveCursor(code: Int, select: Boolean) {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) finishComposing()
        if (code == KeyEvent.KEYCODE_DEL) { onAction(KeyType.DELETE); return }
        val meta = if (select) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        val t = SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta))
    }

    override fun onCursorMove(steps: Int) {
        val code = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    override fun onShortcut(action: Shortcut) {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) finishComposing()
        when (action) {
            Shortcut.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            Shortcut.COPY -> ic.performContextMenuAction(android.R.id.copy)
            Shortcut.CUT -> ic.performContextMenuAction(android.R.id.cut)
            Shortcut.PASTE -> ic.performContextMenuAction(android.R.id.paste)
            // Text fields undo on Ctrl+Z and redo on Ctrl+Shift+Z, as on a PC keyboard.
            Shortcut.UNDO -> sendCtrl(ic, KeyEvent.KEYCODE_Z, shift = false)
            Shortcut.REDO -> sendCtrl(ic, KeyEvent.KEYCODE_Z, shift = true)
        }
    }

    private fun sendCtrl(ic: android.view.inputmethod.InputConnection, code: Int, shift: Boolean) {
        val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON or
            (if (shift) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0)
        val t = android.os.SystemClock.uptimeMillis()
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, meta))
    }

    override fun onGlobeLongPress() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    private fun switchLayout(direction: Int) {
        if (emojiQuery != null) { endEmojiSearch(reopen = false); return }
        val enabled = enabledLayouts()
        if (enabled.size < 2) return
        finishComposing()
        val idx = enabled.indexOf(layout?.id).coerceAtLeast(0)
        val next = enabled[(idx + direction + enabled.size) % enabled.size]
        prefs.currentLayout = next
        layout = layouts.get(next)
        mode = KeyboardMode.ALPHA
        shift = ShiftState.OFF
        rebuild()
        updateAutoShift()
        refreshSuggestions()
    }

    private fun setShift(s: ShiftState) {
        shift = s
        keyboardView.shift = s
    }

    private fun afterEdit() {
        updateAutoShift()
        refreshSuggestions()
    }

    /** Capital letter at the start of a sentence, for English when the field asks for it. */
    private val CAP_FLAGS = InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

    private fun updateAutoShift() {
        val l = layout ?: return
        if (shift == ShiftState.LOCKED || l.shiftIsPage || l.isBangla || mode != KeyboardMode.ALPHA) return
        if (!prefs.autoCapitalize) return
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo ?: return
        // Plain text fields that do not ask for capitals still get them at the start of a
        // sentence, as on other Bangla keyboards. Emails, addresses and passwords never do.
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val plain = cls == InputType.TYPE_CLASS_TEXT && variation in setOf(
            InputType.TYPE_TEXT_VARIATION_NORMAL, InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE,
            InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE, InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT,
        )
        val flags = info.inputType or if (plain && info.inputType and CAP_FLAGS == 0) InputType.TYPE_TEXT_FLAG_CAP_SENTENCES else 0
        val caps = ic.getCursorCapsMode(flags) != 0
        setShift(if (caps) ShiftState.ON else ShiftState.OFF)
    }

    // ------------------------------------------------------------------ suggestions & toolbar

    // ---- phonetic composing ----

    private fun updateComposing() {
        val ic = currentInputConnection ?: return
        val raw = composing.toString()
        val suggester = PhoneticSuggester(dicts.words("bn"), if (canLearn) dicts.choices else emptyMap())
        val context = if (prefs.phoneticDictionary && !privateField) predictions("bn") else emptyList()
        val r = suggester.suggest(raw, useDictionary = prefs.phoneticDictionary && !privateField, context = context)
        phonetic = r
        ic.setComposingText(r.primary, 1)
        if (suggestionsAllowed && prefs.suggestions) {
            val list = r.candidates.filter { it == r.primary || allowWord(it) }.map { Candidate(it, primary = it == r.primary) } + Candidate(raw, tag = RawTag)
            bar.setCandidates(list)
        }
    }

    /** Commits the phonetic word: [choice] if the user picked one, else the best guess. */
    private fun commitComposing(choice: String?) {
        val ic = currentInputConnection ?: return
        val raw = composing.toString()
        val text = choice ?: phonetic?.primary ?: Phonetic.convert(raw)
        ic.commitText(text, 1)
        if (canLearn && raw.isNotEmpty()) {
            if (choice != null && choice != raw) dicts.rememberChoice(raw, choice)
            if (choice != raw) dicts.learnWord("bn", text)
            learnNextBeforeCursor()
        }
        composing.clear()
        phonetic = null
    }

    /** Keeps whatever is shown and stops composing (layout switch, cursor moved, field left). */
    private fun finishComposing() {
        if (composing.isEmpty()) return
        commitComposing(null)
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (composing.isNotEmpty()) {
            // The user tapped elsewhere in the text: keep the word as it is.
            if (newSelStart != candidatesEnd || newSelEnd != candidatesEnd) {
                composing.clear(); phonetic = null
                currentInputConnection?.finishComposingText()
                refreshSuggestions()
            }
        } else if (::bar.isInitialized && newSelStart == newSelEnd) {
            updateAutoShift()
            refreshSuggestions()
        }
    }

    // ---- word suggestions for direct typing ----

    /** The word just before the cursor, or "" (only letters of the current script). */
    private fun wordBeforeCursor(): String {
        val before = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: return ""
        var i = before.length
        while (i > 0 && BanglaText.isWordChar(before[i - 1]) && before[i - 1] != '\'') i--
        return before.substring(i)
    }

    private fun learnWordBeforeCursor() {
        if (!canLearn || !suggestionsAllowed) return
        val l = layout ?: return
        val w = wordBeforeCursor()
        if (w.length >= 2 && w.none { it.isDigit() }) dicts.learnWord(l.language, w)
        learnNextBeforeCursor()
    }

    /**
     * The word before the cursor and the one before it, when only spaces separate them
     * (a full stop or comma starts afresh). The second is "" right after a space.
     */
    private fun lastTwoWords(): Pair<String, String> {
        val t = currentInputConnection?.getTextBeforeCursor(80, 0)?.toString() ?: return "" to ""
        var i = t.length
        while (i > 0 && BanglaText.isWordChar(t[i - 1])) i--
        val cur = t.substring(i)
        var j = i
        while (j > 0 && t[j - 1] == ' ') j--
        if (j == i && cur.isNotEmpty()) return "" to cur
        if (i - j > 1 && cur.isEmpty()) return "" to "" // more than one space: a new thought
        var k = j
        while (k > 0 && BanglaText.isWordChar(t[k - 1])) k--
        return t.substring(k, j) to cur
    }

    /**
     * Up to two words before the one being typed, from the same sentence, and whether they
     * start it (text start or . ? ! । or a line break before them). A comma or other mark
     * ends the context without starting a sentence.
     */
    private fun sentenceContext(): Pair<List<String>, Boolean> {
        val t = currentInputConnection?.getTextBeforeCursor(120, 0)?.toString() ?: return emptyList<String>() to false
        var i = t.length
        while (i > 0 && BanglaText.isWordChar(t[i - 1])) i--
        val words = ArrayList<String>(2)
        while (words.size < 2) {
            var j = i
            while (j > 0 && t[j - 1] == ' ') j--
            if (words.isNotEmpty() && i - j != 1) return words.reversed() to false // two spaces: a new thought
            if (words.isEmpty() && i - j > 1) return emptyList<String>() to false
            if (j == 0) return words.reversed() to (t.length < 120)
            val c = t[j - 1]
            if (!BanglaText.isWordChar(c)) return words.reversed() to (c in ".?!\n\u0964\u0965")
            var k = j
            while (k > 0 && BanglaText.isWordChar(t[k - 1])) k--
            val w = t.substring(k, j)
            if (w.any { it.isDigit() }) return words.reversed() to false
            words += w
            i = k
        }
        // Two words found; they start the sentence only if nothing but a sentence end comes before.
        var j = i
        while (j > 0 && t[j - 1] == ' ') j--
        val start = j == 0 && t.length < 120 || j > 0 && t[j - 1] in ".?!\n\u0964\u0965"
        return words.reversed() to start
    }

    /** Next-word guesses for the cursor position, from what was learned and the built-in model. */
    private fun predictions(lang: String): List<String> {
        if (!prefs.nextWord) return emptyList()
        val (words, fromStart) = sentenceContext()
        if (words.isEmpty()) return emptyList()
        return dicts.predict(lang, words, fromStart).filter(::allowWord)
    }

    /** Learns "this word follows that one" for next-word suggestions. */
    private fun learnNextBeforeCursor() {
        if (!canLearn || !suggestionsAllowed || !prefs.nextWord) return
        val l = layout ?: return
        val (prev, cur) = lastTwoWords()
        if (prev.isEmpty() || cur.length < 1 || cur.any { it.isDigit() } || prev.any { it.isDigit() }) return
        if (l.engine == Engine.PHONETIC && cur.all { it.code < 128 }) return
        dicts.learnNext(l.language, prev, cur)
    }

    private fun allowWord(w: String) = !prefs.blockOffensive || !dicts.isBlocked(w)

    // ---- English auto-correct ----

    private class Correction(val typed: String, val fixed: String)
    private var lastCorrection: Correction? = null

    private fun autoCorrectBeforeCursor() {
        lastCorrection = null
        val l = layout ?: return
        if (!prefs.autoCorrect || !suggestionsAllowed || l.language != "en" || mode != KeyboardMode.ALPHA) return
        val ic = currentInputConnection ?: return
        val w = wordBeforeCursor()
        val fixed = AutoCorrect.correct(w, dicts.words("en"), allow = ::allowWord) ?: return
        ic.deleteSurroundingText(w.length, 0)
        ic.commitText(fixed, 1)
        lastCorrection = Correction(w, fixed)
    }

    /** Backspace right after an auto-correction puts back what was typed. */
    private fun undoCorrection(): Boolean {
        val c = lastCorrection ?: return false
        lastCorrection = null
        val ic = currentInputConnection ?: return false
        val tail = c.fixed + " "
        if (ic.getTextBeforeCursor(tail.length, 0)?.toString() != tail) return false
        ic.deleteSurroundingText(tail.length, 0)
        ic.commitText(c.typed, 1)
        if (canLearn) dicts.learnWord("en", c.typed)
        afterEdit()
        return true
    }

    private fun refreshSuggestions() {
        if (!::bar.isInitialized) return
        if (emojiQuery != null) { showEmojiResults(); return }
        if (composing.isNotEmpty()) return
        val l = layout
        if (l == null || !suggestionsAllowed || !prefs.suggestions || mode != KeyboardMode.ALPHA) { bar.setCandidates(emptyList()); return }
        val ic = currentInputConnection ?: return
        if (l.karStrip) {
            val prev = ic.getTextBeforeCursor(1, 0)?.lastOrNull()
            if (prev != null && BanglaText.isConsonant(prev)) {
                bar.setCandidates(BanglaText.karStrip.map { Candidate(prev + it, tag = KarTag(it)) })
                return
            }
        }
        val word = wordBeforeCursor()
        if (word.isEmpty()) {
            // Right after a word and a space: what usually comes next.
            val next = predictions(l.language).take(3)
            // Gboard-style: the best guess in the middle.
            val ordered = if (next.size == 3) listOf(next[1], next[0], next[2]) else next
            bar.setCandidates(ordered.map { Candidate(it, tag = NextTag) })
            return
        }
        if (l.engine == Engine.PHONETIC && word.all { it.code < 128 }) { bar.setCandidates(emptyList()); return }
        val english = l.language == "en"
        // Words that fit the sentence and start with what was typed come first.
        val wordKey = NextWordModel.key(word)
        val fitting = predictions(l.language).filter { NextWordModel.key(it).startsWith(wordKey) && NextWordModel.key(it) != wordKey }
        var list = (fitting + dicts.words(l.language).complete(word, limit = 4, ignoreCase = english, allow = ::allowWord))
            .distinctBy { NextWordModel.key(it) }
        if (english && word.first().isUpperCase()) list = list.map { it.replaceFirstChar(Char::uppercaseChar) }
        if (english) {
            // The bold middle word is exactly what space will leave: the auto-correction if there
            // is one, otherwise the word as typed. The others are completions and a likely fix,
            // with the typed word kept on offer whenever space would change it.
            val fix = if (prefs.autoCorrect) AutoCorrect.correct(word, dicts.words("en"), allow = ::allowWord) else null
            val primary = fix ?: word
            val alt = AutoCorrect.alternative(word, dicts.words("en"), ::allowWord)
            val others = (listOfNotNull(if (fix != null) word else null) + list.take(2) + listOfNotNull(alt) + list.drop(2))
                .distinct().filter { it != primary }.take(2)
            val shown = when (others.size) {
                2 -> listOf(others[0], primary, others[1])
                else -> others + primary
            }
            bar.setCandidates(shown.map { Candidate(it, primary = it == primary) })
            return
        }
        // Gboard-style: the best guess in the middle.
        val ordered = when (list.size) {
            3 -> listOf(list[1], list[0], list[2])
            else -> list
        }
        bar.setCandidates(ordered.map { Candidate(it, primary = it == list.firstOrNull()) })
    }

    override fun onCandidate(c: Candidate) {
        val ic = currentInputConnection ?: return
        val tag = c.tag
        when {
            tag === SearchTag -> { endEmojiSearch(reopen = true); return }
            tag === EmojiTag -> {
                commitFromPanel(c.text)
                prefs.recentEmoji = listOf(c.text) + prefs.recentEmoji.filter { it != c.text }
                return
            }
            tag is KarTag -> {
                ic.commitText(tag.sign, 1)
                afterEdit(); return
            }
            composing.isNotEmpty() -> {
                commitComposing(if (tag === RawTag) composing.toString() else c.text)
            }
            else -> {
                val word = if (tag === NextTag) "" else wordBeforeCursor()
                if (word.isNotEmpty()) ic.deleteSurroundingText(word.length, 0)
                ic.commitText(c.text, 1)
                if (canLearn) dicts.learnWord(layout?.language ?: "en", c.text)
                learnNextBeforeCursor()
            }
        }
        if (prefs.autoSpaceAfterPick) ic.commitText(" ", 1)
        afterEdit()
    }

    override fun onToolbar(item: String) {
        when (item) {
            "hide" -> requestHideSelf(0)
            "numpad" -> { mode = if (mode == KeyboardMode.NUMPAD) KeyboardMode.ALPHA else KeyboardMode.NUMPAD; rebuild() }
            "layouts" -> showPanel(
                LayoutsPanel(this, prefs, layouts.all(), keyboardView.theme) {
                    applySettings()
                    if (layout?.id !in enabledLayouts()) layout = layouts.get(enabledLayouts().first())
                    rebuild()
                },
                getString(R.string.panel_layouts_title),
            )
            "clipboard" -> showPanel(
                ClipboardPanel(this, prefs, clips, keyboardView.theme) { commitFromPanel(it); closePanel() },
                getString(R.string.panel_clipboard_title),
            )
            "emoji" -> {
                if (emojiQuery != null) endEmojiSearch(reopen = false)
                showPanel(
                EmojiPanel(this, prefs, keyboardView.theme,
                    onEmoji = { commitFromPanel(it) },
                    onDelete = { onAction(KeyType.DELETE) },
                    onAbc = { closePanel() },
                    onSearch = { startEmojiSearch() },
                    bangla = layout?.isBangla == true),
                getString(R.string.panel_emoji_title),
                fullHeight = true,
                )
            }
            "cursor" -> showPanel(
                CursorPanel(this, keyboardView.theme,
                    onKey = { code, select -> moveCursor(code, select) },
                    onMenu = { id -> if (composing.isNotEmpty()) finishComposing(); currentInputConnection?.performContextMenuAction(id) }),
                getString(R.string.panel_cursor_title),
            )
            "back" -> closePanel()
            "voice" -> startVoiceTyping()
            else -> openApp(item)
        }
    }

    /** Emoji search: the English keys type the search, and the results fill the bar. */
    private fun startEmojiSearch() {
        closePanel()
        finishComposing()
        emojiQuery = StringBuilder()
        layoutBeforeSearch = layout
        layouts.get("en_qwerty")?.let { layout = it }
        mode = KeyboardMode.ALPHA
        shift = ShiftState.OFF
        rebuild()
        showEmojiResults()
    }

    private fun endEmojiSearch(reopen: Boolean) {
        emojiQuery = null
        layoutBeforeSearch?.let { layout = it }
        layoutBeforeSearch = null
        rebuild()
        refreshSuggestions()
        if (reopen) onToolbar("emoji")
    }

    private fun showEmojiResults() {
        val q = emojiQuery?.toString() ?: return
        val results = if (q.isBlank()) prefs.recentEmoji else EmojiData.search(this, q)
        val label = if (q.isEmpty()) getString(R.string.emoji_search_hint) else "🔍 $q"
        bar.setCandidates(listOf(Candidate(label, primary = true, tag = SearchTag)) + results.map { Candidate(it, tag = EmojiTag) })
    }

    /** Hands over to the phone's voice typing keyboard (for example Google voice typing), if one is on. */
    private fun startVoiceTyping() {
        finishComposing()
        val imm = getSystemService(InputMethodManager::class.java)
        val others = imm.enabledInputMethodList.filter { it.packageName != packageName }
        for (imi in others) {
            for (i in 0 until imi.subtypeCount) {
                val st = imi.getSubtypeAt(i)
                if (st.mode == "voice") { switchTo(imm, imi.id, st); return }
            }
        }
        others.firstOrNull { it.id.contains("voice", ignoreCase = true) }?.let { switchTo(imm, it.id, null); return }
        Toast.makeText(this, R.string.voice_unavailable, Toast.LENGTH_SHORT).show()
    }

    private fun switchTo(imm: InputMethodManager, id: String, subtype: android.view.inputmethod.InputMethodSubtype?) {
        if (Build.VERSION.SDK_INT >= 28) switchInputMethod(id, subtype)
        else window.window?.attributes?.token?.let { @Suppress("DEPRECATION") imm.setInputMethodAndSubtype(it, id, subtype) }
    }

    // ---- volume keys move the cursor (optional) ----

    private fun volumeCursorKey(keyCode: Int): Boolean =
        (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) &&
            prefs.volumeCursor && isInputViewShown && !audio.isMusicActive

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (volumeCursorKey(keyCode)) {
            finishComposing()
            onCursorMove(if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) -1 else 1)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (volumeCursorKey(keyCode)) true else super.onKeyUp(keyCode, event)

    /** [fullHeight]: the panel also takes the suggestion bar's place (emoji, with its own category strip). */
    private fun showPanel(view: View, title: String, fullHeight: Boolean = false) {
        closePanel()
        keyboardView.cancelAll()
        // The panel takes exactly the keys' place, so the keyboard does not jump in height.
        val h = keyboardView.height.takeIf { it > 0 }?.let { if (fullHeight) it + bar.height else it } ?: ViewGroup.LayoutParams.WRAP_CONTENT
        if (fullHeight) bar.visibility = View.GONE
        keysHost.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h))
        keyboardView.visibility = View.INVISIBLE
        panel = view
        bar.panelTitle = title
        // The panel rises and fades in over the keys.
        if (animationsOn()) {
            view.alpha = 0f
            view.translationY = 24 * resources.displayMetrics.density
            view.animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(DecelerateInterpolator(2f)).start()
        }
    }

    private fun animationsOn() = prefs.animations && android.animation.ValueAnimator.areAnimatorsEnabled()

    private fun closePanel() {
        val p = panel ?: return
        keysHost.removeView(p)
        panel = null
        bar.visibility = View.VISIBLE
        keyboardView.visibility = View.VISIBLE
        bar.panelTitle = null
        if (animationsOn() && isInputViewShown) {
            keyboardView.alpha = 0f
            keyboardView.animate().alpha(1f).setDuration(180).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun openApp(screen: String) {
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_SCREEN, screen)
        })
    }

    private companion object {
        /** ClipDescription.EXTRA_IS_SENSITIVE (API 33), spelled out so older SDK stubs are not needed. */
        const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}
