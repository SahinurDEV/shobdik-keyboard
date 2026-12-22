package io.github.devsahinur.keyboard.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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

    val tn = LocalTn.current
    val ready = enabled && selected
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
                .navigationBarsPadding(),
        ) {
            // Hero: brand, and whether the keyboard is ready to use.
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF00805E), Color(0xFF004D39))))
                    .drawBehind {
                        // The red sun of the flag, as a soft glow in the corner.
                        val sun = Offset(size.width * 0.92f, size.height * 0.1f)
                        val r = size.minDimension * 0.75f
                        drawCircle(Brush.radialGradient(listOf(Color(0x99F42A41), Color(0x00F42A41)), sun, r), r, sun)
                        val glow = Offset(size.width * 0.05f, size.height * 1.1f)
                        drawCircle(Brush.radialGradient(listOf(Color(0x33FFFFFF), Color(0x00FFFFFF)), glow, r * 0.6f), r * 0.6f, glow)
                    }
                    .padding(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).background(Color.White, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                            Image(painterResource(R.drawable.logo), null, Modifier.size(40.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                    if (ready) {
                        Row(
                            Modifier.background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_check_circle), null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.home_ready), style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    } else {
                        Text(
                            stringResource(if (!enabled) R.string.home_setup_enable else R.string.home_setup_select),
                            style = MaterialTheme.typography.bodyMedium, color = Color.White,
                        )
                        Button(
                            onClick = { if (!enabled) navigate(Route.Onboarding) else KeyboardStatus.showPicker(context) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF004D39)),
                        ) {
                            Icon(painterResource(R.drawable.ic_keyboard), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(if (!enabled) R.string.home_setup_button else R.string.onb_select_button))
                        }
                    }
                }
            }

            var text by rememberSaveable { mutableStateOf("") }
            TextField(
                text, { text = it },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                placeholder = { Text(stringResource(R.string.try_typing_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(20.dp)) },
                shape = RoundedCornerShape(20.dp),
                minLines = 2,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )

            SectionHeader(stringResource(R.string.home_layouts_on))
            FlowRow(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                layoutNames.forEach { name ->
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { navigate(Route.Layouts) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
                        .clickable { navigate(Route.Layouts) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.home_change), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }

            SectionHeader(stringResource(R.string.home_settings))
            val tiles = listOf(
                Tile(R.drawable.ic_layouts, R.string.screen_layouts, Route.Layouts, tn.brandPrimary),
                Tile(R.drawable.ic_palette, R.string.screen_themes, Route.Themes, Color(0xFFE0457B)),
                Tile(R.drawable.ic_tune, R.string.screen_customize, Route.Customize, Color(0xFF7C5CE0)),
                Tile(R.drawable.ic_spellcheck, R.string.screen_typing, Route.Typing, Color(0xFF2F7DE1)),
                Tile(R.drawable.ic_keyboard, R.string.screen_feel, Route.Feel, Color(0xFFE08A1E)),
                Tile(R.drawable.ic_gesture, R.string.screen_gestures, Route.Gestures, Color(0xFF13A3A3)),
                Tile(R.drawable.ic_lock, R.string.screen_privacy, Route.Privacy, tn.brandSecondary),
                Tile(R.drawable.ic_info, R.string.screen_about, Route.About, Color(0xFF6B7A90)),
            )
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val cols = if (maxWidth > 480.dp) 4 else 2
                val w = (maxWidth - 10.dp * (cols - 1)) / cols
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tiles.forEach { t ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.width(w).height(132.dp).clip(RoundedCornerShape(24.dp)).clickable { navigate(t.route) },
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                IconBubble(t.icon, t.color, 40.dp)
                                Text(stringResource(t.label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            InfoCard(
                stringResource(R.string.home_oss_title),
                stringResource(R.string.home_oss_body),
                container = tn.brandSecondaryContainer,
                content = tn.brandOnSecondaryContainer,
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
}

private class Tile(val icon: Int, val label: Int, val route: Route, val color: Color)
