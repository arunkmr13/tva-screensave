package io.github.arunkmr13.chargescreen;

import android.content.Context;
import android.view.MotionEvent;

/** The small preview in the settings page. Text can be dragged to where it should go. */
final class EditorView extends ScreenView {
    /** The Pixel 10's screen, 1080 by 2424. */
    private static final float SHAPE = 2424f / 1080f;

    private final Runnable moved;
    private int held = -1;
    private float gapX;
    private float gapY;

    EditorView(Context context, Config config, Runnable moved) {
        super(context, config);
        this.moved = moved;
        fakeSide = Config.UPRIGHT;
        fakeLevel = 64;
        setContentDescription("Preview. Drag the text to move it.");
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int[] size = size(MeasureSpec.getSize(wSpec), fakeSide);
        super.onMeasure(MeasureSpec.makeMeasureSpec(size[0], MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(size[1], MeasureSpec.EXACTLY));
    }

    /** The preview's width and height in a page this wide. */
    static int[] size(int w, int side) {
        int across = side == Config.SIDEWAYS ? w : Math.round(w * .62f);
        return new int[] {across, Math.round(side == Config.SIDEWAYS ? w / SHAPE : across * SHAPE)};
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        Config.Text[] spots = config.texts[fakeSide];
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                held = renderer.hit(e.getX(), e.getY(), getWidth(), getHeight(), spots, words());
                if (held < 0) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                gapX = spots[held].x - e.getX() / getWidth();
                gapY = spots[held].y - e.getY() / getHeight();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (held < 0) return false;
                spots[held].x = snap(e.getX() / getWidth() + gapX);
                spots[held].y = Math.max(.02f, Math.min(.98f, e.getY() / getHeight() + gapY));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (held >= 0) moved.run();
                held = -1;
                return true;
            default:
                return true;
        }
    }

    /** Text sticks to the middle when it is close. */
    static float snap(float x) {
        return Math.abs(x - .5f) < .02f ? .5f : Math.max(.02f, Math.min(.98f, x));
    }
}
