<div align="center">

<img src="docs/images/hero.webp" alt="Night Desk on three phones: charging in ice blue, charging in amber, and in rest mode">

# <img src="docs/images/icon.png" width="44" align="top" alt=""> tva-screensave

**Night Desk: a retro-terminal charging screen for Android, for phones on the night shift.**

[![Build](https://github.com/arunkmr13/tva-screensave/actions/workflows/build.yml/badge.svg)](https://github.com/arunkmr13/tva-screensave/actions/workflows/build.yml)
![Android 13+](https://img.shields.io/badge/Android-13%2B-3DDC84?logo=android&logoColor=white)
![Java, no libraries](https://img.shields.io/badge/Java-no%20libraries-a8621f)
![Version 0.14.0](https://img.shields.io/badge/version-0.14.0-ffb454)

[Screenshots](#screenshots) · [Features](#features) · [Build and install](#build-and-install) · [Make it yours](#make-it-yours) · [Design notes](docs/architecture.md) · [Changelog](CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [Credits](CREDITS.md)

</div>

> **Version 0.14.0.** Runs on a Pixel 10 and a Motorola G32.

## Screenshots

<div align="center"><img src="docs/images/screens.webp" alt="Four screens: charging, the approved stamp in ice blue, the return to duty stamp at 100%, and rest mode"></div>

<div align="center"><img src="docs/images/more.webp" alt="The hour filed stamp, the low battery alert, and the sideways layout"></div>

The picture at the top and the first row are screenshots from the two phones, placed in drawn frames and cropped above the owner's own lines and mark. The second row is drawn from the design demo with sample values, so small details may differ on a phone.

## Features

| | |
|---|---|
| **Tape reels** | Tape winds from one reel to the other as the battery fills |
| **Edge lamps** | 96 lamps round the screen show the charge. They follow its corners and keep clear of the camera |
| **Charging details** | Battery level, time to full, power, current and temperature |
| **Shift schedule** | The status changes through the day, from "clocking in" to "skeleton crew" |
| **File number** | A new one each day, made from the day of the year |
| **Stamps** | "APPROVED" when you plug in, "HOUR FILED" on the hour and "RETURN TO DUTY" at 100% |
| **Wake-up flicker** | The picture snaps open and rolls into place |
| **Notifications** | Optional. Each new one shows for 8 seconds, and a line counts the ones waiting |
| **Rest mode** | Outlined numbers on black at night, and a minute after the battery is full |
| **Low battery alert** | Everything turns red at 15% or below |
| **Both ways up** | Its own layout for upright and sideways |
| **Two colours** | Amber, or ice blue |

## Build and install

You need Android Studio, and a phone with Android 13 or later connected with USB or Wi-Fi debugging.

```bash
git clone https://github.com/arunkmr13/tva-screensave.git
cd tva-screensave
./gradlew :app:installDebug
```

If more than one device is connected, set `ANDROID_SERIAL` to the phone first. Then, on the phone:

1. Open **Night Desk**, tap **Open Android's screen saver settings** and choose **Night Desk**.
2. Set **When to show** to **While charging**.

Android only updates an app that was signed with the same key, so install updates from the same computer.

## Make it yours

Everything here is optional, and set in the app. No artwork, mark or lines are included.

| Setting | What it does |
|---|---|
| **Ice blue instead of amber** | Changes everything except your guest pictures, which keep their own colours |
| **Mark** | A PNG with a clear background, shown at the bottom in the colour of the display, or in its own colours |
| **Lines** | Short texts that take turns by the hour |
| **Guests** | Pictures that take turns to visit for 9 seconds with a welcome, and bring your notifications |
| **Start as soon as I plug in** | Android itself waits until the screen times out. This needs notification access and permission to display over other apps |
| **Rest by day after** | Brings on rest mode during the day too |
| **Turn the screen down while resting** | For LCD screens, which glow even where the picture is black |
| **Use my own pictures** | Shows your images or videos in place of the charging screen. See [the guide](docs/own-pictures.md) |

## Privacy

- The app has no internet permission.
- It asks to display over other apps only for opening by itself when you plug in.
- It reads notifications only if you allow it, and never saves them. Silent ones and those held back by Do Not Disturb are left out.
- While the phone is locked, private messages follow your lock screen's setting.

## Good to know

- Android works out the time to full, and may need a few minutes on the charger first.
- The power shown is what goes into the battery, which is less than the charger gives.
- The picture drifts slightly to protect the screen.
- A touch closes the screen saver.
- If you turn the screen off with the power button, Android doesn't start the screen saver.

## Project files

| Path | What it holds |
|---|---|
| `app/src/main/` | The screen saver and its settings page |
| `app/src/test/` | Tests that run without a phone |
| `tools/make_light_font.py` | Makes the thinner cut of the font |
| `docs/architecture.md` | How the app is put together |
| `docs/own-pictures.md` | Sizes and formats for your own images and videos |

## Credits

The font, tools and artists are listed in [CREDITS.md](CREDITS.md). This is a personal fan project, not affiliated with or endorsed by Marvel or Disney.
