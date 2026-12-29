package io.github.arunkmr13.chargescreen;

import android.service.dreams.DreamService;
import android.view.WindowManager;

/** The screen saver itself. A touch closes it, as with Android's own. */
public final class ChargeDream extends DreamService {
    /** Whether the screen saver is on the screen now. */
    static boolean showing;
    private ScreenView pictures;
    private LiveView live;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getWindow().setAttributes(p);
        Config config = Config.load(this);
        if (config.live) {
            live = new LiveView(this, config);
            live.window = getWindow();
            setContentView(live);
        } else {
            pictures = new ScreenView(this, config);
            setContentView(new TurningFrame(this, config, pictures));
        }
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        showing = true;
        if (live != null) live.begin();
        if (pictures != null) pictures.showPlugIn();
    }

    @Override
    public void onDreamingStopped() {
        showing = false;
        super.onDreamingStopped();
    }
}
