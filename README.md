<div align="center">

# Shobdik Keyboard · শব্দিক কিবোর্ড

**A free, open-source Bangla and English keyboard for Android that works completely offline.**

[![Release APK](https://github.com/SahinurDEV/shobdik-keyboard/actions/workflows/release.yml/badge.svg)](https://github.com/SahinurDEV/shobdik-keyboard/actions/workflows/release.yml)
[![Latest release](https://img.shields.io/github/v/release/SahinurDEV/shobdik-keyboard?include_prereleases&label=download)](https://github.com/SahinurDEV/shobdik-keyboard/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![No internet permission](https://img.shields.io/badge/internet%20permission-none-success)

<img src="docs/screenshots/next-word.png" width="240" alt="Avro phonetic typing: after তুমি কেমন the keyboard suggests আছো">
<img src="docs/screenshots/emoji.png" width="240" alt="Emoji panel with categories and search">
<img src="docs/screenshots/themes.png" width="240" alt="Theme picker with Material You, Modern and Classic themes">

</div>

---

Shobdik has no internet permission, so nothing you type can leave your phone. It has no ads,
no account and no paid version, and every feature works offline.

## Contents

- [Features](#features)
- [Download](#download)
- [Privacy](#privacy)
- [Build from source](#build-from-source)
- [Releases and CI/CD](#releases-and-cicd)
- [Project structure](#project-structure)
- [Layout file format](#layout-file-format)
- [Contributing](#contributing)
- [License and credits](#license-and-credits)

## Features

### Typing

| | |
|---|---|
| **Layouts** | English (QWERTY), অভ্র ফোনেটিক, প্রভাত, জাতীয় (২০১৮), জাতীয়, সহজ (beta) |
| **Switching** | Keep up to three layouts on and swipe the space bar (`‹ অভ্র ›`) to move between them. The names slide across as you swipe, with a bubble above showing where you are going. A globe key is optional. |
| **Phonetic** | Type `ami banglay gan gai` and get `আমি বাংলায় গান গাই`. The word list picks the likely spelling (`bhalo` → ভালো), and the keyboard remembers the spellings you choose. |
| **Suggestions** | Completions from about 35,000 Bangla and 40,000 English words, plus words you type often. Words that fit the sentence come first (`I want to s` → `see`), and in Avro the spelling that fits the sentence wins. |
| **Next word** | Predicts the next word offline (`আমি তোমাকে` → `ভালোবাসি`, `I want to` → `go`) from a small built-in word-pair model, and learns which word you usually type next. Nothing leaves your phone. |
| **Auto-correct** | Fixes small English typos when you press space (`teh` → the). Press backspace straight away to undo it. |
| **Offensive words** | Kept out of suggestions unless you turn this off. |
| **Long-press** | Symbols on the letters (`a` → @, `k` → (…), digits on the top row and accents on vowels. The small hint in each key's corner shows what a long-press types. |

### Panels and tools

- **Clipboard history.** Pin items and choose how long the rest are kept. It skips copies from
  password fields and copies an app marks sensitive.
- **Emoji.** Every emoji in Unicode 18.0 that your phone can draw, in a full-height panel. Swipe
  sideways to move between categories, long-press for skin tones, and search by name.
- **Cursor and selection keys.** Arrow keys, select, select all, copy, cut and paste.
- **Voice typing.** Hands over to your phone's voice keyboard, for example Google voice typing.
- **Gestures.** Slide on the space bar to move the cursor, swipe left on delete to delete a
  whole word, and optionally use the volume keys to move the cursor.
- **Shortcuts like Ctrl.** Slide from `?123` onto a letter: A select all, C copy, X cut, V paste,
  Z undo, Y redo. On Bangla layouts they sit where the letters are on QWERTY.
- **Fits the screen.** Keys grow on tall phones (52dp rows on an 800dp-tall screen, up to 64dp).

### Make it yours

- Edit any key: what it types, its shift character, long-press list, label, width and position.
  You can also add rows or build a whole new layout.
- Use the built-in themes (Classic Light and Classic Dark are the defaults) or design your own
  colour by colour, with an automatic dark theme.
- Set the keyboard height separately for portrait and landscape, and change key spacing, corner
  radius, sound, vibration, key preview and long-press delay.
- Reorder the toolbar and choose which buttons it shows.
- Save everything to a backup file, restore it on another phone, or switch between named profiles.

### Works on every phone

Shobdik fits small screens and tablets, large system fonts, landscape, split screen, and
gesture or 3-button navigation. The app is in English and Bangla.

## Download

Get the APK from [**Releases**](https://github.com/SahinurDEV/shobdik-keyboard/releases):

- **Latest build** is rebuilt automatically after every change to `main`.
- **Versioned releases** (`v1.0.0` and later) are stable builds.

After installing, open the app and follow the three setup steps: turn the keyboard on, choose
it, and pick your layouts.

## Privacy

| | |
|---|---|
| Internet | None. The app does not request the `INTERNET` permission. |
| Password and incognito fields | No suggestions, no learning, no clipboard history, English layout only. |
| What is stored | Settings, your own layouts and themes, learned words, next-word pairs, and clipboard items if history is on. All of it stays in the app's private storage. |
| Cloud backup | Off (`allowBackup="false"`). Backups go only into files you save yourself. |
| Deleting data | **Privacy → Clear learned words**, or **Customize → Backup → Reset everything**. |

Android warns that any keyboard *could* collect what you type. This one doesn't, and the code
is here so anyone can check. Full details are in [PRIVACY.md](PRIVACY.md).

## Build from source

You need JDK 17 or newer and the Android SDK; Android Studio installs both.

```sh
git clone https://github.com/SahinurDEV/shobdik-keyboard.git
cd shobdik-keyboard

./gradlew assembleDebug                        # → app/build/outputs/apk/debug/
./gradlew :core:bangla:test testDebugUnitTest  # unit tests
./gradlew installDebug                         # install on a connected phone
```

The debug build installs next to a release build. Its id is `io.github.devsahinur.keyboard.debug`.

### Signed release

Create a `keystore.properties` file in the project root. Git ignores it.

```properties
storeFile=/absolute/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

Then run `./gradlew assembleRelease`. To build an installable test release without your own key,
run `./gradlew assembleRelease -PsignWithDebugKey=true`.

## Releases and CI/CD

| Workflow | Runs on | What it does |
|---|---|---|
| [`build.yml`](.github/workflows/build.yml) | Pull requests and branches other than `main` | Unit tests, then a debug APK as a build artifact |
| [`release.yml`](.github/workflows/release.yml) | Every push to `main` | Tests, then a release APK published as the rolling **Latest build** pre-release |
| | Tags `v*`, e.g. `git tag v1.0.0 && git push --tags` | Tests, then a permanent release with that version and notes generated from the commits |
| | **Actions → Release APK → Run workflow** | Either of the above, started by hand |

**Turning automatic releases off or on:** set the repository variable `AUTO_RELEASE` to `false`
under *Settings → Secrets and variables → Actions → Variables*. Delete the variable to turn them
back on.

**Signing:** add the secrets below so every release is signed with the same key and can update
the previous install. Without them the APK is signed with a temporary key: it installs, but it
can't update an earlier build.

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `SIGNING_STORE_PASSWORD` | Keystore password |
| `SIGNING_KEY_ALIAS` | Key alias |
| `SIGNING_KEY_PASSWORD` | Key password |

Each release also has a `SHA256SUMS.txt` file for checking the download.

## Project structure

```
core/bangla/            Pure Kotlin, unit-tested: phonetic engine, Bangla text rules,
                        word lists, phonetic suggestions, auto-correct
app/src/main/
  kotlin/.../ime/       Keyboard service, key drawing, layouts, panels, themes, dictionaries
  kotlin/.../ui/        Companion app (Jetpack Compose): setup, settings, editors, backup
  kotlin/.../settings/  Preferences, theme store, backup and profiles
  assets/layouts/       Built-in layouts (JSON)
  assets/dict/          Word lists (one word per line, most common first), next-word models (*.ngram) and blocked words
.github/workflows/      CI (build.yml) and CD (release.yml)
tools/build_ngram.py    Builds the next-word models from Wikipedia and Tatoeba text
```

## Layout file format

Each layout is one JSON file that describes only the letter rows. The keyboard adds the number
row, the bottom row and the symbol pages itself.

```json
{
  "id": "bn_example",
  "name": "উদাহরণ",
  "spaceLabel": "উদাহরণ",
  "language": "bn",
  "engine": "direct",
  "autoVowel": true,
  "shiftIsPage": true,
  "rows": [
    [ { "c": "ক", "s": "খ", "p": ["ক্ষ"] }, { "t": "delete", "w": 1.5 } ]
  ]
}
```

| Field | Meaning |
|---|---|
| `engine` | `direct`: each key types its character. `phonetic`: Latin letters become Bangla. |
| `autoVowel` | A vowel sign that does not follow a consonant becomes the full vowel (ি alone → ই). |
| `shiftIsPage` | Shift shows a second set of characters instead of capitals. The shift character appears in the key's corner. |
| `karStrip` | Show vowel signs in the suggestion bar after a consonant. |
| `beta`, `note` | Mark a layout as unfinished, and say where it came from. |
| key `c` / `s` | Character typed, and typed with shift |
| key `l` / `ls` | Label, if different from what is typed |
| key `p` / `ps` | Long-press choices, and with shift |
| key `h` | Corner hint, if the automatic one should be different |
| key `w` | Width; 1 is a normal key |
| key `t` | Special key: `shift`, `delete`, `enter`, `space`, `globe`, `emoji` |

Layouts edited in the app are saved in the same format and are included in backups.

**How accurate the layouts are:**

- **জাতীয়** and **জাতীয় (২০১৮)** use the three-row phone arrangement that Bangla phone keyboards
  commonly use: the same keys, shift characters and long-press characters. A vowel sign typed
  with no consonant before it becomes the full vowel (ি → ই). The 2018 revision still needs
  checking against BDS 1738:2018, and corrections are welcome.
- **প্রভাত** is based on the X keyboard `bd probhat` map, arranged into phone rows.
- **সহজ** is phonetic typing that ignores capital letters, so `taka` and `Taka` both give তাকা.
- **অভ্র ফোনেটিক** is our own implementation of the Avro phonetic rules. It contains no Avro code.

## Contributing

Bug reports, layout fixes, word lists, translations and code are all welcome. Read
[CONTRIBUTING.md](CONTRIBUTING.md) first. The UI design is in a
[public Figma file](https://www.figma.com/design/jpAs6iQ41yUafK2nBUBAqS).

## License and credits

Shobdik Keyboard is licensed under the [GNU GPL v3.0](LICENSE).

- The word lists are built from [FrequencyWords](https://github.com/hermitdave/FrequencyWords)
  by Hermit Dave (CC BY-SA 4.0, from OpenSubtitles 2018), merged with words written for this
  project.
- The next-word models (`assets/dict/*.ngram`, built with [`tools/build_ngram.py`](tools/build_ngram.py)) are
  counted from [Wikipedia](https://www.wikipedia.org/) (Bangla and Simple English, CC BY-SA 4.0, via the
  `wikimedia/wikipedia` 20231101 dataset) and [Tatoeba](https://tatoeba.org/) sentences (CC BY 2.0 FR).
  They hold only which words follow which, limited to the word lists above.
- The emoji list and names come from Unicode's `emoji-test.txt` (Emoji 18.0, Unicode License v3).
- Icons are Material Symbols (Apache 2.0).

Shobdik is an independent project and is not affiliated with any other keyboard app.
