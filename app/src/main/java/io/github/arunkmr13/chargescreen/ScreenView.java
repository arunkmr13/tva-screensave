package io.github.arunkmr13.chargescreen;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.widget.FrameLayout;
import java.io.File;
import java.io.IOException;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The screen saver picture. The screen saver, the full-screen preview and the settings page all use it. */
class ScreenView extends FrameLayout {
    static final long PLUG_IN_MILLIS = 4000;
    private static final long FADE_MILLIS = 900;

    Config config;
    final Renderer renderer = new Renderer();
    /** In the settings page: the orientation and battery level to pretend, or -1 for the real ones. */
    int fakeSide = -1;
    int fakeLevel = -1;

    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private int level = 50;
    private boolean charging;
    private boolean full;
    private Bitmap now;
    private Bitmap before;
    private String wanted;
    private long fadeStart;
    private long plugInUntil;
    private boolean showingPlugIn;
    private final VideoLayer video;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) readBattery(intent);
            if (Intent.ACTION_POWER_CONNECTED.equals(intent.getAction())) showPlugIn();
            refresh();
        }
    };

    /** Moves the picture along. A frame every two seconds is plenty for a drift of a few pixels a minute. */
    private final Runnable drift = new Runnable() {
        @Override
        public void run() {
            refresh();
            postDelayed(this, 2000);
        }
    };

    ScreenView(Context context, Config config) {
        super(context);
        this.config = config;
        video = new VideoLayer(this);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        Intent battery = getContext().registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        if (battery != null) readBattery(battery);
        post(drift);
    }

    @Override
    protected void onDetachedFromWindow() {
        getContext().unregisterReceiver(receiver);
        removeCallbacks(drift);
        loader.shutdown();
        video.stop();
        super.onDetachedFromWindow();
    }

    /** Shows the plug-in image, if there is one, for a few seconds. */
    void showPlugIn() {
        plugInUntil = SystemClock.uptimeMillis() + PLUG_IN_MILLIS;
        postDelayed(this::refresh, PLUG_IN_MILLIS + 50);
        refresh();
    }

    /** A plug-in video plays through once, so the wait depends on its length. */
    void plugInLasts(long millis) {
        plugInUntil = SystemClock.uptimeMillis() + millis;
        postDelayed(this::refresh, millis + 50);
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        video.pause(visibility != VISIBLE);
    }

    void refresh() {
        choosePicture();
        invalidate();
    }

    private void readBattery(Intent i) {
        int scale = Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        level = Math.round(100f * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 50) / scale);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        full = status == BatteryManager.BATTERY_STATUS_FULL;
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING;
    }

    int side() {
        if (fakeSide >= 0) return fakeSide;
        return getWidth() > getHeight() ? Config.SIDEWAYS : Config.UPRIGHT;
    }

    int level() {
        return fakeLevel >= 0 ? fakeLevel : level;
    }

    String[] words() {
        Date d = new Date();
        String time = timeText(d, DateFormat.is24HourFormat(getContext()));
        String date = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEdMMM"), d).toString();
        long left = -1;
        if (fakeLevel >= 0) {
            left = (100 - fakeLevel) * 72000L;
        } else if (charging) {
            left = getContext().getSystemService(BatteryManager.class).computeChargeTimeRemaining();
        }
        boolean done = fakeLevel >= 0 ? fakeLevel >= 100 : full;
        return new String[] {time, date, level() + "%", leftText(done, charging || fakeLevel >= 0, left)};
    }

    /** The time without AM or PM, which would make it too wide for the screen. */
    static String timeText(Date d, boolean h24) {
        return DateFormat.format(h24 ? "HH:mm" : "h:mm", d).toString();
    }

    /** Android returns -1 until it has watched the battery for a while, so there may be no estimate yet. */
    static String leftText(boolean full, boolean charging, long millis) {
        if (full) return "Full";
        if (!charging) return "";
        if (millis <= 0) return "Charging";
        long minutes = Math.max(1, Math.round(millis / 60000.0));
        return minutes < 60 ? minutes + " min to full" : (minutes / 60) + " h " + (minutes % 60) + " min to full";
    }

    private void choosePicture() {
        if (getWidth() == 0 || loader.isShutdown()) return;
        int side = side();
        String file = config.pictureFor(side, level());
        boolean plugIn = SystemClock.uptimeMillis() < plugInUntil && config.plugIn[side] != null;
        if (plugIn) file = config.plugIn[side];
        showingPlugIn = plugIn;
        if (Objects.equals(file, wanted)) return;
        wanted = file;
        if (Config.isVideo(file)) {
            video.play(new File(Config.folder(getContext()), file), plugIn);
            return;
        }
        final String name = file;
        final int max = Math.round(Math.max(getWidth(), getHeight()) * Renderer.OVERSCAN);
        loader.execute(() -> {
            Bitmap b = name == null ? null : read(new File(Config.folder(getContext()), name), max);
            post(() -> {
                if (!Objects.equals(name, wanted)) return;
                before = now;
                now = b;
                fadeStart = SystemClock.uptimeMillis();
                video.fadeOut();
                invalidate();
            });
        });
    }

    /** Reads an image, no larger than the screen needs. Returns null if it can't be read. */
    static Bitmap read(File file, int max) {
        try {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(file), (decoder, info, source) -> {
                int w = info.getSize().getWidth();
                int h = info.getSize().getHeight();
                // The image covers the screen, so its short side may be the one that has to fit.
                float s = Math.min(1f, (float) max / Math.min(w, h));
                if (s < 1) decoder.setTargetSize(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
            });
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        video.fit(w, h);
        refresh();
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        int w = getWidth();
        int h = getHeight();
        c.drawColor(Color.BLACK);
        c.save();
        if (fakeSide < 0) {
            float[] s = Renderer.shift(System.currentTimeMillis(), w, h);
            c.translate(s[0], s[1]);
        }
        float fade = Math.min(1f, (SystemClock.uptimeMillis() - fadeStart) / (float) FADE_MILLIS);
        if (fade < 1 && before != null && now != null) renderer.picture(c, w, h, before, 255);
        if (now == null && !video.active()) renderer.placeholder(c, w, h, level());
        else if (now != null) renderer.picture(c, w, h, now, before == null ? 255 : Math.round(255 * fade));
        super.dispatchDraw(c);
        if (!showingPlugIn || config.plugInText) renderer.words(c, w, h, config.texts[side()], words());
        c.restore();
        renderer.dim(c, config.dim);
        if (fade < 1) postInvalidateOnAnimation();
        else before = null;
    }
}
