# APEX Desktop Launcher

A native Android HOME launcher with a Linux-inspired desktop workspace.

## Implemented features

- Can be selected as the Android Home app / launcher.
- Desktop wallpaper and top panel with live clock and battery percentage.
- Bottom dock and Start menu.
- Installed Android application drawer; selecting an app launches the real installed app.
- Multiple internal application windows with drag, minimize, maximize and close controls.
- File manager for the app-private `Workspace` directory: browse, create files/folders, open/edit, rename and delete.
- Code editor that edits and saves real text files in the app-private workspace.
- Terminal using Android's `/system/bin/sh`, executed as the app's own UID and limited by Android's application sandbox.
- Developer workspace shortcuts and Kotlin starter file.
- Dark/light theme preference saved on device.
- GitHub Actions workflow to build a debug APK.

## Build requirements

- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Android SDK 35

GitHub Actions builds `app/build/outputs/apk/debug/app-debug.apk`.

## Install and choose launcher

1. Install the APK.
2. Press the Android Home button.
3. Choose **APEX Desktop Launcher**.
4. Choose **Always** if you want it to be the default Home app.
5. To switch back, use Android Settings > Apps > Default apps > Home app.

## Important Android limitations

This is a real Android launcher application, not a Linux distribution or a replacement Android OS.

- It launches installed Android apps as normal Android activities. Android does not let an ordinary third-party launcher embed arbitrary apps inside movable desktop windows. The movable windows in this project are the launcher's own built-in tools.
- The file manager starts in the app-private `files/Workspace` directory. It does not silently browse all phone storage. A future version can add Android's Storage Access Framework document picker for user-approved access.
- The terminal starts a shell process as this app's UID. Android sandbox and SELinux restrictions still apply; it is not root and does not provide a complete Linux distribution.
- The code editor saves text files. It does not yet compile Android projects or provide a full IDE toolchain.
- Some Android manufacturers may restrict third-party HOME launchers or change how the Home selection dialog appears.

## Package

`com.apex.launcher`
