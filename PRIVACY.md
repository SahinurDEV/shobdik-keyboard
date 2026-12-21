# Privacy

Shobdik Keyboard is built so that what you type stays on your phone.

## What the keyboard can and cannot do

- **No internet.** The app does not request Android's `INTERNET` permission. Its only
  permission is `VIBRATE`, for key vibration. Without the internet permission, Android does not
  let the app send anything over the network.
- **No account, no analytics, no ads.** There is nothing to sign in to and nothing to report to.

## What is saved, and where

Everything is saved in the app's private storage, which other apps cannot read:

| Data | Why | How to remove it |
|---|---|---|
| Settings, edited layouts, themes, profiles | Your choices | Customize › Backup & profiles › Reset everything |
| Learned words and phonetic choices | Better suggestions | Privacy › Clear learned words, or turn learning off |
| Clipboard history | Paste again later | Delete items in the clipboard panel. Items expire after the time you set, and history can be turned off |
| Recent emoji | The recent tab | Reset everything |

Android's own cloud backup is turned off for this app (`allowBackup="false"`). Your data only
leaves the phone in a backup file that you save yourself. You can choose to leave learned words
out of that file.

## Password and private fields

When an app marks a field as a password, or asks keyboards not to learn from it (incognito or
private mode):

- no suggestions are shown and nothing is learned,
- the clipboard history does not record copies made there,
- Bangla layouts switch to English, so passwords are typed exactly.

Text that an app marks as sensitive when copying it (Android 13 and later, used by password
managers and banking apps) is never added to the clipboard history.

## Android's keyboard warning

When you turn on any keyboard, Android warns that it may be able to collect everything you type.
That is true of every keyboard app, which is why Android always asks. Shobdik's code is public
so anyone can check what it does: https://github.com/SahinurDEV/typenova-keyboard
