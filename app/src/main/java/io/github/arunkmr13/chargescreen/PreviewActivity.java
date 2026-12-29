package io.github.arunkmr13.chargescreen;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

/** Shows the screen saver full screen from the settings page. A tap closes it. */
public class PreviewActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getWindow().setAttributes(p);
        // The picture fills the whole screen, also beside the camera.
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Config config = Config.load(this);
        ScreenView pictures = config.live ? null : new ScreenView(this, config);
        LiveView live = config.live ? new LiveView(this, config) : null;
        if (live != null) live.window = getWindow();
        View view = config.live ? live : new TurningFrame(this, config, pictures);
        view.setContentDescription(about());
        view.setOnClickListener(v -> finish());
        setContentView(view);
        if (live != null) live.begin();
        else pictures.showPlugIn();
        WindowInsetsController bars = getWindow().getInsetsController();
        if (bars != null) {
            bars.hide(WindowInsets.Type.systemBars());
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    String about() {
        return "Screen saver preview. Tap to close.";
    }
}
