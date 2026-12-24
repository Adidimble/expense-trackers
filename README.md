# Expense Trackers

A small, offline Android app (Android 8.0 or newer) for recording expenses in rupees. You can add, edit and delete expenses by hand and, if you allow it, detect them from bank debit SMS. Nothing leaves the phone. There is no backup, so uninstalling the app erases all data.

## Use

Type an amount, pick a category (and a date if it is not today) and tap **Save**. Tap an expense to edit or delete it.

**Scan SMS** asks for the SMS permissions and then reads your inbox. Once allowed, new debit messages are recorded as they arrive. If some were missed while the app was stopped (for example after Force stop), tap **Scan SMS** again to catch them. A message is only recorded once, even if you edited or deleted its expense.

## Build

With JDK 17, the Android SDK and Gradle 8.14.3:

    gradle :core:test :app:testDebugUnitTest :app:assembleDebug

To build only the debug APK, run `gradle :app:assembleDebug`.

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Install on your phone

**Over USB:** turn on Developer options and USB debugging, connect the phone, then run

    adb install -r app/build/outputs/apk/debug/app-debug.apk

**From the file:** copy the APK to the phone, open it and allow installs from that app. Google Play Protect may block an APK that requests SMS permissions when it is opened from a browser, chat app or file manager. If so, install over USB.

If the SMS permission cannot be granted, open the app's App info screen, choose **Allow restricted settings** from the menu, then try again.

Uninstalling the app erases all data. Debug APKs built on different machines may be signed with different keys, and an APK signed with a different key cannot update the installed app. Android refuses the update, and uninstalling first erases all expenses.

## Still to check on a real phone

The automated tests run on a simulated Android, so check these by hand:

- The permission prompt appears on the first **Scan SMS**, and both allowing and refusing behave sensibly.
- A real bank debit SMS that arrives while the app is closed shows up in the list, and a later scan does not add it twice.
- The screens fit, with nothing hidden behind the system bars or the keyboard.
