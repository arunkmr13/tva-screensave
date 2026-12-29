<img src="docs/icon.png" width="112" alt="Night Desk icon: a dark cassette on amber">

# Night Desk for the phone

An Android screen saver for charging, in the style of a night-shift terminal. It has its own layout for upright and sideways, and goes with a watch face of the same name.

<img src="docs/preview.png" width="280" alt="The time in a box above two tape reels, with a ring of small lamps round the edge">

- **Plugging in:** a flickering wake-up, then the level counts up and an "approved" stamp lands
- **Charging:** the clock, battery level, charging power, current and temperature, tape winding from one reel to the other, and 96 small lamps round the edge as the gauge
- **On the hour:** the wake-up and the "hour filed" stamp
- **Full:** "return to duty", then only outlined numbers and a few dim lamps after a minute
- **At night, 11 pm to 6 am:** the same dim view, a minute after plugging in
- **At 15% or below:** everything turns red

The clock sits in a box, with the day's file number. You can add your own mark at the bottom: choose a PNG with a clear background, and it takes the colour of the display. No mark is included.

The display is amber. **Ice blue instead of amber** in the app's settings changes everything except the guest pictures, which keep their own colours.

Two more things are yours to add in the app: lines that take turns by the hour, and guests, which are pictures that take turns to visit for 9 seconds with a welcome when the screen saver starts.

New notifications show for 8 seconds too, brought by a guest if you have added any, and the line under the date counts the ones waiting. Android asks you to allow this first: tap **Allow notification access** in the app. The app has no internet permission and saves nothing. Silent notifications and those held back by Do Not Disturb are left out, and at night only the count shows. While the phone is locked, private messages follow your lock screen's setting.

The dim view can also come on by day: set **Rest by day after** in the app. The power shown is what goes into the battery, which is less than the charger gives. On a phone with an LCD screen, also turn on **Turn the screen down while resting**, because LCDs glow even where the picture is black.

You can also show your own images or videos instead. No artwork for that is included.

## Install
You need Android 13 or later, and a phone connected with USB or Wi-Fi debugging.

```
./gradlew :app:installDebug
```

If more than one device is connected, set `ANDROID_SERIAL` to the phone first. Android only updates an app that was signed with the same key, so install updates from the same computer.

1. Open **Night Desk** and tap **Open Android's screen saver settings** and choose **Night Desk**.
2. Set **When to show** to **While charging**.

## Your own images and videos

Turn on **Use my own pictures**, add them, and drag the text into place.

| | Size in pixels |
|---|---|
| Upright | 1080 × 2424 |
| Sideways | 2424 × 1080 |

- Images: PNG, JPEG or WebP. Animated files show as a still picture.
- Videos: MP4 (H.264), 30 frames a second. They loop without sound. 10 to 30 seconds is plenty, and it looks smoothest when the last frame matches the first.
- Other sizes work, and are cropped to fill the screen.
- If you add pictures for only one way up, they are turned to fill the screen the other way too. Android keeps a phone that lies flat upright, so sideways pictures still show there.
- Each image has a starting battery level. It stays up until the next image's level is reached.
- Leave out any clock or battery numbers, since the app draws those.
- Keep important details about 40 pixels away from the edges, because the picture drifts slightly to protect the screen.
- An optional plug-in picture shows when the screen saver starts, or when you plug in while it is showing. An image stays for 4 seconds, and a video plays once, up to 15 seconds. The live text is hidden meanwhile, unless you turn on **Show the text over it**.
- Video uses more power than a still image, so the phone may charge a little slower and get warmer.

## Good to know
- Android works out the time to full, and may need a few minutes on the charger first. Until then it says "Charging".
- A touch closes the screen saver.

## Credits

See [CREDITS.md](CREDITS.md) for the font, the tools, and the artists whose pictures are used on the owner's phone.
