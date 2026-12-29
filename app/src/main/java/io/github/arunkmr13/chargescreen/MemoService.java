package io.github.arunkmr13.chargescreen;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.HashMap;
import java.util.Map;

/**
 * Hands new notifications to the live display while it is showing. It runs only when the user has allowed notification
 * access. Nothing is saved, and the app has no internet permission. It also holds PlugIn.
 */
public final class MemoService extends NotificationListenerService {
    /** What the live display shows of one notification. The title and text are empty when they have to stay private. */
    static final class Memo {
        final String app;
        final String title;
        final String text;

        Memo(String app, String title, String text) {
            this.app = app;
            this.title = title;
            this.text = text;
        }
    }

    interface Watcher {
        void memo(Memo memo);

        void waiting(int count);
    }

    private static MemoService running;
    private static Watcher watcher;
    /** What each notification said last, so that an update without news isn't shown again. */
    private final Map<String, String> seen = new HashMap<>();

    /** Starts telling the display about notifications, or stops with null. Everything here runs on the main thread. */
    static void watch(Watcher w) {
        watcher = w;
        if (running != null) running.count();
    }

    /** Stops only if this watcher is still the current one. */
    static void unwatch(Watcher w) {
        if (watcher == w) watcher = null;
    }

    private final PlugIn plugIn = new PlugIn();

    @Override
    public void onCreate() {
        super.onCreate();
        plugIn.register(this);
    }

    @Override
    public void onDestroy() {
        plugIn.unregister(this);
        super.onDestroy();
    }

    @Override
    public void onListenerConnected() {
        running = this;
        StatusBarNotification[] all = active();
        for (StatusBarNotification n : all) seen.put(n.getKey(), said(n.getNotification()));
        count();
    }

    @Override
    public void onListenerDisconnected() {
        if (running == this) running = null;
        seen.clear();
        if (watcher != null) watcher.waiting(0);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification n, RankingMap order) {
        String said = said(n.getNotification());
        String before = seen.put(n.getKey(), said);
        count();
        if (watcher == null || said.equals(before) || !counts(n, order)) return;
        if (before != null && (n.getNotification().flags & Notification.FLAG_ONLY_ALERT_ONCE) != 0) return;
        watcher.memo(memo(appName(n.getPackageName()), n.getNotification(), mayRead(n.getNotification())));
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification n, RankingMap order) {
        seen.remove(n.getKey());
        count();
    }

    private StatusBarNotification[] active() {
        try {
            StatusBarNotification[] all = getActiveNotifications();
            return all == null ? new StatusBarNotification[0] : all;
        } catch (RuntimeException e) {
            // Android refuses while it is still connecting or already letting go.
            return new StatusBarNotification[0];
        }
    }

    private void count() {
        if (watcher == null) return;
        int count = 0;
        RankingMap order = getCurrentRanking();
        for (StatusBarNotification n : active()) if (counts(n, order)) count++;
        watcher.waiting(count);
    }

    /** Leaves out silent and ongoing notifications, and those that Do Not Disturb holds back. */
    private boolean counts(StatusBarNotification n, RankingMap order) {
        Ranking rank = new Ranking();
        if (order == null || !order.getRanking(n.getKey(), rank)) return false;
        return news(n.getNotification()) && !n.getPackageName().equals(getPackageName())
            && rank.getImportance() >= NotificationManager.IMPORTANCE_DEFAULT && rank.matchesInterruptionFilter() && !rank.isSuspended();
    }

    static boolean news(Notification n) {
        int skip = Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE | Notification.FLAG_GROUP_SUMMARY;
        return (n.flags & skip) == 0 && n.visibility != Notification.VISIBILITY_SECRET && !Notification.CATEGORY_TRANSPORT.equals(n.category);
    }

    /** While the phone is locked, this follows the lock screen's own choice about sensitive notifications. */
    private boolean mayRead(Notification n) {
        if (n.visibility == Notification.VISIBILITY_PUBLIC || !getSystemService(KeyguardManager.class).isDeviceLocked()) return true;
        return allowed("lock_screen_show_notifications") && allowed("lock_screen_allow_private_notifications");
    }

    private boolean allowed(String setting) {
        try {
            return Settings.Secure.getInt(getContentResolver(), setting, 0) == 1;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private String appName(String name) {
        PackageManager apps = getPackageManager();
        try {
            return apps.getApplicationLabel(apps.getApplicationInfo(name, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    static Memo memo(String app, Notification n, boolean mayRead) {
        return new Memo(app, mayRead ? extra(n, Notification.EXTRA_TITLE) : "", mayRead ? extra(n, Notification.EXTRA_TEXT) : "");
    }

    private static String said(Notification n) {
        return extra(n, Notification.EXTRA_TITLE) + '\n' + extra(n, Notification.EXTRA_TEXT);
    }

    private static String extra(Notification n, String key) {
        Bundle all = n.extras;
        CharSequence s = all == null ? null : all.getCharSequence(key);
        return s == null ? "" : s.toString().replaceAll("\\s+", " ").trim();
    }

    static boolean allowed(Context context) {
        return context.getSystemService(NotificationManager.class)
            .isNotificationListenerAccessGranted(new android.content.ComponentName(context, MemoService.class));
    }
}
