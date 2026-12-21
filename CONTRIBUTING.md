# Contributing

Thank you for helping. Shobdik Keyboard is free and stays free, so every improvement reaches everyone.

## Ways to help

- **Report a problem:** open an issue with your phone model, Android version, the layout you
  were using and what happened. Please never paste anything you typed in a password field.
- **Layouts:** fix a key or add a layout as JSON in `app/src/main/assets/layouts`. The format is
  described in the README. Say where the layout comes from (a standard, a desktop keymap) in
  its `note`.
- **Word lists:** `app/src/main/assets/dict/bn.txt` and `en.txt` hold one word per line, most
  common first; lines starting with `#` are comments. Add only words you have written yourself
  or that come from a source with a compatible licence.
- **Translations:** strings live in `app/src/main/res/values*/strings.xml`.
- **Code:** see below.

## Working on the code

1. Build and test: `./gradlew :core:bangla:test testDebugUnitTest assembleDebug`.
2. Text rules and phonetic conversion live in `core/bangla`. Add a unit test for any change
   there.
3. Try changes on a real phone if you can, in both portrait and landscape, and with a large
   font size.
4. Keep the promises in the app: typing works offline, nothing is collected, password fields
   are never learned from, and no feature depends on payment.

Pull requests are welcome. Small, focused changes are easiest to review.

By contributing you agree that your work is licensed under GPL-3.0, like the rest of the project.
