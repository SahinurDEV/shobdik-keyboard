package io.github.devsahinur.keyboard.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.devsahinur.keyboard.BuildConfig
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.suggest.Dictionaries
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.ui.theme.LocalTn

@Composable
fun TypingScreen(prefs: Prefs, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.screen_typing), onBack) {
        SectionHeader(stringResource(R.string.section_suggestions))
        Group {
            val suggestions = rememberPref(prefs::suggestions)
            SwitchRow(stringResource(R.string.set_suggestions), suggestions, stringResource(R.string.set_suggestions_sub))
            SwitchRow(stringResource(R.string.set_phonetic_dict), rememberPref(prefs::phoneticDictionary), stringResource(R.string.set_phonetic_dict_sub), enabled = suggestions.value)
            SwitchRow(stringResource(R.string.set_next_word), rememberPref(prefs::nextWord), stringResource(R.string.set_next_word_sub), enabled = suggestions.value)
            SwitchRow(stringResource(R.string.set_auto_correct), rememberPref(prefs::autoCorrect), stringResource(R.string.set_auto_correct_sub))
            SwitchRow(stringResource(R.string.set_block_offensive), rememberPref(prefs::blockOffensive), stringResource(R.string.set_block_offensive_sub), enabled = suggestions.value)
            SwitchRow(stringResource(R.string.set_auto_space), rememberPref(prefs::autoSpaceAfterPick), stringResource(R.string.set_auto_space_sub))
            SwitchRow(stringResource(R.string.set_learn), rememberPref(prefs::learnWords), stringResource(R.string.set_learn_sub))
        }
        SectionHeader(stringResource(R.string.section_writing))
        Group {
            SwitchRow(stringResource(R.string.set_autocap), rememberPref(prefs::autoCapitalize), stringResource(R.string.set_autocap_sub))
            SwitchRow(stringResource(R.string.set_double_space), rememberPref(prefs::doubleSpacePeriod), stringResource(R.string.set_double_space_sub))
        }
        SectionHeader(stringResource(R.string.section_numbers))
        Group {
            SwitchRow(stringResource(R.string.set_number_row), rememberPref(prefs::numberRow), stringResource(R.string.set_number_row_sub))
            SwitchRow(stringResource(R.string.set_bangla_digits), rememberPref(prefs::banglaDigits), stringResource(R.string.set_bangla_digits_sub))
        }
        SectionHeader(stringResource(R.string.section_keys))
        Group {
            SwitchRow(stringResource(R.string.set_emoji_key), rememberPref(prefs::showEmojiKey), stringResource(R.string.set_emoji_key_sub))
            SwitchRow(stringResource(R.string.set_key_hints), rememberPref(prefs::keyHints), stringResource(R.string.set_key_hints_sub))
        }
    }
}

@Composable
fun FeelScreen(prefs: Prefs, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.screen_feel), onBack) {
        SectionHeader(stringResource(R.string.section_size))
        Group {
            var height by rememberPref(prefs::heightPercent)
            SliderRow(stringResource(R.string.set_height), height, 70..140, 5, { "$it%" }) { height = it }
            var heightLand by rememberPref(prefs::heightPercentLandscape)
            SliderRow(stringResource(R.string.set_height_land), heightLand, 60..140, 5, { "$it%" }) { heightLand = it }
            var gap by rememberPref(prefs::keyGapScale)
            SliderRow(stringResource(R.string.set_gap), gap, 0..200, 10, { "$it%" }) { gap = it }
            var radius by rememberPref(prefs::keyRadius)
            SliderRow(stringResource(R.string.set_radius), radius, 0..20, 1, { "$it dp" }) { radius = it }
        }
        SectionHeader(stringResource(R.string.section_feedback))
        Group {
            val sound = rememberPref(prefs::keySound)
            SwitchRow(stringResource(R.string.set_sound), sound)
            if (sound.value) {
                var vol by rememberPref(prefs::soundVolume)
                SliderRow(stringResource(R.string.set_volume), (vol * 100).toInt(), 5..100, 5, { "$it%" }) { vol = it / 100f }
            }
            val vibrate = rememberPref(prefs::vibrate)
            SwitchRow(stringResource(R.string.set_vibrate), vibrate)
            if (vibrate.value) {
                var ms by rememberPref(prefs::vibrateMs)
                SliderRow(stringResource(R.string.set_vibrate_ms), ms, 5..60, 5, { "$it ms" }) { ms = it }
            }
            SwitchRow(stringResource(R.string.set_preview), rememberPref(prefs::keyPreview), stringResource(R.string.set_preview_sub))
            SwitchRow(stringResource(R.string.set_animations), rememberPref(prefs::animations), stringResource(R.string.set_animations_sub))
            var lp by rememberPref(prefs::longPressMs)
            SliderRow(stringResource(R.string.set_long_press), lp, 200..800, 50, { "$it ms" }) { lp = it }
        }
    }
}

@Composable
fun GesturesScreen(prefs: Prefs, onBack: () -> Unit) {
    ScreenScaffold(stringResource(R.string.screen_gestures), onBack) {
        Group {
            SwitchRow(stringResource(R.string.set_space_swipe), rememberPref(prefs::spaceSwipeSwitch), stringResource(R.string.set_space_swipe_sub))
            SwitchRow(stringResource(R.string.set_space_cursor), rememberPref(prefs::spaceCursorMove), stringResource(R.string.set_space_cursor_sub))
            SwitchRow(stringResource(R.string.set_delete_swipe), rememberPref(prefs::deleteSwipeWord), stringResource(R.string.set_delete_swipe_sub))
            SwitchRow(stringResource(R.string.set_shortcuts), rememberPref(prefs::symbolShortcuts), stringResource(R.string.set_shortcuts_sub))
            SwitchRow(stringResource(R.string.set_volume_cursor), rememberPref(prefs::volumeCursor), stringResource(R.string.set_volume_cursor_sub))
            SettingRow(stringResource(R.string.set_globe_long), stringResource(R.string.set_globe_long_sub), R.drawable.ic_globe)
        }
    }
}

@Composable
fun PrivacyScreen(prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    val cleared = stringResource(R.string.privacy_cleared)
    ScreenScaffold(stringResource(R.string.screen_privacy), onBack) {
        InfoCard(stringResource(R.string.privacy_card_title), stringResource(R.string.privacy_card_body), icon = R.drawable.ic_lock)
        SectionHeader(stringResource(R.string.section_what_stays))
        Group {
            Column(Modifier.padding(horizontal = 20.dp)) {
                listOf(R.string.privacy_point_1, R.string.privacy_point_2, R.string.privacy_point_3, R.string.privacy_point_4, R.string.privacy_point_5).forEach {
                    Text("•  " + stringResource(it), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 4.dp))
                }
            }
        }
        SectionHeader(stringResource(R.string.section_learning))
        Group {
            SwitchRow(stringResource(R.string.set_learn), rememberPref(prefs::learnWords), stringResource(R.string.set_learn_sub))
            SettingRow(stringResource(R.string.privacy_clear), stringResource(R.string.privacy_clear_sub), R.drawable.ic_trash, onClick = { confirmClear = true })
        }
        SectionHeader(stringResource(R.string.section_clipboard))
        Group {
            val history = rememberPref(prefs::clipboardHistory)
            SwitchRow(stringResource(R.string.set_clip_history), history, stringResource(R.string.set_clip_history_sub))
            if (history.value) {
                var hours by rememberPref(prefs::clipboardKeepHours)
                val res = LocalResources.current
                SliderRow(stringResource(R.string.set_clip_keep), hours, 1..72, 1, { res.getString(R.string.hours, it) }) { hours = it }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text(stringResource(R.string.privacy_clear)) },
        text = { Text(stringResource(R.string.privacy_clear_confirm)) },
        confirmButton = {
            TextButton(onClick = {
                Dictionaries.get(context).clearLearned()
                confirmClear = false
                Toast.makeText(context, cleared, Toast.LENGTH_SHORT).show()
            }) { Text(stringResource(R.string.delete), color = LocalTn.current.error) }
        },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    ScreenScaffold(stringResource(R.string.screen_about), onBack) {
        InfoCard(stringResource(R.string.about_free_title), stringResource(R.string.about_free_body), icon = R.drawable.ic_heart)
        Group {
            SettingRow(stringResource(R.string.about_version), BuildConfig.VERSION_NAME, R.drawable.ic_info)
            if (BuildConfig.DISTRIBUTION == "play") {
                // Play Store builds: Play updates the app, so ask for a rating instead.
                SettingRow(stringResource(R.string.about_rate), stringResource(R.string.about_rate_sub), R.drawable.ic_star,
                    onClick = { KeyboardStatus.openStorePage(context) })
            } else {
                // The keyboard has no internet permission, so it cannot check by itself:
                // the latest release opens in the browser, where the version can be compared.
                SettingRow(stringResource(R.string.about_update), stringResource(R.string.about_update_sub, BuildConfig.VERSION_NAME), R.drawable.ic_refresh,
                    onClick = { KeyboardStatus.openUrl(context, KeyboardStatus.REPO_URL + "/releases/latest") })
            }
            SettingRow(stringResource(R.string.about_source), KeyboardStatus.REPO_URL.removePrefix("https://"), R.drawable.ic_code,
                onClick = { KeyboardStatus.openUrl(context, KeyboardStatus.REPO_URL) })
            SettingRow(stringResource(R.string.about_issue), stringResource(R.string.about_issue_sub), R.drawable.ic_bug,
                onClick = { KeyboardStatus.openUrl(context, KeyboardStatus.REPO_URL + "/issues") })
            SettingRow(stringResource(R.string.about_contribute), stringResource(R.string.about_contribute_sub), R.drawable.ic_star,
                onClick = { KeyboardStatus.openUrl(context, KeyboardStatus.REPO_URL + "/blob/main/CONTRIBUTING.md") })
            SettingRow(stringResource(R.string.about_license), stringResource(R.string.about_license_sub), R.drawable.ic_spellcheck,
                onClick = { KeyboardStatus.openUrl(context, KeyboardStatus.REPO_URL + "/blob/main/LICENSE") })
        }
        Text(
            stringResource(R.string.about_name_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp).fillMaxWidth(),
        )
    }
}
