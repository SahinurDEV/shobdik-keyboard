package io.github.devsahinur.keyboard.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.layout.LayoutRepository
import io.github.devsahinur.keyboard.settings.Prefs

/** Switch layouts on and off (at most three). Shared by onboarding and the Layouts screen. */
@Composable
fun LayoutPicker(prefs: Prefs, onEdit: ((String) -> Unit)? = null) {
    val context = LocalContext.current
    val repo = remember { LayoutRepository(context) }
    val all = remember { repo.all() }
    var enabled by remember { mutableStateOf(prefs.enabledLayouts) }
    val limitMsg = stringResource(R.string.layouts_limit_toast)
    val minMsg = stringResource(R.string.layouts_min_toast)

    fun toggle(id: String, on: Boolean) {
        val now = enabled.toMutableList()
        if (on) {
            if (now.size >= Prefs.MAX_LAYOUTS) { Toast.makeText(context, limitMsg, Toast.LENGTH_SHORT).show(); return }
            now += id
        } else {
            if (now.size <= 1) { Toast.makeText(context, minMsg, Toast.LENGTH_SHORT).show(); return }
            now -= id
        }
        prefs.enabledLayouts = now
        enabled = prefs.enabledLayouts
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.layouts_selected, enabled.size, Prefs.MAX_LAYOUTS),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        all.forEach { layout ->
            val on = layout.id in enabled
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { toggle(layout.id, !on) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(layout.name, style = MaterialTheme.typography.titleMedium)
                        if (layout.beta) { Spacer(Modifier.size(8.dp)); Badge(stringResource(R.string.badge_beta)) }
                        if (repo.isCustomized(layout.id)) {
                            Spacer(Modifier.size(8.dp))
                            Badge(stringResource(R.string.badge_custom), MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                    Text(layoutDescription(layout.id), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onEdit != null) IconButton(onClick = { onEdit(layout.id) }) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.cd_edit_layout), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = on, onCheckedChange = { toggle(layout.id, it) })
            }
        }
    }
}

@Composable
fun layoutDescription(id: String): String = stringResource(
    when (id) {
        "en_qwerty" -> R.string.layout_desc_en
        "bn_avro" -> R.string.layout_desc_avro
        "bn_probhat" -> R.string.layout_desc_probhat
        "bn_jatiyo_2018" -> R.string.layout_desc_jatiyo2018
        "bn_jatiyo" -> R.string.layout_desc_jatiyo
        "bn_sohoj" -> R.string.layout_desc_sohoj
        else -> R.string.layout_desc_custom
    },
)

@Composable
fun LayoutsScreen(prefs: Prefs, onBack: () -> Unit, onEdit: (String) -> Unit) {
    ScreenScaffold(stringResource(R.string.screen_layouts), onBack) {
        Group {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(R.string.layouts_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LayoutPicker(prefs, onEdit)
            }
        }
        SectionHeader(stringResource(R.string.section_switching))
        Group {
            SwitchRow(stringResource(R.string.set_space_swipe), rememberPref(prefs::spaceSwipeSwitch), stringResource(R.string.set_space_swipe_sub))
            SwitchRow(stringResource(R.string.set_show_globe), rememberPref(prefs::showGlobe), stringResource(R.string.set_show_globe_sub))
        }
    }
}
