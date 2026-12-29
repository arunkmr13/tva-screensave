package io.github.arunkmr13.chargescreen;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Draws one frame: the image, then the text on top. */
final class Renderer {
    /** The image is drawn slightly larger than the screen, so its edges stay hidden while it shifts. */
    static final float OVERSCAN = 1.03f;

    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();

    Renderer() {
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setFontFeatureSettings("tnum");
    }

    /** How far the picture is shifted at this moment, in pixels. It drifts round a slow loop and never jumps. */
    static float[] shift(long millis, int w, int h) {
        float reach = Math.min(w, h) * .009f;
        double t = millis / 60000.0;
        return new float[] {(float) (Math.sin(t / 3.1 * 2 * Math.PI) * reach), (float) (Math.cos(t / 4.3 * 2 * Math.PI) * reach)};
    }

    void picture(Canvas c, int w, int h, Bitmap b, int alpha) {
        image.setShader(null);
        image.setAlpha(alpha);
        float scale = Math.max((float) w / b.getWidth(), (float) h / b.getHeight()) * OVERSCAN;
        float bw = b.getWidth() * scale;
        float bh = b.getHeight() * scale;
        box.set((w - bw) / 2, (h - bh) / 2, (w + bw) / 2, (h + bh) / 2);
        c.drawBitmap(b, null, box, image);
    }

    /** A plain stand-in for when no image has been added. */
    void placeholder(Canvas c, int w, int h, int level) {
        image.setAlpha(255);
        image.setShader(new LinearGradient(0, 0, 0, h, 0xFF1D2B3A, 0xFF0A0F14, Shader.TileMode.CLAMP));
        c.drawRect(-w, -h, 2 * w, 2 * h, image);
        image.setShader(null);
        image.setColor(0xFF2F465C);
        c.drawRect(-w, h * (1 - level / 100f), 2 * w, 2 * h, image);
        image.setColor(Color.BLACK);
    }

    void words(Canvas c, int w, int h, Config.Text[] spots, String[] words) {
        for (int i = 0; i < spots.length; i++) {
            Config.Text t = spots[i];
            if (!t.on || words[i] == null || words[i].isEmpty()) continue;
            text.setTextSize(t.size * Math.min(w, h));
            text.setColor(t.color);
            text.setShadowLayer(text.getTextSize() * .08f, 0, 0, 0x99000000);
            float y = t.y * h - (text.ascent() + text.descent()) / 2;
            c.drawText(words[i], t.x * w, y, text);
        }
    }

    /** The piece of text under a finger, or -1. */
    int hit(float px, float py, int w, int h, Config.Text[] spots, String[] words) {
        int found = -1;
        float best = Float.MAX_VALUE;
        for (int i = 0; i < spots.length; i++) {
            Config.Text t = spots[i];
            if (!t.on || words[i] == null || words[i].isEmpty()) continue;
            text.setTextSize(t.size * Math.min(w, h));
            float dx = Math.abs(px - t.x * w) - text.measureText(words[i]) / 2;
            float dy = Math.abs(py - t.y * h) - text.getTextSize() / 2;
            float away = Math.max(0, Math.max(dx, dy));
            if (away < Math.min(w, h) * .08f && away < best) {
                best = away;
                found = i;
            }
        }
        return found;
    }

    void dim(Canvas c, int percent) {
        if (percent > 0) c.drawColor(Color.argb(Math.round(percent * 2.55f), 0, 0, 0));
    }
}
