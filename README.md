# Calm Launcher

A quiet home screen for Android. It adds a short pause before the apps you open out of boredom and hides them at night.

Most of us don't decide to scroll for an hour. We unlock the phone and tap an icon without thinking. Then the hour is gone. Calm Launcher makes that tap a decision again, without blocking the apps you need.

> **Early version.** It works day to day, but it has only been used on one phone, an OPPO with Android 13. The text is in English only.

## What it does

- **A pause before distracting apps.** A 10-second countdown shows how often you have opened the app today. It also shows one of your own ideas for something better to do.
- **Night hours.** Social, browser and scrolling apps disappear from 22:00 to 07:00, or at the hours you choose.
- **Scrolling time.** Apps like TikTok only appear for one hour a day.
- **A calm home screen.** A clock, up to 16 apps and a dock with four more. Your own photo sits behind them.
- **Search in groups.** Swipe up or down to find your other apps, sorted into groups like Travel, Money and Work.

### Rules that are hard to break on impulse

Making a rule stricter works at once. You can undo it for 10 minutes. Making one looser asks "Are you sure?" and waits 10 seconds. During night hours, rules can't be made looser at all.

### How apps are treated

| Group | What happens | Starts with |
|---|---|---|
| Always available | Opens at once | Everything not listed below |
| Short wait | 10-second pause, never hidden | Well-known betting apps |
| Messaging | 10-second pause, hidden at night | Instagram, Snapchat |
| Scrolling | 10-second pause, only during scrolling time | TikTok |
| Browser | 10-second pause, hidden at night, kept off the home screen | Browsers |

You can move any app to another group in the settings, except Phone and Settings. Those always work.

## Privacy

- **No internet permission.** The app can't send anything anywhere.
- **No access to your data.** It doesn't ask for contacts, location, notifications, usage history or Accessibility.
- **Everything stays on your phone.** It saves your layout, your rules, your ideas and a copy of the background photo you chose. It also counts how often you opened distracting apps today. Older counts are deleted the next time the launcher is on screen.
- **No backups.** Its data is left out of cloud backups and transfers to a new phone.

Like every home screen, it can see which apps you have installed, because it has to show them.

You can check the permissions yourself in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).

## What it can't do

Calm Launcher only works when you open apps through it. It can't stop you from:

- opening an app from a notification, a link, recent apps or the Play Store
- staying in an app once it is open
- changing the phone's clock
- switching to another home screen in Android's settings

It is there to slow you down, not to lock you out. It works well together with app timers in Android's Digital Wellbeing. A family DNS filter can block adult sites too.

If an app, a game or gambling is causing real trouble in your life, please talk to someone you trust or to a health professional. A home screen is not a treatment.

## Install

You need Android 11 or newer. There is no ready-made download yet, so you have to build it.

1. Install JDK 17 or newer and the Android SDK with platform 36.
2. Turn on USB debugging on your phone and connect it.
3. Run:

   ```bash
   ./gradlew assembleRelease
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```

4. Open Calm Launcher, hold an empty part of the home screen and tap **Choose home app**.

The build is signed with your own computer's debug key. A build from another computer won't install over it unless you uninstall first, which erases the launcher's settings.

## Using it

| To | Do this |
|---|---|
| Open search | Swipe up or down on the home screen, or tap **Search** |
| Close search | Swipe down from the top of the list |
| Add, move or remove an app | Hold its icon |
| Open the settings | Hold an empty part of the home screen |
| See your alarms | Tap the clock |

Swipes that start at the very edge of the screen belong to Android, so start a little further in.

## Development

Written in Kotlin with Jetpack Compose. The rules are in `model`, storage and Android access in `data`, the screens in `ui`. `LauncherViewModel` connects them.

```bash
./gradlew testDebugUnitTest   # logic only
scripts/test.sh               # everything, needs a running emulator
```

The on-screen tests erase the launcher's settings, so the script never runs them on a real phone.

## How it was made

The idea, the planning and the decisions are mine. Claude Opus 5.6, an AI model by Anthropic, helped write the code, the tests and this README.

## Licence

Copyright (C) 2026 AlexDTT

Calm Launcher is free software under the [GNU General Public License v3.0](LICENSE). You can use, change and share it. If you share a changed version, you have to share its source code under the same licence. It comes without any warranty.
