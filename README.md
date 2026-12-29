<p align="center">
  <img src="docs/brand/icon.svg" alt="" width="88" height="88">
</p>

<h1 align="center">Elsewhere</h1>

<h3 align="center">Use your phone less. Be elsewhere.</h3>

<p align="center">
  A quiet home screen for Android. It adds a short pause before<br>
  the apps you open out of boredom and hides them at night.
</p>

<p align="center">
  <img src="docs/brand/badge-android.svg" alt="Android 11 or newer">
  <a href="app/src/main/AndroidManifest.xml"><img src="docs/brand/badge-internet.svg" alt="Internet permission: none"></a>
  <a href="#light-on-purpose"><img src="docs/brand/badge-size.svg" alt="Size: 2 MB"></a>
  <a href="LICENSE"><img src="docs/brand/badge-licence.svg" alt="Licence: GPL-3.0"></a>
</p>

<p align="center">
  <a href="#features"><strong>Features</strong></a> ·
  <a href="#privacy"><strong>Privacy</strong></a> ·
  <a href="#install"><strong>Install</strong></a> ·
  <a href="#using-it"><strong>Using it</strong></a> ·
  <a href="#development"><strong>Development</strong></a>
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="32%" alt="Home screen with a large clock, seven apps and a dock">
  <img src="docs/screenshots/search.png" width="32%" alt="Search screen with apps in groups such as Travel and Tools">
  <img src="docs/screenshots/wait.png" width="32%" alt="Ten second pause before Chrome opens, with the text Opened 3 times today">
</p>

> [!NOTE]
> **Early version.** It works day to day, but it has only been used on one phone, an OPPO with Android 13. The text is in English only.

## Features

<table>
  <tr>
    <td width="50%" valign="top"><strong>A pause before distracting apps</strong><br>A 10-second countdown shows how often you have opened the app today and one of your own ideas for something better to do.</td>
    <td width="50%" valign="top"><strong>Night hours</strong><br>Social, browser and scrolling apps disappear from 22:00 to 07:00, or at the hours you choose.</td>
  </tr>
  <tr>
    <td valign="top"><strong>Scrolling time</strong><br>Optional. Apps you label as scrolling only appear at a time you choose, such as one hour a day.</td>
    <td valign="top"><strong>Rules that survive an impulse</strong><br>Stricter rules apply at once. Looser ones ask "Are you sure?" and wait 10 seconds. At night they can't be made looser at all.</td>
  </tr>
  <tr>
    <td valign="top"><strong>A calm home screen</strong><br>A clock, up to 16 apps and a dock with four more. Your own photo sits behind them.</td>
    <td valign="top"><strong>Search in groups</strong><br>Swipe up or down to find your other apps, sorted into groups like Travel, Money and Work.</td>
  </tr>
</table>

<details>
<summary><strong>How each kind of app is treated</strong></summary>

| Group | What happens | Starts with |
|---|---|---|
| Always available | Opens at once | Everything not listed below |
| Short wait | 10-second pause, never hidden | Nothing, you choose |
| Distracting | 10-second pause, hidden at night | Social and betting apps, unless you unselect them in the setup |
| Scrolling | 10-second pause, only during scrolling time. With scrolling time off, the same as distracting | Nothing, you choose |
| Browser | 10-second pause, hidden at night, kept off the home screen | Browsers |

You can move any app to another group in the settings, except Phone and Settings. Those always work. A stricter change can be undone for 10 minutes.

</details>

## Why I built this

I kept opening apps out of boredom. I would unlock my phone, tap an icon without thinking and lose far more time than I meant to.

I wanted a phone that helps with that: less doomscrolling, less social media, less browsing late at night and less of other addictions that live on a phone. I didn't want to give up the useful parts. I still need messages, maps and my bank.

The usual answers didn't fit. Blocking everything is easy to switch off when it gets in the way. Buying a basic phone means losing the apps I need. Then I realised that the home screen is where it all starts. If I built my own, I could decide which apps show up, when they appear and how they open. So that's what I made: a home screen that makes me stop for a moment and choose.

I'm sharing it because I'm surely not the only one. It should be free, private and light enough to run on almost any phone, not just new ones.

## Privacy

| Topic | How Elsewhere handles it |
|---|---|
| **Internet** | No permission. The app can't send anything anywhere. |
| **Your data** | It doesn't ask for contacts, location, notifications, usage history or Accessibility. |
| **What it saves** | Your layout, rules, ideas and a copy of the background photo you chose. It also counts how often you opened distracting apps today. All of it stays on your phone. |
| **Backups** | Its data is left out of cloud backups and transfers to a new phone. |

Like every home screen, it can see which apps you have installed, because it has to show them. You can check the permissions yourself in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml).

## Light on purpose

It should run well on almost any phone, so keeping it light is a goal from the start.

| Download | Memory | Cold start | Background services |
|---|---|---|---|
| About 2 MB | About 70 MB while you use another app | About 0.3 seconds | None |

Measured with version 0.8.3 on an OPPO Find X3 Lite. Battery use and older or cheaper phones haven't been measured yet.

## What it can't do

Elsewhere slows you down. It doesn't lock you out. It only works when you open apps through it, so it can't stop you from:

- opening an app from a notification, a link, recent apps or the Play Store
- staying in an app once it is open
- changing the phone's clock
- switching to another home screen in Android's settings

It works well together with app timers in Android's Digital Wellbeing.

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

4. Open Elsewhere and follow the short setup. It asks which apps distract you, lets you label each one and ends by making Elsewhere your home app.

The build is signed with your own computer's debug key. A build from another computer won't install over it unless you uninstall first, which erases the launcher's settings.

## Using it

| To | Do this |
|---|---|
| Open search | Swipe up or down on the home screen, or tap **Search** |
| Close search | Swipe down from the top of the list |
| Close a group | Tap an empty spot, or go back |
| Add, move or remove an app | Hold its icon |
| Use an app's shortcuts, such as a new event | Hold its icon. Distracting apps have none, so nothing skips the pause |
| Uninstall an app or change its notifications | Hold its icon and tap **App info** |
| Open the settings | Hold an empty part of the home screen |
| See your alarms | Tap the clock |

Swipes that start at the very edge of the screen belong to Android, so start a little further in.

## Development

Written in Kotlin with Jetpack Compose, following MVVM.

| Folder | What is in it |
|---|---|
| `model` | The rules, as plain Kotlin |
| `data` | Storage and access to Android |
| `ui` | The screens |

`LauncherViewModel` connects them.

```bash
./gradlew testDebugUnitTest   # logic only
scripts/test.sh               # everything, needs a running emulator
```

The on-screen tests erase the launcher's settings, so the script never runs them on a real phone.

## How it was made

The idea, the planning and the decisions are mine. Claude Opus 5.6 helped write the code, the tests and this README.

## Licence

Copyright (C) 2026 AlexDTT

Elsewhere is free software under the [GNU General Public License v3.0](LICENSE). You can use, change and share it. If you share a changed version, you have to share its source code under the same licence. It comes without any warranty.
