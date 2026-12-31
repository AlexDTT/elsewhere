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
  <img src="docs/screenshots/home.png" width="32%" alt="Home screen with a large clock, a calendar widget, four apps and a dock">
  <img src="docs/screenshots/search.png" width="32%" alt="Search screen with a clock widget among groups such as Travel and Tools">
  <img src="docs/screenshots/wait.png" width="32%" alt="Ten second pause before Chrome opens, with the text Opened 3 times today">
</p>

> [!NOTE]
> **Early version.** It works day to day, but it has only been used on one phone, an OPPO with Android 13. The text is in English and European Portuguese.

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
    <td valign="top"><strong>A calm home screen</strong><br>A clock, up to 16 apps and a dock with four more. Your own photo sits behind them, with nothing that asks for your attention.</td>
    <td valign="top"><strong>Search in groups</strong><br>Swipe up to find your other apps, sorted into groups like Travel, Money and Work. Or type part of a name and press Enter.</td>
  </tr>
  <tr>
    <td valign="top"><strong>Widgets that don't distract</strong><br>Put them on the home screen or in search. Only always available apps can have one, so nothing gets around the pause.</td>
    <td valign="top"><strong>Yours to arrange</strong><br>Move the clock, apps, widgets and search groups. Resize widgets and groups. Rename the groups, or hide all the names.</td>
  </tr>
  <tr>
    <td valign="top"><strong>Your setup in a file</strong><br>Save your rules, home screen, search groups and ideas, for example for a new phone. Restoring them later follows the same rules as any looser change.</td>
    <td valign="top"><strong>Made with screen readers in mind</strong><br>Icons can also be moved without dragging. Each new screen and the end of the pause are announced. It still needs testing with a real screen reader.</td>
  </tr>
  <tr>
    <td valign="top"><strong>A setup that does the sorting</strong><br>It suggests well-known distracting apps and sets aside the ones that surely help, such as banks and maps. You only decide about the rest.</td>
    <td valign="top"><strong>Work apps too</strong><br>Apps from a work profile show with Android's own mark. They follow the same rules as your own.</td>
  </tr>
</table>

<details>
<summary><strong>How each kind of app is treated</strong></summary>

| Group | What happens | Starts with |
|---|---|---|
| Always available | Opens at once | Everything not listed below |
| Short wait | 10-second pause, never hidden | Nothing, you choose |
| Distracting | 10-second pause, hidden at night | Social, video, dating, shopping, news and betting apps it knows, unless you unselect them in the setup |
| Scrolling | 10-second pause, only during scrolling time. With scrolling time off, the same as distracting | Nothing, you choose |
| Browser | 10-second pause, hidden at night, kept off the home screen | Browsers |

You can move any app to another group in the settings, except Phone and Settings. Those always work. A stricter change can be undone for 10 minutes.

</details>

### Make it yours

<table>
  <tr>
    <td width="33%"><img src="docs/screenshots/move.png" alt="An app being dragged, with a shadow at the end of the row where it will land"></td>
    <td width="33%"><img src="docs/screenshots/clock.png" alt="Customise clock screen with a preview and choices for size, colour, font and date"></td>
    <td width="33%"><img src="docs/screenshots/minimal.png" alt="Home screen without app names or widgets, with a sand-coloured clock at the bottom left"></td>
  </tr>
  <tr>
    <td valign="top"><strong>Drag things into place.</strong> A shadow shows where they will land and the rest makes room.</td>
    <td valign="top"><strong>Style the clock.</strong> Choose its size, colour and font with a preview over your own background.</td>
    <td valign="top"><strong>Keep it as empty as you like.</strong> Hide the date and the app names. Put the clock in any of nine places.</td>
  </tr>
</table>

## Why I built this

I kept opening apps out of boredom. I would unlock my phone, tap an icon without thinking and lose far more time than I meant to.

I wanted a phone that helps with that: less doomscrolling, less social media, less browsing late at night and less of other addictions that live on a phone. I didn't want to give up the useful parts. I still need messages, maps and my bank.

The usual answers didn't fit. Blocking everything is easy to switch off when it gets in the way. Buying a basic phone means losing the apps I need. Then I realised that the home screen is where it all starts. If I built my own, I could decide which apps show up, when they appear and how they open. So that's what I made: a home screen that makes me stop for a moment and choose.

I'm sharing it because I'm surely not the only one. It should be free, private and light enough to run on almost any phone, not just new ones.

## Privacy

| Topic | How Elsewhere handles it |
|---|---|
| **Internet** | No permission. The app can't send anything anywhere. |
| **Other permissions** | Three small ones. `REQUEST_DELETE_PACKAGES` lets it ask Android to uninstall an app. Android always asks you first. `EXPAND_STATUS_BAR` opens the notifications when you swipe down. It can't read them. `BIND_APPWIDGET` shows widgets. Android asks you first and warns that Elsewhere can access what a widget shows. Elsewhere only displays it. |
| **Widgets** | Each one is run by its own app, as on any home screen. That app may use the internet, but Elsewhere still can't. |
| **Your data** | It doesn't ask for contacts, location, notifications, usage history or Accessibility. |
| **What it saves** | Your layout and clock style, rules, search groups, ideas and a copy of the background photo you chose. It also counts how often you opened distracting apps today. All of it stays on your phone. |
| **Backups** | Its data is left out of cloud backups and transfers to a new phone. You can save your setup to a file yourself, wherever you want it. |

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

You need Android 11 or newer.

1. On your phone, download `elsewhere-0.19.0.apk` from the [latest release](https://github.com/AlexDTT/elsewhere/releases/latest).
2. Open the file. Android may ask you to allow your browser to install apps. You can turn that off again afterwards.
3. Open Elsewhere and follow the short setup. It asks which apps distract you, lets you label each one and ends by making Elsewhere your home app.

Elsewhere has no internet permission, so it can't update itself. New versions appear on the same page and install over the old one without losing your settings.

To go back, choose your old home screen in Android's settings and uninstall Elsewhere.

### Build it yourself

You need JDK 17 or newer and the Android SDK with platform 36. Turn on USB debugging, connect your phone and run:

```bash
./gradlew assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Your build is signed with your computer's debug key, unless you make your own key with `scripts/create-key.sh`. It won't install over the downloaded version, or the other way around, so you would have to uninstall first. That erases the launcher's settings, so save your setup to a file before you do.

## Using it

| To | Do this |
|---|---|
| Open search | Swipe up on the home screen, or tap **Search** |
| Open the notifications | Swipe down on the home screen |
| Close search | Swipe down from the top of the list |
| Close a group | Tap an empty spot, or go back |
| Add or remove an app | Hold its icon |
| Move an app | Hold its icon, then drag it. It can go into the dock too |
| Move the clock | Hold it, then drag it to the top, middle or bottom, on either side or in the centre |
| Change how the clock looks | Hold it and tap **Customise clock** |
| Hide the app names | In the settings, under **Home screen** |
| Add a widget | Hold an empty part of the home screen and tap **Add widget**. For search, tap it below the groups. Only always available apps have them, so nothing skips the pause |
| Change, move or remove a widget | Hold it. On the home screen, drag it to move it. In search, tap **Move earlier** or **Move later** |
| Use an app's shortcuts, such as a new event | Hold its icon. Distracting apps have none, so nothing skips the pause |
| Move an app to another search group | Hold its icon in search and tap **Move to group** |
| Open the best match | Type part of its name and press Enter |
| Move a search group | Hold its name and tap **Move earlier** or **Move later** |
| Change the size of a search group | Hold its name and tap **Size** |
| Rename a search group | Hold its name and tap **Rename**. Leave the name empty to get the original back |
| Open search with the keyboard ready | Turn it on under **Search** in the settings |
| Uninstall an app | Hold its icon and tap **Uninstall**. Apps that came with the phone don't have this |
| Change an app's notifications | Hold its icon and tap **App info** |
| Open the settings | Hold an empty part of the home screen and tap **Launcher settings** |
| Use the same photo as phone wallpaper | In the settings, under **Background** |
| Save or restore your setup | In the settings, under **Your setup** |
| Report a problem | In the settings, under **About** |
| Change the launcher's language | In Android's settings, under languages for each app. It follows your phone by default, in English or Portuguese. This needs Android 13 or newer |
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
