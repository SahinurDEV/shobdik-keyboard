package io.github.devsahinur.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.settings.ThemeStore

/** A small drawing of the keyboard in a theme's colours. */
@Composable
fun KeyboardPreview(theme: KeyboardTheme, modifier: Modifier = Modifier, label: String = "অ") {
    val bg = Color(theme.bg)
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(bg).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val rows = listOf(10, 9, 9)
        rows.forEachIndexed { r, n ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (r == 1) Spacer(Modifier.weight(0.5f))
                repeat(n) { i ->
                    val fn = r == 2 && (i == 0 || i == n - 1)
                    Box(
                        Modifier.weight(if (fn) 1.4f else 1f).height(18.dp)
                            .background(Color(if (fn) theme.keyFn else theme.key), RoundedCornerShape(4.dp))
                            .border(0.5.dp, Color(theme.keyBorder), RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (r == 0 && i == 0) Text(label, color = Color(theme.keyText), fontSize = 10.sp)
                    }
                }
                if (r == 1) Spacer(Modifier.weight(0.5f))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.weight(1.5f).height(18.dp).background(Color(theme.keyFn), RoundedCornerShape(4.dp)))
            Box(Modifier.weight(5f).height(18.dp).background(Color(theme.key), RoundedCornerShape(4.dp)))
            Box(Modifier.weight(1.5f).height(18.dp).background(Color(theme.keyAccent), RoundedCornerShape(4.dp)))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemesScreen(prefs: Prefs, onBack: () -> Unit, onEditTheme: (String?) -> Unit) {
    val context = LocalContext.current
    val store = remember { ThemeStore(context) }
    val themes = remember { store.all() }
    var current by remember { mutableStateOf(prefs.themeId) }
    var darkCurrent by remember { mutableStateOf(prefs.darkThemeId) }
    val follow = rememberPref(prefs::followSystemTheme)

    ScreenScaffold(stringResource(R.string.screen_themes), onBack) {
        SwitchRow(stringResource(R.string.set_follow_system), follow, stringResource(R.string.set_follow_system_sub))
        SectionHeader(stringResource(if (follow.value) R.string.section_light_theme else R.string.section_theme))
        ThemeGrid(themes, current, onPick = { current = it; prefs.themeId = it }, onEdit = { onEditTheme(it) })
        if (follow.value) {
            SectionHeader(stringResource(R.string.section_dark_theme))
            ThemeGrid(themes, darkCurrent, onPick = { darkCurrent = it; prefs.darkThemeId = it }, onEdit = { onEditTheme(it) })
        }
        OutlinedButton(onClick = { onEditTheme(null) }, modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Icon(painterResource(R.drawable.ic_add), null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.theme_create))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeGrid(themes: List<KeyboardTheme>, selected: String, onPick: (String) -> Unit, onEdit: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        // Two cards per row on phones, three or four on wider screens.
        val cols = when { maxWidth > 560.dp -> 4; maxWidth > 400.dp -> 3; else -> 2 }
        // Rows of equal-weight cards: a fixed card width can round past the row and wrap early.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          themes.chunked(cols).forEach { rowThemes ->
           Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rowThemes.forEach { t ->
                val isSel = t.id == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .border(if (isSel) 2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                        .clickable { onPick(t.id) }
                        .padding(8.dp),
                ) {
                    KeyboardPreview(t, Modifier.fillMaxWidth())
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (t.id.startsWith("custom_")) {
                            Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.cd_edit), Modifier.size(18.dp).clickable { onEdit(t.id) }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (isSel) {
                            Icon(painterResource(R.drawable.ic_check_circle), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            repeat(cols - rowThemes.size) { Spacer(Modifier.weight(1f)) }
           }
          }
        }
    }
}

private val swatches = listOf(
    0xFFFFFFFF, 0xFFF6F6FA, 0xFFE9EAF0, 0xFFD3D5DF, 0xFF9A9AAB, 0xFF565668, 0xFF2C2C36, 0xFF16161C, 0xFF000000,
    0xFF006A4E, 0xFF0E5440, 0xFF003D2E, 0xFF57B896, 0xFF8FD0B8, 0xFFE6F4EF,
    0xFFF42A41, 0xFFD91A31, 0xFF8A0E1F, 0xFFFF6B7B, 0xFFFFECEE,
    0xFF0587AD, 0xFF4FD6FA, 0xFFDDF3FA, 0xFF2D2266, 0xFF4A3C99, 0xFFA99BFF,
    0xFFC2416B, 0xFFF8E8EC, 0xFFE89B00, 0xFFFFC94D, 0xFF6FD69F, 0xFF22382C,
).map { it.toInt() }

/** Make or change your own theme. Saved only on this phone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeEditorScreen(prefs: Prefs, themeId: String?, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { ThemeStore(context) }
    val defaultName = stringResource(R.string.theme_my_theme)
    var theme by remember {
        mutableStateOf(
            themeId?.let { store.get(it) }
                ?: (store.get(prefs.themeId) ?: KeyboardTheme.presets.first()).copy(id = store.newId(), name = defaultName),
        )
    }
    val isNew = themeId == null
    var editing by remember { mutableStateOf<String?>(null) }

    val fieldNames = mapOf(
        "bg" to R.string.color_bg, "key" to R.string.color_key, "keyText" to R.string.color_key_text,
        "keyFn" to R.string.color_key_fn, "keyFnText" to R.string.color_key_fn_text, "keyAccent" to R.string.color_accent,
        "keyAccentText" to R.string.color_accent_text, "keyPressed" to R.string.color_pressed, "hintText" to R.string.color_hint,
        "popup" to R.string.color_popup, "keyBorder" to R.string.color_border, "divider" to R.string.color_divider,
    )

    ScreenScaffold(stringResource(if (isNew) R.string.theme_create else R.string.theme_edit), onBack) {
        KeyboardPreview(theme, Modifier.padding(16.dp).fillMaxWidth())
        OutlinedTextField(
            theme.name, { theme = theme.copy(name = it.take(30)) },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp), label = { Text(stringResource(R.string.theme_name)) }, singleLine = true,
        )
        SectionHeader(stringResource(R.string.section_colors))
        theme.fields().filter { it.first in fieldNames }.forEach { (field, color) ->
            SettingRow(stringResource(fieldNames.getValue(field)), KeyboardTheme.hex(color), onClick = { editing = field }) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(Color(color)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!isNew) OutlinedButton(onClick = {
                store.delete(theme.id)
                if (prefs.themeId == theme.id) prefs.themeId = "modern_light"
                if (prefs.darkThemeId == theme.id) prefs.darkThemeId = "modern_dark"
                onBack()
            }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.delete)) }
            Button(onClick = {
                val dark = androidx.core.graphics.ColorUtils.calculateLuminance(theme.bg) < 0.4
                store.save(theme.copy(dark = dark))
                prefs.themeId = theme.id
                onBack()
            }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.save_and_use)) }
        }
    }

    editing?.let { field ->
        var hex by remember(field) { mutableStateOf(KeyboardTheme.hex(theme.fields().first { it.first == field }.second)) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(fieldNames.getValue(field))) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        swatches.forEach { c ->
                            Box(Modifier.size(32.dp).clip(CircleShape).background(Color(c)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { hex = KeyboardTheme.hex(c) })
                        }
                    }
                    OutlinedTextField(hex, { hex = it.take(7) }, label = { Text("HEX") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex") }
                        .onSuccess { theme = theme.with(field, it) }
                    editing = null
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
