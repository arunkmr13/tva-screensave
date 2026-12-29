# Architecture

## Approach
- An Android screen saver (`DreamService`) in plain Java, with no libraries
- The live display is drawn on a `Canvas`. Places are shares of the screen's width and height, and sizes are shares of its short side
- Android 13 or later

## Project layout
```
app/src/main/java/io/github/arunkmr13/chargescreen/
  ChargeDream.java        the screen saver
  LiveView.java           reads the clock and battery, and times each moment
  Desk.java               draws the live display: layouts, colours, lamps, reels, stamps
  MemoService.java        hands over new notifications, only if allowed
  PlugIn.java             opens the charging screen on plugging in, if chosen
  PlugInActivity.java     the charging screen over the lock screen, opened by PlugIn
  Config.java             everything the user has chosen
  SettingsActivity.java   the settings page
  PreviewActivity.java    the screen saver, full screen, from the settings page
  ScreenView.java, Renderer.java, VideoLayer.java, TurningFrame.java, EditorView.java
                          the user's own pictures and videos
app/src/main/assets/      the outline digits and the thinner cut of VT323
app/src/test/             tests that run without a phone
docs/                     notes, and pictures for the README
tools/make_light_font.py  makes the thinner font
```

## Live display, from plugging in
1. Wake-up flicker, while the battery level counts up
2. "APPROVED" stamp
3. A guest with the welcome for 9 seconds, if the user has added any
4. The charging screen, with "HOUR FILED" on the hour and notifications for 8 seconds each
5. "RETURN TO DUTY" at 100%, then rest mode after a minute

At night, from 11 pm to 6 am, rest mode starts after a minute.

## Protecting the screen
- The picture drifts slowly, and the ring of lamps widens and narrows by a few pixels
- Rest mode draws only outlines and a few lamps on black
- On LCD screens, rest mode can also turn the backlight down

## Lamps
- 96 lamps at one distance from the edge, following the radius of the screen's corners
- Eight larger ones sit in the middle of each side and corner
- A lamp that would touch the camera is left out

## Privacy
- No internet permission
- Notifications are kept in memory only while they wait to be shown. Those marked secret, silent or held back by Do Not Disturb are skipped
