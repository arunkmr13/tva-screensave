package io.github.arunkmr13.chargescreen;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;

/**
 * The charging screen as PlugIn opens it, over the lock screen too. An app can't start a screen saver on a locked phone,
 * so this looks the same and closes the same way: with a touch, or when the phone is unplugged or its screen turned off.
 */
public final class PlugInActivity extends PreviewActivity {
    /** Whether it is on the screen now. */
    static boolean showing;
    private boolean seen;
    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        super.onCreate(saved);
        showing = true;
        registerReceiver(unplugged, new IntentFilter(Intent.ACTION_POWER_DISCONNECTED), Context.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        seen |= focused;
    }

    /** Something else has come up, or the screen is off. While the screen is still waking up, Android may stop it once. */
    @Override
    protected void onStop() {
        super.onStop();
        if (seen && !isChangingConfigurations()) finish();
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(unplugged);
        showing = false;
        super.onDestroy();
    }

    @Override
    String about() {
        return "Charging screen. Tap to close.";
    }
}
