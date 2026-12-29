package io.github.arunkmr13.chargescreen;

import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@org.robolectric.annotation.Config(sdk = 34, qualifiers = "w412dp-h924dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ChargeScreenTest {
    @Test
    public void picksTheImageForTheLevel() {
        Config c = new Config();
        assertNull(c.pictureFor(0, 50));
        c.put(0, 80, "high");
        c.put(0, 20, "low");
        assertEquals("low", c.pictureFor(0, 5));
        assertEquals("low", c.pictureFor(0, 79));
        assertEquals("high", c.pictureFor(0, 80));
        assertEquals("high", c.pictureFor(0, 100));
        assertNull(c.pictureFor(1, 50));
        c.put(0, 20, "new");
        assertEquals(2, c.pictures.get(0).size());
        assertEquals("new", c.pictureFor(0, 30));
    }

    @Test
    public void choicesSurviveSaving() {
        Config c = new Config();
        c.put(1, 40, "a");
        c.plugIn[0] = "b";
        c.dim = 30;
        c.texts[0][Config.TIME].x = .25f;
        c.texts[1][Config.LEFT].on = false;
        c.texts[0][Config.DATE].color = 0xFF112233;
        Config d = Config.fromJson(c.toJson());
        assertEquals(c.toJson(), d.toJson());
        assertEquals("a", d.pictureFor(1, 90));
        assertFalse(d.texts[1][Config.LEFT].on);
        assertEquals(new Config().toJson(), Config.fromJson("broken").toJson());
    }

    @Test
    public void describesTimeToFull() {
        assertEquals("Full", ScreenView.leftText(true, false, -1));
        assertEquals("", ScreenView.leftText(false, false, 5));
        assertEquals("Charging", ScreenView.leftText(false, true, -1));
        assertEquals("45 min to full", ScreenView.leftText(false, true, 45 * 60000));
        assertEquals("1 h 5 min to full", ScreenView.leftText(false, true, 65 * 60000));
    }

    @Test
    public void shiftNeverShowsTheImageEdge() {
        for (long t = 0; t < 86400000L; t += 7000) {
            float[] s = Renderer.shift(t, 1080, 2424);
            assertTrue(Math.abs(s[0]) <= 1080 * (Renderer.OVERSCAN - 1) / 2);
            assertTrue(Math.abs(s[1]) <= 2424 * (Renderer.OVERSCAN - 1) / 2);
        }
    }

    @Test
    public void readsColourCodes() {
        assertEquals(Integer.valueOf(0xFFFFCC00), SettingsActivity.parseColor(" ffcc00"));
        assertNull(SettingsActivity.parseColor("#12"));
        assertEquals("#FFCC00", SettingsActivity.hex(0xFFFFCC00));
    }

    /** Runs the whole path: pick an image in settings, then see it on the full-screen page. */
    @Test
    public void addsAnImageAndShowsIt() throws Exception {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        snap(a, "settings");
        click(a, "Add a plug-in image or video");
        answer(a, Color.GREEN);
        settle(500);
        Config c = Config.load(a);
        c.live = false;
        assertNotNull(c.plugIn[0]);
        c.put(0, 0, file(a, "red", Color.RED));
        c.put(0, 60, file(a, "blue", Color.BLUE));
        c.save(a);
        assertTrue(new File(Config.folder(a), c.plugIn[0]).exists());

        Intent battery = new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, 30)
            .putExtra(BatteryManager.EXTRA_SCALE, 100).putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING);
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery);
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        assertEquals("plug-in image first", Color.GREEN, corner(p));
        settle(6000);
        assertEquals("then the image for 30%", Color.RED, corner(p));
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery.putExtra(BatteryManager.EXTRA_LEVEL, 60));
        settle(3000);
        assertEquals("then the image for 60%", Color.BLUE, corner(p));
        snap(p, "preview");
    }

    @Test
    public void aBadFileIsRefused() throws Exception {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        click(a, "Add a plug-in image or video");
        Uri uri = Uri.parse("content://test/bad");
        Shadows.shadowOf(a.getContentResolver()).registerInputStream(uri, new ByteArrayInputStream("not an image".getBytes()));
        Shadows.shadowOf(a).receiveResult(Shadows.shadowOf(a).getNextStartedActivityForResult().intent, Activity.RESULT_OK, new Intent().setData(uri));
        settle(500);
        assertNull(Config.load(a).plugIn[0]);
        assertEquals(0, Config.folder(a).list().length);
    }

    @Test
    @org.robolectric.annotation.Config(qualifiers = "w924dp-h412dp-420dpi")
    public void sidewaysUsesItsOwnImages() throws Exception {
        Config c = new Config();
        Activity app = Robolectric.buildActivity(Activity.class).get();
        c.put(0, 0, file(app, "up", Color.RED));
        c.live = false;
        c.put(1, 0, file(app, "side", Color.BLUE));
        c.save(app);
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(3000);
        assertEquals(Color.BLUE, corner(p));
        snap(p, "sideways");
    }

    @Test
    public void timeHasNoAmOrPm() {
        java.util.Date d = new java.util.GregorianCalendar(2026, 11, 29, 18, 5).getTime();
        assertEquals("18:05", ScreenView.timeText(d, true));
        assertEquals("6:05", ScreenView.timeText(d, false));
    }

    @Test
    public void videoFillsTheScreenWithoutStretching() {
        // A 1920 by 1080 video on a 2424 by 1080 screen: the width decides, and the height is cropped.
        float[] s = VideoLayer.scale(2424, 1080, 1920, 1080);
        assertEquals(Renderer.OVERSCAN, s[0], .001f);
        float shownWidth = 2424 * s[0];
        float shownHeight = 1080 * s[1];
        assertEquals(1920f / 1080, shownWidth / shownHeight, .001f);
        assertTrue(shownHeight >= 1080);
    }

    /** A video that can't play must not leave the screen black. */
    @Test
    public void aBrokenVideoFallsBackToThePlaceholder() throws Exception {
        assertTrue(Config.isVideo("a" + Config.VIDEO));
        assertFalse(Config.isVideo("a"));
        assertFalse(Config.isVideo(null));
        Config c = new Config();
        Activity app = Robolectric.buildActivity(Activity.class).get();
        c.put(0, 0, file(app, "bad" + Config.VIDEO, Color.RED));
        c.live = false;
        c.save(app);
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(3000);
        assertNotEquals(Color.BLACK, corner(p));
    }

    @Test
    public void textHidesDuringThePlugInPictureUnlessAsked() throws Exception {
        for (boolean show : new boolean[] {false, true}) {
            Activity app = Robolectric.buildActivity(Activity.class).get();
            Config c = new Config();
            c.plugIn[0] = file(app, "plug", Color.GREEN);
            c.put(0, 0, file(app, "main", Color.RED));
            c.plugInText = show;
            c.live = false;
            c.save(app);
            Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
            Bitmap b = draw(p);
            assertEquals(Color.GREEN, b.getPixel(1, 1));
            assertEquals(show, hasOther(b, Color.GREEN));
            settle(6000);
            b = draw(p);
            assertEquals(Color.RED, b.getPixel(1, 1));
            assertTrue("the text is back", hasOther(b, Color.RED));
        }
    }

    static boolean hasOther(Bitmap b, int color) {
        for (int y = 0; y < b.getHeight(); y += 2) for (int x = 0; x < b.getWidth(); x += 2) if (b.getPixel(x, y) != color) return true;
        return false;
    }

    /** A phone lying flat stays upright, and must still show pictures made for sideways. */
    @Test
    public void sidewaysPicturesAreTurnedWhenUprightHasNone() throws Exception {
        Activity app = Robolectric.buildActivity(Activity.class).get();
        Bitmap wide = Bitmap.createBitmap(242, 108, Bitmap.Config.ARGB_8888);
        wide.eraseColor(Color.BLUE);
        new Canvas(wide).drawRect(0, 0, 121, 108, paint(Color.RED));
        try (FileOutputStream out = new FileOutputStream(new File(Config.folder(app), "wide"))) {
            wide.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        Config c = new Config();
        c.put(1, 0, "wide");
        c.live = false;
        for (Config.Text t : c.texts[1]) t.on = false;
        c.save(app);
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(6000);
        Bitmap b = draw(p);
        assertTrue(b.getHeight() > b.getWidth());
        // The left half of the picture is at the top, and it covers the whole width.
        for (int x : new int[] {1, b.getWidth() - 2}) {
            assertEquals(Color.RED, b.getPixel(x, 1));
            assertEquals(Color.BLUE, b.getPixel(x, b.getHeight() - 2));
        }
        snap(p, "turned");
        c.put(0, 0, file(app, "up", Color.GREEN));
        c.save(app);
        assertEquals("its own picture wins", Color.GREEN, corner(Robolectric.buildActivity(PreviewActivity.class).setup().get()));
    }

    static android.graphics.Paint paint(int color) {
        android.graphics.Paint p = new android.graphics.Paint();
        p.setColor(color);
        return p;
    }

    static Intent battery(int level, int status) {
        return new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, level)
            .putExtra(BatteryManager.EXTRA_SCALE, 100).putExtra(BatteryManager.EXTRA_STATUS, status);
    }

    @Test
    public void liveDisplayRunsFromPluggingInToFull() throws Exception {
        assertTrue("live is the default", new Config().live);
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(2000);
        assertTrue("something is on screen", hasOther(draw(p), Color.BLACK));
        snap(p, "live");
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(100, BatteryManager.BATTERY_STATUS_FULL));
        draw(p);
        snap(p, "live-full");
        settle(70000);
        Bitmap b = draw(p);
        assertEquals("rests on black once full", Color.BLACK, b.getPixel(b.getWidth() / 2, b.getHeight() / 3));
        snap(p, "live-rest");
        p.finish();
    }

    @Test
    @org.robolectric.annotation.Config(qualifiers = "w924dp-h412dp-420dpi")
    public void liveDisplayHasASidewaysLayout() throws Exception {
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(12, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(5000);
        Bitmap b = draw(p);
        assertTrue(b.getWidth() > b.getHeight());
        assertTrue(hasOther(b, Color.BLACK));
        snap(p, "live-sideways");
    }

    @Test
    public void showsTheUsersMarkInTheDisplaysColour() throws Exception {
        SettingsActivity settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        click(settings, "Add a mark");
        answer(settings, Color.RED);
        settle(500);
        Config c = Config.load(settings);
        assertNotNull("saved", c.mark);
        assertTrue("its file is kept", new File(Config.folder(settings), c.mark).exists());
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(3000);
        Bitmap b = draw(p);
        int at = b.getPixel(b.getWidth() / 2, Math.round(b.getHeight() * .85f));
        assertTrue("amber, not the picture's red: " + Integer.toHexString(at), Color.red(at) > 100 && Color.green(at) > 40);
        snap(p, "live-mark");
        click(settings, "Remove");
        assertNull(Config.load(settings).mark);
    }

    @Test
    public void quotesBreakAtSentencesAndCommas() {
        assertEquals(java.util.List.of("One short.", "Two short."), Desk.fit("One short. Two short.", 38));
        assertEquals(java.util.List.of("When it rains for a week or more,", "the ducks are very pleased."),
            Desk.fit("When it rains for a week or more, the ducks are very pleased.", 38));
        for (String l : Desk.fit("a bb ccc dddd eeeee ffffff ggggggg hhhhhhhh iiiiiiiii jjjjjjjjjj", 20)) assertTrue(l, l.length() <= 20);
        assertEquals(1, Desk.fit("Unbreakablewordthatislongerthanthewholerow", 20).size());
        assertTrue(Desk.fit("  ", 20).isEmpty());
    }

    @Test
    public void chargingDetails() {
        assertEquals("18.0 W   4.0 A   31\u00b0C", LiveView.power(4.5f, 4, 31.4f));
        assertEquals("4.45 V   30\u00b0C", LiveView.power(4.45f, 0, 30));
        assertEquals("", LiveView.power(0, 0, 0));
        assertEquals("wired", LiveView.plug(BatteryManager.BATTERY_PLUGGED_USB));
        assertEquals("wireless", LiveView.plug(BatteryManager.BATTERY_PLUGGED_WIRELESS));
        assertEquals("", LiveView.plug(0));
        Config c = new Config();
        c.restAfter = 5;
        assertEquals(5, Config.fromJson(c.toJson()).restAfter);
    }

    @Test
    public void linesTakeTurnsByTheHour() {
        String lines = "one\n\n two \nthree\n";
        assertEquals("one", LiveView.line(lines, 0));
        assertEquals("one", LiveView.line(lines, 3599999));
        assertEquals("two", LiveView.line(lines, 3600000));
        assertEquals("three", LiveView.line(lines, 2 * 3600000));
        assertEquals("one", LiveView.line(lines, 3 * 3600000));
        // The next day starts one place further on.
        assertEquals("two", LiveView.line(lines, 24 * 3600000L));
        assertEquals("", LiveView.line("\n", 5));
        Config c = new Config();
        c.lines = lines;
        c.welcome = "hello";
        c.guests.add("g");
        c = Config.fromJson(c.toJson());
        assertEquals(lines, c.lines);
        assertEquals("hello", c.welcome);
        assertTrue(c.uses("g"));
    }

    @Test
    public void guestsTakeTurns() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        assertNull(new Config().nextGuest(app));
        // The single guest of older versions is kept.
        Config c = Config.fromJson(new Config().toJson().replaceFirst("\\{", "{\"guest\":\"one\","));
        assertEquals(java.util.List.of("one"), c.guests);
        c.guests.add("two");
        c = Config.fromJson(c.toJson());
        assertEquals("one", c.nextGuest(app));
        assertEquals("two", c.nextGuest(app));
        assertEquals("one", c.nextGuest(app));
        c.guests.remove("two");
        assertEquals("one", c.nextGuest(app));
    }

    @Test
    public void guestVisitsAndLeaves() throws Exception {
        Activity app = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        Config c = new Config();
        c.guests.add(file(app, "guest", Color.RED));
        c.welcome = "Hello there, and welcome to the test of a long line.";
        c.lines = "A line that is long enough to need more than one row on the screen.";
        c.save(app);
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        // Drawing takes another second and a half.
        settle(8000);
        Bitmap b = draw(p);
        int x = b.getWidth() / 2;
        int y = Math.round(b.getHeight() * .3f);
        assertTrue("the guest is there", Color.red(b.getPixel(x, y)) > 150 && Color.green(b.getPixel(x, y)) < 60);
        snap(p, "live-guest");
        settle(9000);
        b = draw(p);
        assertTrue("and gone", Color.red(b.getPixel(x, y)) < 100);
        snap(p, "live-lines");
    }

    @Test
    public void lampsStayOnTheScreen() {
        for (int[] s : new int[][] {{1080, 2424}, {2424, 1080}}) {
            float[] at = Desk.lampPlaces(s[0], s[1], 28, 138);
            assertEquals(s[0] / 2f, at[0], 1);
            float least = 999;
            float most = 0;
            int corners = 0;
            for (int i = 0; i < Desk.LAMPS; i++) {
                assertTrue(at[2 * i] > 20 && at[2 * i] < s[0] - 20);
                assertTrue(at[2 * i + 1] > 20 && at[2 * i + 1] < s[1] - 20);
                int next = (i + 1) % Desk.LAMPS;
                float gap = (float) Math.hypot(at[2 * next] - at[2 * i], at[2 * next + 1] - at[2 * i + 1]);
                least = Math.min(least, gap);
                most = Math.max(most, gap);
                // In a corner, every lamp is as far from the edge as on the sides.
                float x = Math.min(at[2 * i], s[0] - at[2 * i]);
                float y = Math.min(at[2 * i + 1], s[1] - at[2 * i + 1]);
                if (x < 138 && y < 138) assertEquals(110, Math.hypot(138 - x, 138 - y), .5);
                if (Math.abs(x - y) < .5) corners++;
            }
            assertTrue("evenly spaced: " + least + " to " + most, most / least < 1.06);
            assertEquals("a lamp in the middle of every corner", 4, corners);
            // Half way round is the bottom middle, so the lamps run clockwise and evenly.
            assertEquals(s[0] / 2f, at[Desk.LAMPS], 2);
            assertTrue(at[Desk.LAMPS + 1] > s[1] * .9f);
            assertTrue(at[2] > at[0]);
        }
    }

    @Test
    public void iceTurnsTheDisplayBlueButNotTheGuest() throws Exception {
        Config c = new Config();
        assertEquals(Config.AMBER, Config.fromJson(c.toJson()).colour);
        c.colour = Config.ICE;
        assertEquals(Config.ICE, Config.fromJson(c.toJson()).colour);
        c.save(RuntimeEnvironment.getApplication());
        Desk desk = new Desk(RuntimeEnvironment.getApplication().getAssets());
        desk.colour(Config.ICE);
        Desk.State s = new Desk.State();
        s.date = "tue 29 dec";
        s.clock = "10:39";
        s.level = 64;
        s.shift = s.file = s.plug = s.left = s.power = s.waiting = s.words = "test";
        for (boolean rest : new boolean[] {false, true}) {
            s.rest = rest;
            Bitmap b = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
            desk.draw(new Canvas(b), 1080, 2400, s);
            assertEquals("no warm colour left", 0, warm(b));
            assertTrue("something is lit", hasOther(b, b.getPixel(1, 1)));
        }
        s.mark = Bitmap.createBitmap(300, 100, Bitmap.Config.ARGB_8888);
        s.mark.eraseColor(0xFFFF8800);
        for (boolean rest : new boolean[] {false, true}) for (boolean own : new boolean[] {false, true}) {
            s.rest = rest;
            s.markOwn = own;
            Bitmap b = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
            desk.draw(new Canvas(b), 1080, 2400, s);
            assertEquals("the mark keeps its colours only when asked", own, warm(b) > 1000);
        }
        c.markOwn = true;
        assertTrue(Config.fromJson(c.toJson()).markOwn);
        s.rest = false;
        s.guest = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888);
        s.guest.eraseColor(0xFFFF8800);
        Bitmap b = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888);
        desk.guest(new Canvas(b), 1080, 2400, s, "welcome", "test", java.util.List.of("hello"), 3000, 9000);
        assertTrue("the guest keeps its colours", warm(b) > 1000);
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(5000);
        draw(p);
        snap(p, "live-ice");
        p.finish();
    }

    static int warm(Bitmap b) {
        int n = 0;
        for (int y = 0; y < b.getHeight(); y += 2) for (int x = 0; x < b.getWidth(); x += 2) {
            int at = b.getPixel(x, y);
            if (Color.red(at) > Color.blue(at) + 8) n++;
        }
        return n;
    }

    @Test
    public void startsOnPluggingInWhenChosenAndAllowed() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication();
        org.robolectric.shadows.ShadowApplication shadow = Shadows.shadowOf(app);
        Config c = new Config();
        assertFalse(c.onPlugIn);
        c.onPlugIn = true;
        assertTrue(Config.fromJson(c.toJson()).onPlugIn);
        app.sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING).putExtra(BatteryManager.EXTRA_PLUGGED, 1));
        PlugIn.start(app);
        assertNull("not chosen", shadow.getNextStartedActivity());
        c.save(app);
        PlugIn.start(app);
        assertNull("not allowed", shadow.getNextStartedActivity());
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true);
        android.media.AudioManager audio = app.getSystemService(android.media.AudioManager.class);
        audio.setMode(android.media.AudioManager.MODE_IN_CALL);
        PlugIn.start(app);
        assertNull("in a call", shadow.getNextStartedActivity());
        audio.setMode(android.media.AudioManager.MODE_NORMAL);
        PlugIn plug = new PlugIn();
        plug.register(app);
        app.sendBroadcast(new Intent(Intent.ACTION_POWER_CONNECTED));
        settle(PlugIn.WAIT + 500);
        assertEquals(PlugInActivity.class.getName(), shadow.getNextStartedActivity().getComponent().getClassName());
        plug.unregister(app);
        org.robolectric.android.controller.ActivityController<PlugInActivity> page = Robolectric.buildActivity(PlugInActivity.class).setup();
        assertTrue(PlugInActivity.showing);
        settle(3000);
        assertTrue("something is on screen", hasOther(draw(page.get()), Color.BLACK));
        PlugIn.start(app);
        assertNull("already showing", shadow.getNextStartedActivity());
        app.sendBroadcast(new Intent(Intent.ACTION_POWER_DISCONNECTED));
        settle(100);
        assertTrue("closes when unplugged", page.get().isFinishing());
        page.pause().stop().destroy();
        assertFalse(PlugInActivity.showing);
        app.sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_DISCHARGING).putExtra(BatteryManager.EXTRA_PLUGGED, 0));
        PlugIn.start(app);
        assertNull("unplugged again", shadow.getNextStartedActivity());
    }

    @Test
    public void mainLampsStandOut() throws Exception {
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(6000);
        Bitmap b = draw(p);
        float in = Math.min(b.getWidth(), b.getHeight()) * .026f;
        float[] at = Desk.lampPlaces(b.getWidth(), b.getHeight(), in, 0);
        int main = lit(b, at[0], at[1]);
        int other = lit(b, at[2], at[3]);
        assertTrue("both are lit", other > 0);
        assertTrue("main " + main + ", other " + other, main > 3 * other);
    }

    static int lit(Bitmap b, float x, float y) {
        int reach = Math.round(Math.min(b.getWidth(), b.getHeight()) * .018f);
        int n = 0;
        for (int i = -reach; i <= reach; i++) for (int j = -reach; j <= reach; j++) {
            int px = Math.round(x) + i;
            int py = Math.round(y) + j;
            if (py >= 0 && Color.red(b.getPixel(px, py)) > 150) n++;
        }
        return n;
    }

    @Test
    public void lampsKeepClearOfTheCamera() {
        android.graphics.Path hole = new android.graphics.Path();
        // The Pixel 10's camera is just below the lamps.
        hole.addCircle(540, 86, 42, android.graphics.Path.Direction.CW);
        android.graphics.Region camera = new android.graphics.Region();
        camera.setPath(hole, new android.graphics.Region(0, 0, 10000, 10000));
        assertFalse(Desk.hits(camera, 540, 28, 11));
        assertTrue(Desk.hits(camera, 540, 40, 11));
        assertFalse(Desk.hits(camera, 700, 60, 11));
        assertNull(LiveView.camera(null));
    }

    @Test
    public void restingCanTurnTheScreenDown() throws Exception {
        Activity app = Robolectric.buildActivity(Activity.class).get();
        Config c = new Config();
        assertFalse(c.restDim);
        c.restDim = true;
        assertTrue(Config.fromJson(c.toJson()).restDim);
        c.save(app);
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(100, BatteryManager.BATTERY_STATUS_FULL));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(5000);
        draw(p);
        assertTrue("bright at first", p.getWindow().getAttributes().screenBrightness < 0);
        settle(70000);
        draw(p);
        settle(100);
        assertEquals(.01f, p.getWindow().getAttributes().screenBrightness, .001f);
    }

    @Test
    @org.robolectric.annotation.Config(sdk = 33, qualifiers = "w432dp-h960dp-400dpi")
    public void runsOnAndroid13() throws Exception {
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(5000);
        assertTrue(hasOther(draw(p), Color.BLACK));
        snap(p, "live-android-13");
        android.graphics.drawable.Drawable icon = p.getDrawable(R.mipmap.icon);
        assertTrue("an adaptive icon", icon instanceof android.graphics.drawable.AdaptiveIconDrawable);
        Bitmap b = Bitmap.createBitmap(432, 432, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, 432, 432);
        icon.draw(new Canvas(b));
        String dir = System.getenv("SNAPS");
        if (dir != null) try (FileOutputStream out = new FileOutputStream(new File(dir, "icon.png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void memosFitTheirBox() {
        assertEquals(java.util.List.of("Sam", "Dinner at eight?"), Desk.memo("Sam", "Dinner at eight?"));
        assertEquals(java.util.List.of("You have a new memo."), Desk.memo("", ""));
        assertEquals(java.util.List.of("Are we still on for", "dinner at eight? I", "can bring the pie."),
            Desk.memo("", "Are we still on for dinner at eight? I can bring the pie."));
        java.util.List<String> rows = Desk.memo("Sam", "word ".repeat(80) + "x".repeat(90));
        assertEquals(5, rows.size());
        assertTrue(rows.get(4).endsWith("\u2026"));
        for (String r : Desk.memo("t".repeat(60), "\ud83d\ude00".repeat(70))) {
            assertTrue(r, r.length() <= 28);
            assertFalse(Character.isLowSurrogate(r.charAt(0)));
        }
        assertEquals("", LiveView.waitingText(0));
        assertEquals("1 memo waiting", LiveView.waitingText(1));
        assertEquals("3 memos waiting", LiveView.waitingText(3));
    }

    @Test
    public void memosKeepPrivateThingsPrivate() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        android.app.Notification n = new android.app.Notification.Builder(app, "c").setContentTitle("Sam").setContentText("Two\n lines").build();
        assertEquals("Two lines", MemoService.memo("Chat", n, true).text);
        assertEquals("", MemoService.memo("Chat", n, false).title);
        assertEquals("", MemoService.memo("Chat", n, false).text);
        assertTrue(MemoService.news(n));
        n.visibility = android.app.Notification.VISIBILITY_SECRET;
        assertFalse(MemoService.news(n));
        n.visibility = android.app.Notification.VISIBILITY_PRIVATE;
        n.flags = android.app.Notification.FLAG_ONGOING_EVENT;
        assertFalse(MemoService.news(n));
        Config c = new Config();
        assertTrue(c.memos && c.memoText);
        c.memoText = false;
        assertFalse(Config.fromJson(c.toJson()).memoText);
    }

    /** A notification waits for the welcome to end, then shows and leaves. */
    @Test
    public void aGuestBringsNotifications() throws Exception {
        Activity app = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        snap(app, "settings-live");
        Config c = new Config();
        c.guests.add(file(app, "guest", Color.RED));
        c.save(app);
        RuntimeEnvironment.getApplication().sendStickyBroadcast(battery(64, BatteryManager.BATTERY_STATUS_CHARGING));
        Activity p = Robolectric.buildActivity(PreviewActivity.class).setup().get();
        settle(14000);
        Bitmap b = draw(p);
        int x = b.getWidth() / 2;
        int y = Math.round(b.getHeight() * .3f);
        assertTrue("the first visit is over", Color.red(b.getPixel(x, y)) < 100);
        LiveView live = (LiveView) ((ViewGroup) p.findViewById(android.R.id.content)).getChildAt(0);
        live.waiting(2);
        live.memo(new MemoService.Memo("Messages", "Sam", "Are we still on for dinner at eight? I can bring the pie."));
        settle(3000);
        snap(p, "live-memo");
        b = draw(p);
        int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        assertEquals("shown by day only", !LiveView.night(hour), Color.red(b.getPixel(x, y)) > 150);
        settle(9000);
        b = draw(p);
        assertTrue("and gone", Color.red(b.getPixel(x, y)) < 100);
        snap(p, "live-waiting");
    }

    @Test
    public void liveWordsAndCount() {
        assertEquals("1 h 05 to full", LiveView.left(false, true, 65 * 60000));
        assertEquals("41 min to full", LiveView.left(false, true, 41 * 60000));
        assertEquals("recharging", LiveView.left(false, true, -1));
        assertEquals("recharged", LiveView.left(true, false, -1));
        assertEquals("file 363-26", LiveView.file(new java.util.GregorianCalendar(2026, 11, 29)));
        assertEquals("skeleton crew", LiveView.shift(23));
        assertEquals("lunch (unapproved)", LiveView.shift(13));
        assertEquals(0, LiveView.counted(64, -5), .01f);
        assertEquals(64, LiveView.counted(64, LiveView.COUNT), 0);
    }

    // ---- helpers ----

    static void settle(long millis) throws Exception {
        for (int i = 0; i < 20; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis / 20));
            Thread.sleep(15);
        }
    }

    static byte[] png(int color) {
        Bitmap b = Bitmap.createBitmap(108, 242, Bitmap.Config.ARGB_8888);
        b.eraseColor(color);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    static String file(Activity a, String name, int color) throws Exception {
        try (FileOutputStream out = new FileOutputStream(new File(Config.folder(a), name))) {
            out.write(png(color));
        }
        return name;
    }

    static void answer(SettingsActivity a, int color) {
        Uri uri = Uri.parse("content://test/" + color);
        Shadows.shadowOf(a.getContentResolver()).registerInputStream(uri, new ByteArrayInputStream(png(color)));
        Shadows.shadowOf(a).receiveResult(Shadows.shadowOf(a).getNextStartedActivityForResult().intent, Activity.RESULT_OK, new Intent().setData(uri));
    }

    static void click(Activity a, String text) {
        assertTrue(text, click(a.getWindow().getDecorView(), text));
    }

    static boolean click(View v, String text) {
        if (v instanceof Button && text.contentEquals(((TextView) v).getText())) return v.performClick();
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) if (click(((ViewGroup) v).getChildAt(i), text)) return true;
        }
        return false;
    }

    static Bitmap draw(Activity a) throws Exception {
        settle(1500);
        View v = a.findViewById(android.R.id.content);
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    static int corner(Activity a) throws Exception {
        return draw(a).getPixel(1, 1);
    }

    /** Saves a picture to look at, when SNAPS names a folder. */
    static void snap(Activity a, String name) throws Exception {
        String dir = System.getenv("SNAPS");
        if (dir == null) return;
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            draw(a).compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
