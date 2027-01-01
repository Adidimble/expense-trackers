# Expense Trackers

A small, offline Android app (Android 8.0 or newer) for recording expenses in rupees. You can add, edit and delete expenses by hand and, if you allow it, detect them from bank debit SMS. Nothing leaves the phone. There is no backup, and Android is told not to copy the data to the cloud or to a new phone, so uninstalling the app erases it.

## Use

Type an amount, pick a category (and a date if it is not today) and tap **Save**. Tap an expense to edit or delete it.

**Scan SMS** asks for the SMS permissions and then reads your inbox. Once allowed, new debit messages are recorded as they arrive. If some were missed while the app was stopped (for example after Force stop), tap **Scan SMS** again to catch them. A message is only recorded once, even if you edited or deleted its expense.

## Build

With JDK 17, the Android SDK and Gradle 8.14.3:

    gradle :core:test :app:testDebugUnitTest :app:assembleDebug

To build only the debug APK, run `gradle :app:assembleDebug`.

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Signing

Use the release APK on your own phone. It is signed with one permanent key, so every later release APK installs over it and keeps your expenses:

    gradle :app:assembleRelease

The APK is written to `app/build/outputs/apk/release/app-release.apk`. To publish an update, raise `versionCode` in `app/build.gradle` first.

The key is not in this repository. The build reads `expense-trackers-signing/signing.properties` in your home folder, or the file named by the `EXPENSE_TRACKERS_SIGNING` environment variable:

    storeFile=expense-trackers.p12
    keyAlias=expense-trackers
    password=...

`storeFile` is relative to that file. Without it, the release APK is unsigned (`app-release-unsigned.apk`) and Android will not install it.

**Back up that folder somewhere private.** If the key is lost, no update can be installed over the app, and anyone who has the key can sign an app that replaces yours.

## Install on your phone

**Over USB:** turn on Developer options and USB debugging, connect the phone, then run

    adb install -r app/build/outputs/apk/release/app-release.apk

**From the file:** copy the APK to the phone, open it and allow installs from that app. Google Play Protect may block an APK that requests SMS permissions when it is opened from a browser, chat app or file manager. If so, install over USB.

If the SMS permission cannot be granted, open the app's App info screen, choose **Allow restricted settings** from the menu, then try again.

Uninstalling the app erases all data. Debug APKs, including the one GitHub builds, are signed with a throwaway key that differs between machines. Android will not install one over the release APK or the other way round, and uninstalling first erases all expenses.

## Still to check on a real phone

The permission prompt, SMS arriving with the app open and closed, rescanning and the screen layout were checked by hand on an Android 14 emulator with made-up messages. On your own phone, check that:

- Your own bank's debit SMS are detected with the right amount and merchant. Banks word them differently, and one that is not recognised is skipped.
- An SMS that arrives while the app is closed shows up in the list. Some phones stop apps in the background; **Scan SMS** picks up anything missed.
