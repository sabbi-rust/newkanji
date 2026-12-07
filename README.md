# Kanji Unlock

Android app (Kotlin + Jetpack Compose). When you unlock your phone it opens a prompt asking you to draw a random kanji word.

## Getting an APK onto your phone

This zip is the source project, not an installed app. Pick one way to turn it into an APK:

**A. Android Studio** (Ladybug or newer)
1. Open this folder, let Gradle sync.
2. Build > Build Bundle(s) / APK(s) > Build APK(s).
3. Send `app/build/outputs/apk/debug/app-debug.apk` to your phone and open it. Allow "install unknown apps" for the app you opened it from if Android asks.

**B. No Android Studio: build in the cloud with GitHub (free)**
1. Create a GitHub repository and upload the contents of this folder (keep the `.github` folder).
2. Open the repository's Actions tab, run "Build APK" (it also runs on every push).
3. When it finishes, download the `KanjiUnlock-APK` artifact (a zip containing `app-debug.apk`), unzip it, and send the APK to your phone.

**"App was not installed"?** Builds made before the fixed key (`app/debug.keystore`) was added were each signed with a different random key, and Android will not install one over another. Uninstall the old Kanji Unlock app once, then install the new APK. From then on, new builds install over the old one and keep your settings. Make sure `app/debug.keystore` is uploaded to GitHub too.

The app id is now `com.example.kanjidraw`, so it installs as a separate app next to any older copy. Once the new one works, uninstall the old "Kanji Unlock" (two apps with the same name will be listed until then).

## First run on the phone

1. Open the app, tap **Grant permission** (Display over other apps), then switch on **Prompt on unlock**.
2. Lock and unlock the phone. **Try the prompt now** tests without locking.

## The prompt

Vocabulary words are multiple choice. Single kanji are drawn.

**Vocabulary (multiple choice):** shows the word in kanji with four English meanings to pick from. Hint 1 shows the kana, hint 2 shows the meaning, then the button becomes **Skip**, which reveals the answer and closes. A wrong pick greys that option out; a right pick shows the answer and closes.

**Single kanji (drawing):**
- Shows only the English meaning and a **Hint** button.
- Hint 1 shows the kana (for single kanji, the on/kun readings). Hint 2 shows the kanji.
- After hint 2 the button becomes **Skip**, which shows the correct answer and then closes the window.
- **Done** also shows the answer (your drawing stays visible for comparison), then closes after a few seconds.
- The back button, the ✕ at the top right, or turning the screen off closes the prompt, so you are never locked out of your phone.

## Word list

- Source: the vocab and kanji tabs of the Coto JLPT Grammar and Vocab Mega List (grammar tabs ignored). 9,479 entries: N5 583, N4 659, N3 1,945, N2 1,864, N1 4,428.
- Settings has an on/off switch for each of N5 to N1 (default: N5 only), and a switch for vocabulary words vs single kanji (default: both). At least one of each must stay on.
- Rows left out of the import: 12 with no English meaning and 32 kana-only vocab entries with no kanji to draw.
- Words live in `app/src/main/assets/words.txt`, one per line: `level|type|kanji|kana|meaning` (type `V` = vocabulary, `K` = single kanji). Add lines to grow the list.

## How it works

- `UnlockService`: a foreground service listening for `ACTION_USER_PRESENT`. This broadcast cannot be declared in the manifest on modern Android, so the service holds it. It shows a small low-priority notification.
- The quiz is shown as an overlay window ("Display over other apps"), because Android blocks apps from opening a normal screen from the background. If the overlay can't be shown, the service falls back to opening the prompt screen.
- The **Status** card in the app shows whether the listener is running and the last unlock event it handled. If it says "none yet" after you unlock, the phone is not delivering the unlock event to the app (usually battery restrictions).
- `BootReceiver` restarts the service after reboot.
- The drawing is not graded by the app. You compare against the revealed answer.

## Known limits

- Some phone makers (Xiaomi, Oppo, Vivo, Samsung and others) kill background services or block background pop-ups. Set battery usage to Unrestricted and allow background pop-ups for this app.
- The project has not been compiled yet. If the first build reports an error, send it back and it can be fixed quickly.
- The debug APK is signed with a debug key: fine for your own phone, not for the Play Store.
