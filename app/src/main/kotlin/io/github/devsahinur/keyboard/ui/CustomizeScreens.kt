package io.github.devsahinur.keyboard.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.layout.KeyDef
import io.github.devsahinur.keyboard.ime.layout.KeyType
import io.github.devsahinur.keyboard.ime.layout.LayoutDef
import io.github.devsahinur.keyboard.ime.layout.LayoutRepository
import io.github.devsahinur.keyboard.settings.Backup
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.ui.theme.LocalTn
import org.json.JSONObject

/** Everything you can change yourself, in one place. All of it is saved on this phone only. */
@Composable
fun CustomizeScreen(go: (Route) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { LayoutRepository(context) }
    var pickLayout by remember { mutableStateOf(false) }
    ScreenScaffold(stringResource(R.string.screen_customize), onBack) {
        InfoCard(stringResource(R.string.custom_local_title), stringResource(R.string.custom_local_body), icon = R.drawable.ic_lock)
        Group {
            SettingRow(stringResource(R.string.custom_keys), stringResource(R.string.custom_keys_sub), R.drawable.ic_edit, onClick = { pickLayout = true })
            SettingRow(stringResource(R.string.custom_toolbar), stringResource(R.string.custom_toolbar_sub), R.drawable.ic_drag, onClick = { go(Route.Toolbar) })
            SettingRow(stringResource(R.string.screen_feel), stringResource(R.string.custom_feel_sub), R.drawable.ic_keyboard, onClick = { go(Route.Feel) })
            SettingRow(stringResource(R.string.screen_gestures), stringResource(R.string.custom_gestures_sub), R.drawable.ic_gesture, onClick = { go(Route.Gestures) })
            SettingRow(stringResource(R.string.theme_create), stringResource(R.string.custom_theme_sub), R.drawable.ic_palette, onClick = { go(Route.ThemeEditor(null)) })
            SettingRow(stringResource(R.string.screen_backup), stringResource(R.string.custom_backup_sub), R.drawable.ic_backup, onClick = { go(Route.Backup) })
        }
    }
    if (pickLayout) AlertDialog(
        onDismissRequest = { pickLayout = false },
        title = { Text(stringResource(R.string.custom_pick_layout)) },
        text = {
            Column {
                repo.all().forEach { l ->
                    Text(
                        l.name,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { pickLayout = false; go(Route.KeyEditor(l.id)) }.padding(vertical = 12.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { pickLayout = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun functionLabel(t: KeyType) = when (t) {
    KeyType.SHIFT -> "⇧"; KeyType.DELETE -> "⌫"; KeyType.ENTER -> "↵"; KeyType.SPACE -> "␣"
    KeyType.GLOBE -> "🌐"; KeyType.EMOJI -> "☺"; else -> "?"
}

/**
 * Edit any layout key by key: what it types, its shifted character, long-press choices,
 * width and position; add or remove keys and rows. Saving writes your copy of the layout;
 * "Original" brings the built-in one back.
 */
@Composable
fun KeyEditorScreen(layoutId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { LayoutRepository(context) }
    val original = remember { repo.get(layoutId) } ?: run { onBack(); return }
    var rows by remember { mutableStateOf(original.rows.map { it.toList() }) }
    var name by remember { mutableStateOf(original.name) }
    var spaceLabel by remember { mutableStateOf(original.spaceLabel) }
    var selRow by remember { mutableIntStateOf(0) }
    var selKey by remember { mutableIntStateOf(0) }
    var confirmReset by remember { mutableStateOf(false) }
    var copyName by remember { mutableStateOf<String?>(null) }
    val userMade = repo.isUserMade(layoutId)
    val saved = stringResource(R.string.saved)

    fun update(r: Int, k: Int, f: (KeyDef) -> KeyDef) {
        rows = rows.mapIndexed { ri, row -> if (ri != r) row else row.mapIndexed { ki, key -> if (ki == k) f(key) else key } }
    }

    ScreenScaffold(stringResource(R.string.custom_keys_title, name), onBack) {
        Text(stringResource(R.string.custom_keys_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))

        // The layout, drawn like the keyboard. Tap a key to edit it.
        Column(
            Modifier.padding(12.dp).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            rows.forEachIndexed { r, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    val total = row.sumOf { it.width.toDouble() }.toFloat()
                    if (total < 10f) Spacer(Modifier.weight((10f - total) / 2f))
                    row.forEachIndexed { k, key ->
                        val sel = r == selRow && k == selKey
                        Box(
                            Modifier.weight(key.width).height(40.dp)
                                .background(if (key.type == KeyType.CHAR) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(6.dp))
                                .border(if (sel) 2.dp else 0.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(6.dp))
                                .clickable { selRow = r; selKey = k },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (key.type == KeyType.CHAR) key.labelFor(false) else functionLabel(key.type),
                                fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Clip,
                            )
                        }
                    }
                    if (total < 10f) Spacer(Modifier.weight((10f - total) / 2f))
                }
            }
        }

        val key = rows.getOrNull(selRow)?.getOrNull(selKey)
        if (key != null) {
            SectionHeader(stringResource(R.string.custom_this_key))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (key.type == KeyType.CHAR) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(key.code, { v -> update(selRow, selKey) { it.copy(code = v.take(8)) } }, Modifier.weight(1f),
                            label = { Text(stringResource(R.string.custom_types)) }, singleLine = true)
                        OutlinedTextField(key.shiftCode ?: "", { v -> update(selRow, selKey) { it.copy(shiftCode = v.take(8).ifEmpty { null }) } }, Modifier.weight(1f),
                            label = { Text(stringResource(R.string.custom_types_shift)) }, singleLine = true)
                    }
                    OutlinedTextField(key.label ?: "", { v -> update(selRow, selKey) { it.copy(label = v.take(8).ifEmpty { null }) } }, Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.custom_label)) }, singleLine = true, supportingText = { Text(stringResource(R.string.custom_label_sub)) })
                    OutlinedTextField(key.popup.joinToString(" "), { v -> update(selRow, selKey) { it.copy(popup = v.split(' ').filter(String::isNotBlank).take(12)) } }, Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.custom_popup)) }, singleLine = true, supportingText = { Text(stringResource(R.string.custom_popup_sub)) })
                } else {
                    Text(stringResource(R.string.custom_function_key), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SliderRow(stringResource(R.string.custom_width), (key.width * 10).toInt(), 5..40, 5, { String.format("%.1f", it / 10f) }) { w ->
                update(selRow, selKey) { it.copy(width = w / 10f) }
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (selKey > 0) {
                        rows = rows.mapIndexed { ri, row -> if (ri != selRow) row else row.toMutableList().also { java.util.Collections.swap(it, selKey, selKey - 1) } }
                        selKey--
                    }
                }) { Icon(painterResource(R.drawable.ic_chevron_left), stringResource(R.string.cd_move_left)) }
                IconButton(onClick = {
                    if (selKey < rows[selRow].size - 1) {
                        rows = rows.mapIndexed { ri, row -> if (ri != selRow) row else row.toMutableList().also { java.util.Collections.swap(it, selKey, selKey + 1) } }
                        selKey++
                    }
                }) { Icon(painterResource(R.drawable.ic_chevron_right), stringResource(R.string.cd_move_right)) }
                IconButton(onClick = {
                    rows = rows.mapIndexed { ri, row -> if (ri != selRow) row else row.toMutableList().also { it.add(selKey + 1, KeyDef(code = "?", shiftCode = "?")) } }
                    selKey++
                }) { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.cd_add_key)) }
                IconButton(onClick = {
                    if (rows[selRow].size > 1) {
                        rows = rows.mapIndexed { ri, row -> if (ri != selRow) row else row.toMutableList().also { it.removeAt(selKey) } }
                        selKey = selKey.coerceAtMost(rows[selRow].size - 1)
                    }
                }) { Icon(painterResource(R.drawable.ic_trash), stringResource(R.string.cd_delete_key)) }
            }
            // Row actions get their own line so long labels never wrap on narrow phones.
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    rows = rows.toMutableList().also { it.add(selRow + 1, listOf(KeyDef(code = "?", shiftCode = "?"))) }
                    selRow++; selKey = 0
                }) { Text(stringResource(R.string.custom_add_row)) }
                if (rows.size > 1) TextButton(onClick = {
                    rows = rows.toMutableList().also { it.removeAt(selRow) }
                    selRow = selRow.coerceAtMost(rows.size - 1); selKey = 0
                }) { Text(stringResource(R.string.custom_delete_row), color = LocalTn.current.error) }
            }
        }

        SectionHeader(stringResource(R.string.custom_layout_section))
        OutlinedTextField(name, { name = it.take(30) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), label = { Text(stringResource(R.string.custom_layout_name)) }, singleLine = true)
        OutlinedTextField(spaceLabel, { spaceLabel = it.take(14) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), label = { Text(stringResource(R.string.custom_space_label)) }, singleLine = true)

        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.weight(1f)) {
                Text(stringResource(if (userMade) R.string.delete else R.string.custom_original), maxLines = 1)
            }
            OutlinedButton(onClick = { copyName = "$name 2" }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.custom_copy), maxLines = 1) }
            Button(onClick = {
                repo.saveUser(original.copy(rows = rows, name = name.ifBlank { original.name }, spaceLabel = spaceLabel.ifBlank { name }))
                Toast.makeText(context, saved, Toast.LENGTH_SHORT).show()
                onBack()
            }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.save), maxLines = 1) }
        }
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(stringResource(if (userMade) R.string.custom_delete_layout else R.string.custom_original)) },
        text = { Text(stringResource(if (userMade) R.string.custom_delete_layout_body else R.string.custom_original_body)) },
        confirmButton = {
            TextButton(onClick = {
                repo.resetUser(layoutId)
                if (userMade) Prefs(context).let { p -> p.enabledLayouts = p.enabledLayouts - layoutId }
                confirmReset = false
                onBack()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
    )
    copyName?.let { cn ->
        AlertDialog(
            onDismissRequest = { copyName = null },
            title = { Text(stringResource(R.string.custom_copy)) },
            text = { OutlinedTextField(cn, { copyName = it.take(30) }, label = { Text(stringResource(R.string.custom_layout_name)) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    repo.createCopy(original.copy(rows = rows), cn.ifBlank { name })
                    copyName = null
                    Toast.makeText(context, saved, Toast.LENGTH_SHORT).show()
                    onBack()
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { copyName = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private val toolbarLabels = mapOf(
    "layouts" to R.string.tool_layouts, "clipboard" to R.string.tool_clipboard, "emoji" to R.string.tool_emoji,
    "theme" to R.string.tool_theme, "numpad" to R.string.tool_numpad, "cursor" to R.string.tool_cursor,
    "settings" to R.string.tool_settings, "hide" to R.string.tool_hide, "voice" to R.string.tool_voice,
)
private val toolbarIcons = mapOf(
    "layouts" to R.drawable.ic_layouts, "clipboard" to R.drawable.ic_clipboard, "emoji" to R.drawable.ic_emoji,
    "theme" to R.drawable.ic_palette, "numpad" to R.drawable.ic_numpad, "cursor" to R.drawable.ic_cursor,
    "settings" to R.drawable.ic_settings, "hide" to R.drawable.ic_keyboard_hide, "voice" to R.drawable.ic_mic,
)

/** Pick which buttons sit in the bar above the keys, and their order. */
@Composable
fun ToolbarScreen(prefs: Prefs, onBack: () -> Unit) {
    var order by remember {
        mutableStateOf(prefs.toolbar + Prefs.ALL_TOOLBAR.filter { it !in prefs.toolbar })
    }
    var on by remember { mutableStateOf(prefs.toolbar.toSet()) }
    fun save() { prefs.toolbar = order.filter { it in on } }

    ScreenScaffold(stringResource(R.string.custom_toolbar), onBack) {
        Text(stringResource(R.string.custom_toolbar_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
        order.forEachIndexed { i, item ->
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(toolbarIcons.getValue(item)), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Text(stringResource(toolbarLabels.getValue(item)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { if (i > 0) { order = order.toMutableList().also { java.util.Collections.swap(it, i, i - 1) }; save() } }, enabled = i > 0) {
                    Icon(painterResource(R.drawable.ic_arrow_up), stringResource(R.string.cd_move_up))
                }
                IconButton(onClick = { if (i < order.size - 1) { order = order.toMutableList().also { java.util.Collections.swap(it, i, i + 1) }; save() } }, enabled = i < order.size - 1) {
                    Icon(painterResource(R.drawable.ic_arrow_down), stringResource(R.string.cd_move_down))
                }
                Switch(checked = item in on, onCheckedChange = { checked ->
                    // Settings must stay reachable from the keyboard.
                    if (item == "settings" && !checked) return@Switch
                    on = if (checked) on + item else on - item
                    save()
                })
            }
        }
    }
}

/** Backup to a file you keep, restore from one, named profiles, and full reset. */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var profiles by remember { mutableStateOf(Backup.profiles(context)) }
    var includeLearned by remember { mutableStateOf(true) }
    var pendingImport by remember { mutableStateOf<JSONObject?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var newProfile by remember { mutableStateOf<String?>(null) }
    val doneMsg = stringResource(R.string.done)
    val badFile = stringResource(R.string.backup_bad_file)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(Backup.export(context, includeLearned).toString(2).toByteArray()) }
        }.onSuccess { Toast.makeText(context, doneMsg, Toast.LENGTH_SHORT).show() }
            .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("empty")
            JSONObject(text).also { require(it.optString("format") == "typenova-backup") }
        }.onSuccess { pendingImport = it }.onFailure { Toast.makeText(context, badFile, Toast.LENGTH_LONG).show() }
    }

    ScreenScaffold(stringResource(R.string.screen_backup), onBack) {
        InfoCard(stringResource(R.string.backup_card_title), stringResource(R.string.backup_card_body), icon = R.drawable.ic_backup)
        SectionHeader(stringResource(R.string.backup_file_section))
        Group {
            SettingRow(stringResource(R.string.backup_include_learned), stringResource(R.string.backup_include_learned_sub), onClick = { includeLearned = !includeLearned }) {
                Switch(checked = includeLearned, onCheckedChange = { includeLearned = it })
            }
            SettingRow(stringResource(R.string.backup_export), stringResource(R.string.backup_export_sub), R.drawable.ic_backup,
                onClick = { exportLauncher.launch("shobdik-backup.json") })
            SettingRow(stringResource(R.string.backup_import), stringResource(R.string.backup_import_sub), R.drawable.ic_refresh,
                onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) })

        }
        SectionHeader(stringResource(R.string.backup_profiles_section))
        Text(stringResource(R.string.backup_profiles_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
        Group {
            profiles.forEach { p ->
                SettingRow(p, null, R.drawable.ic_tune) {
                    TextButton(onClick = { Backup.applyProfile(context, p); Toast.makeText(context, doneMsg, Toast.LENGTH_SHORT).show() }) { Text(stringResource(R.string.backup_apply)) }
                    IconButton(onClick = { Backup.deleteProfile(context, p); profiles = Backup.profiles(context) }) {
                        Icon(painterResource(R.drawable.ic_trash), stringResource(R.string.delete))
                    }
                }
            }
            SettingRow(stringResource(R.string.backup_save_profile), null, R.drawable.ic_add, onClick = { newProfile = "" })

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SettingRow(stringResource(R.string.backup_reset), stringResource(R.string.backup_reset_sub), R.drawable.ic_warning, onClick = { confirmReset = true })
        }
    }

    pendingImport?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.backup_import)) },
            text = { Text(stringResource(R.string.backup_import_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    runCatching { Backup.import(context, json) }
                        .onSuccess { Toast.makeText(context, doneMsg, Toast.LENGTH_SHORT).show(); profiles = Backup.profiles(context) }
                        .onFailure { Toast.makeText(context, badFile, Toast.LENGTH_LONG).show() }
                    pendingImport = null
                }) { Text(stringResource(R.string.backup_restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    newProfile?.let { name ->
        AlertDialog(
            onDismissRequest = { newProfile = null },
            title = { Text(stringResource(R.string.backup_save_profile)) },
            text = { OutlinedTextField(name, { newProfile = it.take(40) }, label = { Text(stringResource(R.string.backup_profile_name)) }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) { Backup.saveProfile(context, name); profiles = Backup.profiles(context) }
                    newProfile = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { newProfile = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(stringResource(R.string.backup_reset)) },
        text = { Text(stringResource(R.string.backup_reset_confirm)) },
        confirmButton = {
            TextButton(onClick = {
                Backup.resetAll(context)
                profiles = emptyList()
                confirmReset = false
                Toast.makeText(context, doneMsg, Toast.LENGTH_SHORT).show()
            }) { Text(stringResource(R.string.backup_reset_button), color = LocalTn.current.error) }
        },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
