# Privacy

Reefora Translate (formerly ScreenLingo) has no ads, no tracking and no account.

- **Screen capture stays on your device.** When you tap the bubble, the screen image is captured, read with on-device text recognition (Google ML Kit) and discarded. The image is never uploaded or saved.
- **Offline engine (default).** Translation runs on the phone with ML Kit's on-device models. No text or image leaves the device. ML Kit downloads language packs from Google when you first use a language or tap "Download offline language packs".
- **Online engines (optional).** Only if you choose Google Translate, DeepL or Gemini, the *recognised text* (not the image) is sent to that provider, under its terms and privacy policy. Google Translate uses an unofficial web endpoint that may stop working at any time and needs no key; DeepL and Gemini need your own API key, stored only on your device.
- API keys are encrypted with a key held in the Android Keystore and, like all settings, stored only in the app's private storage. They are excluded from Android backups.
- **Counting devices.** Once a day the app tells the developer that one more device uses it. It sends the app's name, its version, "android" and a code. The code is a hash of the app, the month and the device's Android ID, and it is another one every month. No name, text, image or network address is stored. The codes are deleted when the month is over, and only the totals stay. Nothing is sent on the first day, and **Settings › Count this device** turns it off.
- **Looking for a new version.** Once a day the app asks the developer's server, or GitHub when that server does not answer, for the latest release. The request carries nothing about you or the device. Nothing is downloaded until you press **Download**, and **Settings › Check for new versions** turns it off.

Questions: open an issue at https://github.com/Hafij-DEU/live-translate/issues
