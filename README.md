# TypeNova

A free, open-source Bangla and English keyboard for Android. It works fully offline: the
keyboard has no internet permission, so nothing you type can leave your phone.

> **TypeNova is a working name** and will change. See [Renaming](#renaming).

## Features

- **Layouts:** English (QWERTY), অভ্র ফোনেটিক, প্রভাত, জাতীয় (২০১৮), জাতীয় and সহজ (beta).
  Turn on up to three, then swipe the space bar (`‹ English ›`) or tap the globe key to switch.
- **Phonetic typing:** type `ami bangla bhalobashi` and get `আমি বাংলা ভালোবাসি`. A local word
  list picks the likely spelling, and the keyboard remembers which spelling you choose.
- **Suggestions** for Bangla and English, learned on the phone only.
- **Customize everything:** edit any key (output, shift, long-press list, width, position), add
  rows, make your own layouts, design themes colour by colour, and reorder the toolbar. You can
  also change height, spacing, corner radius, sound, vibration and gestures.
- **Panels:** clipboard history (pin, expiry), emoji with recents, and cursor keys.
- **Backup:** save all settings, layouts and themes to a file you keep, restore it, or switch
  between named profiles.
- **Private by design:** password and incognito fields get no suggestions, no learning and no
  clipboard history. See [PRIVACY.md](PRIVACY.md).
- **Fits every phone:** small screens, large fonts, landscape, tablets, split screen and
  gesture or 3-button navigation.
- The app is in English and Bangla.

There is no paid version, no ads and no account.

## Build

You need JDK 17 or newer and the Android SDK (Android Studio installs both).

```sh
./gradlew assembleDebug                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :core:bangla:test testDebugUnitTest  # unit tests
```

Install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Then open TypeNova
and follow the setup steps.

To build a signed release, create `keystore.properties` in the project root (it is git-ignored):

```properties
storeFile=/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Then run `./gradlew assembleRelease`.

## Project layout

| Path | What it is |
|---|---|
| `core/bangla` | Pure Kotlin: phonetic conversion, Bangla text rules, word lists, suggestions. Unit-tested. |
| `app/.../ime` | The keyboard service, key drawing, layouts, panels, themes and dictionaries. |
| `app/.../ui` | The companion app (Jetpack Compose): setup, settings, editors and backup. |
| `app/src/main/assets/layouts` | Built-in layouts as JSON. |
| `app/src/main/assets/dict` | Word lists: one word per line, most common first. |

## Layout format

Each layout is one JSON file. The number row, bottom row and symbol pages are added by the
keyboard, so a layout file only describes the letter rows.

```json
{
  "id": "bn_example",
  "name": "উদাহরণ",
  "spaceLabel": "উদাহরণ",
  "language": "bn",
  "engine": "direct",
  "autoVowel": true,
  "rows": [
    [ { "c": "ক", "s": "খ", "p": ["ক্ষ"] }, { "t": "delete", "w": 1.5 } ]
  ]
}
```

| Field | Meaning |
|---|---|
| `engine` | `direct` (each key types its character) or `phonetic` (Latin letters are turned into Bangla). |
| `autoVowel` | Show a vowel sign as the full vowel when it does not follow a consonant (ি alone → ই). |
| `shiftIsPage` | Shift shows a second set of characters instead of capitals. |
| `karStrip` | Show vowel signs in the suggestion bar. |
| `beta`, `note` | Mark a layout as unfinished, and explain where it came from. |
| key `c` / `s` | Character typed, and with shift. |
| key `l` / `ls` | Label shown, if different from what is typed. |
| key `p` / `ps` | Long-press choices, and with shift. |
| key `h` | Small hint in the corner. |
| key `w` | Width; 1 is a normal key. |
| key `t` | Special key: `shift`, `delete`, `enter`, `space`, `globe`, `emoji`. |

Layouts edited in the app are saved as the same JSON under the app's private files and are
included in backups.

### Accuracy of the layouts

- **জাতীয় (২০১৮)** follows the 2018 revision as far as we know it. It still needs checking
  against the BDS 1738:2018 standard, and corrections are very welcome.
- **প্রভাত** follows the X keyboard (`bd probhat`) map.
- **অভ্র ফোনেটিক** is our own implementation of the Avro phonetic rules, not Avro's code.

## Renaming

The app id `io.github.devsahinur.keyboard` is brand-neutral, so a rename does not change the
package. To rebrand:

1. Replace `TypeNova` in `app/src/main/res/values/strings.xml` and `values-bn/strings.xml`.
2. Change the colours in `res/drawable/logo.xml` and `res/drawable/ic_launcher_*.xml`.
3. Change `REPO_URL` in `ui/KeyboardStatus.kt` if the repository moves.
4. Optionally rename the `Theme.TypeNova` style. Keep the backup format name `typenova-backup`
   so old backups still restore.

## Contributing

Bug reports, layouts, word lists, translations and code are all welcome. See
[CONTRIBUTING.md](CONTRIBUTING.md). The design is in a public Figma file:
https://www.figma.com/design/jpAs6iQ41yUafK2nBUBAqS

## License

GPL-3.0. See [LICENSE](LICENSE).
