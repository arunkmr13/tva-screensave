# Working on tva-screensave

## Change the display
Useful places in `app/src/main/java/io/github/arunkmr13/chargescreen/`:

- `Desk.java`: `AMBER` and `ICE` for colours, `UPRIGHT` and `SIDEWAYS` for the layouts, `LAMPS` for the ring
- `LiveView.java`: the times at the top for each moment, `shift` for the schedule and `night` for the night hours

## Change the thinner font
```
pip install fonttools shapely
python3 tools/make_light_font.py path/to/vt323.ttf
```

## Test
```
./gradlew :app:testDebugUnitTest
```

Set `SNAPS` to a folder to save pictures of each screen. GitHub runs the same tests on every push, and keeps the pictures with the build.

## Release a change
1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`
2. Add the change to `CHANGELOG.md`, and update the version in `README.md`
3. Test on a phone: both ways up, plugging in, 100% and rest mode

## Keep out of the repository
- Pictures, marks and quotes that belong to someone else
- Signing keys
