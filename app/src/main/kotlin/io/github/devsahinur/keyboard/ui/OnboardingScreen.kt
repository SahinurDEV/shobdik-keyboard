package io.github.devsahinur.keyboard.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.ui.theme.LocalTn
import kotlinx.coroutines.delay

/**
 * First run: what the app is, then Android's two steps (turn on, choose), each explained
 * plainly, then layouts. Android shows its own warning when you turn on any keyboard;
 * we say why before it appears, and never imitate it.
 */
@Composable
fun OnboardingScreen(prefs: Prefs, onDone: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(KeyboardStatus.isEnabled(context)) }
    var selected by remember { mutableStateOf(KeyboardStatus.isSelected(context)) }

    // The system screens give no result back; check again while this screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            enabled = KeyboardStatus.isEnabled(context)
            selected = KeyboardStatus.isSelected(context)
            if (step == 1 && enabled) step = 2
            if (step == 2 && selected) step = 3
            delay(600)
        }
    }

    // Surface sets the text colour for dark mode too.
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
    Box(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize().padding(24.dp)) {
            if (step > 0) {
                LinearProgressIndicator(progress = { step / 4f }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.onb_step, step, 4), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (step) {
                    0 -> Welcome()
                    1 -> StepText(R.drawable.ic_keyboard, stringResource(R.string.onb_enable_title), stringResource(R.string.onb_enable_body)) {
                        InfoCard(
                            stringResource(R.string.onb_warning_title),
                            stringResource(R.string.onb_warning_body),
                            container = LocalTn.current.warningContainer,
                            content = MaterialTheme.colorScheme.onSurface,
                            icon = R.drawable.ic_info,
                        )
                    }
                    2 -> StepText(R.drawable.ic_check_circle, stringResource(R.string.onb_select_title), stringResource(R.string.onb_select_body))
                    3 -> {
                        StepText(R.drawable.ic_layouts, stringResource(R.string.onb_layouts_title), stringResource(R.string.onb_layouts_body))
                        LayoutPicker(prefs)
                    }
                    else -> {
                        StepText(R.drawable.ic_check_circle, stringResource(R.string.onb_done_title), stringResource(R.string.onb_done_body))
                        var text by remember { mutableStateOf("") }
                        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.try_typing)) }, minLines = 2)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (step in 1..3) TextButton(onClick = { step-- }) { Text(stringResource(R.string.back)) }
                Spacer(Modifier.weight(1f))
                when (step) {
                    0 -> Button(onClick = { step = if (enabled) (if (selected) 3 else 2) else 1 }) { Text(stringResource(R.string.onb_start)) }
                    1 -> Button(onClick = { KeyboardStatus.openEnableSettings(context) }) { Text(stringResource(R.string.onb_enable_button)) }
                    2 -> Button(onClick = { KeyboardStatus.showPicker(context) }) { Text(stringResource(R.string.onb_select_button)) }
                    3 -> Button(onClick = { step = 4 }) { Text(stringResource(R.string.next)) }
                    else -> Button(onClick = { prefs.onboardingDone = true; onDone() }) { Text(stringResource(R.string.onb_finish)) }
                }
            }
        }
    }
}

}

@Composable
private fun Welcome() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(24.dp))
        Image(painterResource(R.drawable.logo), null, Modifier.size(96.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.tagline), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Promise(R.drawable.ic_lock, stringResource(R.string.promise_offline))
        Promise(R.drawable.ic_heart, stringResource(R.string.promise_free))
        Promise(R.drawable.ic_layouts, stringResource(R.string.promise_layouts))
        Promise(R.drawable.ic_tune, stringResource(R.string.promise_custom))
    }
}

@Composable
private fun Promise(icon: Int, text: String) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.size(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun StepText(icon: Int, title: String, body: String, extra: @Composable () -> Unit = {}) {
    Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    extra()
}
