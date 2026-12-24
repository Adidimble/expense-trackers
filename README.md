# Expense Trackers

A small, offline Android app (Android 8.0 or newer) for recording expenses in rupees. You can add, edit and delete expenses by hand and, if you allow it, detect them from bank debit SMS. Nothing leaves the phone. There is no backup, so uninstalling the app erases all data.

This is currently a skeleton: the features are not implemented yet.

## Build

With JDK 17, the Android SDK and Gradle 8.14.3:

    gradle :core:test :app:testDebugUnitTest :app:assembleDebug

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Install on your phone

**Over USB:** turn on Developer options and USB debugging, connect the phone, then run

    adb install -r app/build/outputs/apk/debug/app-debug.apk

**From the file:** copy the APK to the phone, open it and allow installs from that app. Google Play Protect may block an APK that requests SMS permissions when it is opened from a browser, chat app or file manager. If so, install over USB.

If the SMS permission cannot be granted, open the app's App info screen, choose **Allow restricted settings** from the menu, then try again.

Debug APKs built on different machines may be signed with different keys. Android then refuses the update, and uninstalling first erases all expenses.
