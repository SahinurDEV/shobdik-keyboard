package io.github.devsahinur.keyboard.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.layout.LayoutRepository
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.ui.theme.LocalTn

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(prefs: Prefs, navigate: (Route) -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(true) }
    var layoutNames by remember { mutableStateOf(emptyList<String>()) }
    LifecycleResumeEffect(Unit) {
        enabled = KeyboardStatus.isEnabled(context)
        selected = KeyboardStatus.isSelected(context)
        val repo = LayoutRepository(context)
        layoutNames = prefs.enabledLayouts.mapNotNull { repo.get(it)?.name }
        // The keyboard chooser is a dialog and does not pause this screen, so watch the setting itself.
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = KeyboardStatus.isEnabled(context)
                selected = KeyboardStatus.isSelected(context)
            }
        }
        val resolver = context.contentResolver
        resolver.registerContentObserver(android.provider.Settings.Secure.getUriFor(android.provider.Settings.Secure.DEFAULT_INPUT_METHOD), false, observer)
        resolver.registerContentObserver(android.provider.Settings.Secure.getUriFor(android.provider.Settings.Secure.ENABLED_INPUT_METHODS), false, observer)
        onPauseOrDispose { resolver.unregisterContentObserver(observer) }
    }

    ScreenScaffold(stringResource(R.string.app_name), onBack = null) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (!enabled || !selected) {
            InfoCard(
                stringResource(R.string.home_setup_title),
                stringResource(if (!enabled) R.string.home_setup_enable else R.string.home_setup_select),
                container = LocalTn.current.warningContainer,
                content = MaterialTheme.colorScheme.onSurface,
                icon = R.drawable.ic_warning,
            ) {
                Button(onClick = { if (!enabled) navigate(Route.Onboarding) else KeyboardStatus.showPicker(context) }) {
                    Text(stringResource(if (!enabled) R.string.home_setup_button else R.string.onb_select_button))
                }
            }
        } else {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_check_circle), null, tint = LocalTn.current.success, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.home_ready), style = MaterialTheme.typography.labelLarge, color = LocalTn.current.success)
            }
        }

        var text by remember { mutableStateOf("") }
        OutlinedTextField(
            text, { text = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            label = { Text(stringResource(R.string.try_typing)) },
            placeholder = { Text(stringResource(R.string.try_typing_hint)) },
            minLines = 2,
        )

        SectionHeader(stringResource(R.string.home_layouts_on))
        FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            layoutNames.forEach { AssistChip(onClick = { navigate(Route.Layouts) }, label = { Text(it) }) }
            AssistChip(onClick = { navigate(Route.Layouts) }, label = { Text(stringResource(R.string.home_change)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(16.dp)) })
        }

        SectionHeader(stringResource(R.string.home_settings))
        val tiles = listOf(
            Triple(R.drawable.ic_layouts, R.string.screen_layouts, Route.Layouts),
            Triple(R.drawable.ic_palette, R.string.screen_themes, Route.Themes),
            Triple(R.drawable.ic_tune, R.string.screen_customize, Route.Customize),
            Triple(R.drawable.ic_spellcheck, R.string.screen_typing, Route.Typing),
            Triple(R.drawable.ic_keyboard, R.string.screen_feel, Route.Feel),
            Triple(R.drawable.ic_gesture, R.string.screen_gestures, Route.Gestures),
            Triple(R.drawable.ic_lock, R.string.screen_privacy, Route.Privacy),
            Triple(R.drawable.ic_info, R.string.screen_about, Route.About),
        )
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            val cols = if (maxWidth > 480.dp) 4 else 2
            val w = (maxWidth - 8.dp * (cols - 1)) / cols
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.forEach { (icon, label, route) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.width(w).heightIn(min = 104.dp).clickable { navigate(route) },
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            Text(stringResource(label), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        InfoCard(
            stringResource(R.string.home_oss_title),
            stringResource(R.string.home_oss_body),
            container = LocalTn.current.brandSecondaryContainer,
            content = LocalTn.current.brandOnSecondaryContainer,
            icon = R.drawable.ic_heart,
        ) {
            FilledTonalButton(onClick = { KeyboardStatus.openUrl(context, KeyboardStatus.REPO_URL) }) {
                Icon(painterResource(R.drawable.ic_code), null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_oss_button), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
