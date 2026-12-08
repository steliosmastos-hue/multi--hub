# Fold MultiHub PRO — Android starter

Kotlin + Jetpack Compose starter for a foldable-oriented floating launcher.

## Included in this first source drop
- Favorite-app selection and launch list
- Installed-app discovery and search in the picker
- Floating overlay bubble with drag movement
- Workspace storage and pair-launch attempt
- Neon-dark / light theme switch
- GitHub Actions debug APK workflow

## Platform limitations (important)
- Android/Samsung decides whether `FLAG_ACTIVITY_LAUNCH_ADJACENT` is honored. A third-party app cannot guarantee Split Screen on every firmware/app combination.
- Arbitrary freeform/Floating Window launch is not a public, universally available Android API. Samsung's One UI may require the user to invoke Pop-up view / Multi window from system UI. This starter does not claim to force it.
- Triple-window layout, true drag-and-drop between system windows, automatic fold-state-specific window placement, edge-snapping, advanced gesture customization, and recent-task embedding are planned for later iterations and require device testing / additional implementation.
- `QUERY_ALL_PACKAGES` is used for a sideloaded personal utility. Google Play distribution has package-visibility policy restrictions.
- Overlay permission and notification permission are controlled by Android Settings.

## Build
Open in Android Studio (JDK 17, Android SDK 35), or run:
`gradle :app:assembleDebug`

GitHub Actions builds and uploads `app-debug.apk` as an artifact.
