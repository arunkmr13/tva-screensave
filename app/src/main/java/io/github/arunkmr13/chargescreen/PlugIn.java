package io.github.arunkmr13.chargescreen;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/**
 * Starts the screen saver as soon as the phone is plugged in, where Android would wait for the screen to time out.
 * Android tells only running apps about the charger, so MemoService holds this. Android also lets an app open something
 * from the background only if it may display over other apps.
 */
final class PlugIn extends BroadcastReceiver {
    /** Lets the screen wake up and the phone's own charging animation start first. */
    static final long WAIT = 1500;

    private final Handler main = new Handler(Looper.getMainLooper());

    void register(Context context) {
        context.registerReceiver(this, new IntentFilter(Intent.ACTION_POWER_CONNECTED), Context.RECEIVER_NOT_EXPORTED);
    }

    void unregister(Context context) {
        main.removeCallbacksAndMessages(null);
        context.unregisterReceiver(this);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_POWER_CONNECTED.equals(intent.getAction())) return;
        main.removeCallbacksAndMessages(null);
        main.postDelayed(() -> start(context), WAIT);
    }

    /** Opens the part of Android that starts the chosen screen saver, unless there is a reason not to. */
    static void start(Context context) {
        if (!Config.load(context).onPlugIn || !Settings.canDrawOverlays(context) || ChargeDream.showing) return;
        Intent battery = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null || battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) return;
        // Never over a call, or while the phone rings.
        if (context.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return;
        try {
            context.startActivity(new Intent(Intent.ACTION_MAIN)
                .setClassName("com.android.systemui", "com.android.systemui.Somnambulator")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
        } catch (RuntimeException e) {
            // This phone doesn't have it, so the screen saver starts when the screen times out.
        }
    }
}
