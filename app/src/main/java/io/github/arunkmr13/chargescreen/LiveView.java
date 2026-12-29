package io.github.arunkmr13.chargescreen;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.BatteryManager;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** The live display: it reads the clock and battery, times the moments, and has Desk draw them. */
final class LiveView extends View implements MemoService.Watcher {
    /** After plugging in: when the level starts to count up, how long that takes, and when the stamp shows. */
    static final long COUNT_AT = 700;
    static final long COUNT = 1500;
    static final long APPROVED_AT = 2300;
    static final long APPROVED = 1700;
    /** When the user's guest visits, and for how long. */
    static final long GUEST_AT = 4300;
    static final long GUEST = 9000;
    /** How long a notification shows, and less when more are waiting their turn. */
    static final long MEMO = 8000;
    static final long MEMO_BUSY = 5000;
    private static final int MEMOS = 3;
    static final long DUTY = 8000;
    /** The stamp follows the wake-up on the hour. */
    static final long HOUR_AT = 1000;
    static final long HOUR = 12000;
    static final long REST_AFTER = 60000;
    static final int LOW = 15;

    private final Config config;
    private final Desk desk;
    private final Desk.State state = new Desk.State();
    /** In the settings page: the battery level to pretend, or -1 for the real one and full motion. */
    int fakeLevel = -1;
    int fakeSide = Config.UPRIGHT;

    private int level = 50;
    private boolean charging;
    private boolean full;
    private int plugged;
    private float volts;
    private float degrees;
    /** Amps into the battery, or 0 when the phone doesn't say. Read every two seconds. */
    private float amps;
    private long ampsAt;
    /** On the uptime clock: when the plug-in moment began, and when the battery was seen to be full. */
    private long startedAt;
    private long fullAt;
    /** Notifications that haven't been shown yet, the one on show, and how many are waiting on the phone. */
    private final ArrayDeque<MemoService.Memo> memos = new ArrayDeque<>();
    private MemoService.Memo memo;
    private List<String> memoRows = List.of();
    private List<String> welcomeRows = List.of();
    private long memoAt;
    private long memoFor;
    private int waiting;
    /** The window to turn down while resting, or null, and whether it is turned down now. */
    Window window;
    private boolean dimmed;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())) readBattery(intent);
            if (Intent.ACTION_POWER_CONNECTED.equals(intent.getAction())) begin();
            invalidate();
        }
    };

    LiveView(Context context, Config config) {
        super(context);
        this.config = config;
        desk = new Desk(context.getAssets());
        loadPictures();
    }

    /** Reads the user's mark again after it was chosen or removed. */
    void loadPictures() {
        state.mark = read(config.mark);
        invalidate();
    }

    private Bitmap read(String name) {
        return name == null ? null : ScreenView.read(new File(Config.folder(getContext()), name), 1024);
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
        if (config.memos && fakeLevel < 0) MemoService.watch(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        getContext().unregisterReceiver(receiver);
        MemoService.unwatch(this);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        if (fakeLevel < 0) {
            super.onMeasure(wSpec, hSpec);
            return;
        }
        int[] size = EditorView.size(MeasureSpec.getSize(wSpec), fakeSide);
        setMeasuredDimension(size[0], size[1]);
    }

    private void readBattery(Intent i) {
        int scale = Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        level = Math.round(100f * i.getIntExtra(BatteryManager.EXTRA_LEVEL, 50) / scale);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
        full = status == BatteryManager.BATTERY_STATUS_FULL || level >= 100;
        charging = status == BatteryManager.BATTERY_STATUS_CHARGING;
        plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        volts = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) / 1000f;
        degrees = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        if (!full) fullAt = 0;
    }

    @Override
    public void memo(MemoService.Memo m) {
        // At night the count is enough.
        if (startedAt == 0 || night(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))) return;
        memos.add(config.memoText ? m : new MemoService.Memo(m.app, "", ""));
        // After a burst, only the newest ones are shown.
        while (memos.size() > MEMOS) memos.remove();
        invalidate();
    }

    @Override
    public void waiting(int count) {
        waiting = count;
        invalidate();
    }

    static String waitingText(int count) {
        return count == 0 ? "" : count == 1 ? "1 memo waiting" : count + " memos waiting";
    }

    /** The radius of the screen's corners. A usual one stands in where the phone doesn't say. */
    private float corner(int w, int h) {
        WindowInsets insets = fakeLevel >= 0 ? null : getRootWindowInsets();
        RoundedCorner corner = insets == null ? null : insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT);
        return corner == null ? Math.min(w, h) * .128f : corner.getRadius();
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        state.camera = camera(insets.getDisplayCutout());
        invalidate();
        return super.onApplyWindowInsets(insets);
    }

    /** The exact shape of the camera's cutout, or the box around it where the phone doesn't give one. */
    static Region camera(DisplayCutout cutout) {
        if (cutout == null) return null;
        Region camera = new Region();
        Path shape = cutout.getCutoutPath();
        if (shape != null) camera.setPath(shape, new Region(0, 0, 10000, 10000));
        else for (Rect r : cutout.getBoundingRects()) camera.union(r);
        return camera.isEmpty() ? null : camera;
    }

    private void dim(boolean on) {
        if (window == null || on == dimmed) return;
        dimmed = on;
        WindowManager.LayoutParams p = window.getAttributes();
        p.screenBrightness = on ? .01f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        window.setAttributes(p);
        // An activity passes the change on to the screen by itself. A screen saver doesn't.
        View all = window.getDecorView();
        if (all.isAttachedToWindow()) window.getWindowManager().updateViewLayout(all, p);
    }

    /** Plays the plug-in moment from the start. */
    void begin() {
        startedAt = SystemClock.uptimeMillis();
        fullAt = 0;
        memo = null;
        welcomeRows = Desk.fit(config.welcome, 30);
        state.guest = read(config.nextGuest(getContext()));
        invalidate();
    }

    /** The shift for each hour. */
    static String shift(int hour) {
        if (hour < 5 || hour >= 23) return "skeleton crew";
        if (hour < 8) return "early shift";
        if (hour < 9) return "clocking in";
        if (hour == 13) return "lunch (unapproved)";
        return hour >= 18 ? "overtime" : "on shift";
    }

    /** The file number: the day of the year and the year. */
    static String file(Calendar day) {
        return String.format(Locale.ROOT, "file %03d-%02d", day.get(Calendar.DAY_OF_YEAR), day.get(Calendar.YEAR) % 100);
    }

    /** The line for this hour. They take turns, one place further each day, and blank rows are skipped. */
    static String line(String lines, long localMillis) {
        String[] all = lines.lines().map(String::trim).filter(s -> !s.isEmpty()).toArray(String[]::new);
        return all.length == 0 ? "" : all[(int) Math.floorMod(localMillis / 3600000 + localMillis / 86400000, (long) all.length)];
    }

    static boolean night(int hour) {
        return hour >= 23 || hour < 6;
    }

    /** Android gives no estimate until it has watched the battery for a while. */
    static String left(boolean full, boolean charging, long millis) {
        if (full) return "recharged";
        if (!charging) return "";
        if (millis <= 0) return "recharging";
        long minutes = Math.max(1, Math.round(millis / 60000.0));
        return minutes < 60 ? minutes + " min to full" : String.format(Locale.ROOT, "%d h %02d to full", minutes / 60, minutes % 60);
    }

    static String plug(int plugged) {
        if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) return "wireless";
        if (plugged == BatteryManager.BATTERY_PLUGGED_DOCK) return "dock";
        return plugged == 0 ? "" : "wired";
    }

    /** The power that goes into the battery, which is a little less than the charger gives. */
    static String power(float volts, float amps, float degrees) {
        String heat = degrees > 0 ? String.format(Locale.ROOT, "%d\u00b0C", Math.round(degrees)) : "";
        if (volts <= 0) return heat;
        String flow = amps >= .05f ? String.format(Locale.ROOT, "%.1f W   %.1f A", volts * amps, amps)
            : String.format(Locale.ROOT, "%.2f V", volts);
        return heat.isEmpty() ? flow : flow + "   " + heat;
    }

    private void readCurrent(long now) {
        if (ampsAt != 0 && now - ampsAt < 2000) return;
        ampsAt = now;
        int micro = getContext().getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        // Android gives the lowest number when it doesn't know. Below zero, the battery is losing charge.
        amps = micro > 0 && charging ? micro / 1e6f : 0;
    }

    /** The level on show while it counts up: fast at first, then settling. */
    static float counted(int level, long since) {
        if (since >= COUNT) return level;
        float rest = 1 - Math.max(0, since) / (float) COUNT;
        return level * (1 - rest * rest * rest);
    }

    @Override
    protected void onDraw(Canvas c) {
        boolean still = fakeLevel >= 0;
        // Nothing shows until the plug-in moment has begun.
        if (!still && startedAt == 0) {
            c.drawColor(Color.BLACK);
            return;
        }
        int w = getWidth();
        int h = getHeight();
        long now = SystemClock.uptimeMillis();
        long since = still ? REST_AFTER : now - startedAt;
        Calendar time = Calendar.getInstance();
        int hour = time.get(Calendar.HOUR_OF_DAY);
        int real = still ? fakeLevel : level;
        boolean done = still ? fakeLevel >= 100 : full;
        boolean counting = since < COUNT_AT + COUNT;
        if (done && !still && fullAt == 0 && !counting) fullAt = now;
        long sinceFull = fullAt == 0 ? 0 : now - fullAt;

        state.now = still ? 0 : now;
        state.level = counted(real, since - COUNT_AT);
        state.full = done;
        state.low = real <= LOW;
        state.rest = !still && (sinceFull > REST_AFTER || night(hour) && since > REST_AFTER
            || config.restAfter > 0 && since > config.restAfter * 60000L);
        state.waiting = waitingText(waiting);
        state.shift = state.low ? "low battery" : waiting > 0 ? state.waiting : shift(hour);
        state.corner = corner(w, h);
        state.date = DateFormat.format("EEE d MMM", time).toString().toLowerCase(Locale.getDefault());
        state.clock = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "HH:mm" : "h:mm", time).toString();
        state.file = file(time);
        long local = time.getTimeInMillis() + time.getTimeZone().getOffset(time.getTimeInMillis());
        state.words = line(config.lines, local);
        long left = still ? (100 - fakeLevel) * 72000L
            : charging ? getContext().getSystemService(BatteryManager.class).computeChargeTimeRemaining() : -1;
        if (!still) readCurrent(now);
        state.power = still ? power(4.2f, done ? 0 : 4.3f, 33) : power(volts, amps, degrees);
        state.plug = still ? "wired" : plug(plugged);
        state.left = left(done, charging || still, left);

        c.drawColor(Color.BLACK);
        float[] drift = still ? new float[2] : Renderer.shift(System.currentTimeMillis(), w, h);
        state.driftX = drift[0];
        state.driftY = drift[1];
        desk.colour(config.colour);
        state.markOwn = config.markOwn;
        desk.draw(c, w, h, state);
        c.save();
        c.translate(drift[0], drift[1]);

        long hourAge = (time.get(Calendar.MINUTE) * 60L + time.get(Calendar.SECOND)) * 1000 + time.get(Calendar.MILLISECOND);
        boolean visit = !still && !done && !state.rest && state.guest != null && since >= GUEST_AT && since < GUEST_AT + GUEST;
        if (memo != null && now - memoAt >= memoFor) memo = null;
        // Notifications wait until the plug-in moment is over.
        long settled = done ? COUNT_AT + COUNT : state.guest == null ? APPROVED_AT + APPROVED : GUEST_AT + GUEST;
        if (memo == null && !memos.isEmpty() && (memoAt > startedAt || since >= settled)) {
            memo = memos.remove();
            memoAt = now;
            memoFor = memos.isEmpty() ? MEMO : MEMO_BUSY;
            memoRows = Desk.memo(memo.title, memo.text);
            state.guest = read(config.nextGuest(getContext()));
        }
        boolean dark = config.restDim && state.rest && memo == null;
        // Not while drawing.
        if (dark != dimmed) post(() -> dim(dark));
        // On the hour, unless the plug-in moment is still playing.
        boolean onTheHour = !still && !state.rest && since > APPROVED_AT + APPROVED && !visit && memo == null;
        String stamp = null;
        long age = 0;
        if (still || counting || state.rest || visit || memo != null) {
            stamp = null;
        } else if (done && sinceFull < DUTY) {
            stamp = "RETURN TO DUTY";
            age = sinceFull;
        } else if (!done && since >= APPROVED_AT && since < APPROVED_AT + APPROVED) {
            stamp = "APPROVED";
            age = since - APPROVED_AT;
        } else if (onTheHour && hourAge >= HOUR_AT && hourAge < HOUR_AT + HOUR) {
            stamp = "HOUR FILED";
            age = hourAge - HOUR_AT;
        }
        if (stamp != null) desk.stamp(c, w, h, stamp, age);
        if (memo != null) {
            desk.guest(c, w, h, state, "memo", Desk.wrap(memo.app.toLowerCase(Locale.getDefault()), 18, 1).stream().findFirst().orElse(""),
                memoRows, now - memoAt, memoFor);
        } else if (visit) {
            desk.guest(c, w, h, state, "welcome", state.file, welcomeRows, since - GUEST_AT, GUEST);
        }
        c.restore();
        if (!state.rest || memo != null) desk.scanlines(c, w, h);
        boolean waking = onTheHour && hourAge < Desk.WARM_UP;
        if (!still) desk.warmUp(c, w, h, waking ? hourAge : since);
        if (config.dim > 0) c.drawColor(Color.argb(Math.round(config.dim * 2.55f), 0, 0, 0));
        if (still) return;

        // Ask for the next frame only as soon as something will have moved.
        if (counting || visit || memo != null || waking || stamp != null && age < 400) postInvalidateOnAnimation();
        else if (!state.rest && !done) postInvalidateDelayed(50);
        else postInvalidateDelayed(Math.min(state.rest ? 10000 : 250, 3600000 - hourAge));
    }
}
