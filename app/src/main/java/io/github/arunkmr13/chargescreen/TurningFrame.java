package io.github.arunkmr13.chargescreen;

import android.content.Context;
import android.widget.FrameLayout;

/**
 * Holds the screen saver and turns it a quarter when only the other way up has pictures.
 * Android keeps a phone that lies flat upright, so sideways pictures would otherwise never show there.
 */
final class TurningFrame extends FrameLayout {
    private final Config config;
    private final ScreenView screen;

    TurningFrame(Context context, Config config, ScreenView screen) {
        super(context);
        this.config = config;
        this.screen = screen;
        setClipChildren(false);
        addView(screen);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        boolean turn = config.turned(w > h ? Config.SIDEWAYS : Config.UPRIGHT);
        screen.setRotation(turn ? 90 : 0);
        screen.measure(MeasureSpec.makeMeasureSpec(turn ? h : w, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(turn ? w : h, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = screen.getMeasuredWidth();
        int h = screen.getMeasuredHeight();
        int x = (r - l - w) / 2;
        int y = (b - t - h) / 2;
        screen.layout(x, y, x + w, y + h);
    }
}
