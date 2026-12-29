package io.github.arunkmr13.chargescreen;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Shader;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Draws the live display in the style of a night-shift terminal: a big clock and battery level, tape reels,
 * ninety-six small lamps round the edge, stamps and the warm-up. Places are shares of the screen's width and height,
 * and sizes are shares of its short side.
 */
final class Desk {
    static final long WARM_UP = 1300;
    static final int LAMPS = 96;
    /** The size of the main lamps, which sit in the middle of each side and corner, and of the ones between. */
    static final float MAIN_LAMP = .01f;
    static final float LAMP = .0042f;

    /** The colours of the display. Visiting pictures keep their own, and a low battery is always red. */
    private static final class Hue {
        final int back;
        final int pane;
        final int ink;
        final int line;
        final int text;
        final int pale;
        /** While resting: the numbers, the small words with the lamps, and the mark. */
        final int restBig;
        final int restText;
        final int restMark;

        Hue(int back, int pane, int ink, int line, int text, int pale, int restBig, int restText, int restMark) {
            this.back = back;
            this.pane = pane;
            this.ink = ink;
            this.line = line;
            this.text = text;
            this.pale = pale;
            this.restBig = restBig;
            this.restText = restText;
            this.restMark = restMark;
        }
    }

    private static final Hue AMBER = new Hue(0xFF0F0804, 0xFF25160A, 0xFF1A0F07, 0xFFA8621F, 0xFFFFB454, 0xFFFFE3B0,
        0xFFC97A35, 0xFF8A5222, 0xFF4C2C0E);
    private static final Hue ICE = new Hue(0xFF040F1A, 0xFF0B243A, 0xFF071A2B, 0xFF4583AB, 0xFFB4E3FF, 0xFFEEF9FF,
        0xFF6FA9CF, 0xFF4A7FA0, 0xFF24485F);

    /** Where everything goes. Boxes are left, top, right and bottom. */
    private static final class Layout {
        // x, y and size.
        float[] date, clock, shift, level, left, power;
        // x, y and width.
        float[] reels, stamp;
        // x, y and height.
        float[] mark, guest;
        float[] timeBox, reelBox, welcomeBox;
        // x, y, size and width.
        float[] words, welcome;
    }

    private static final Layout UPRIGHT = new Layout();
    private static final Layout SIDEWAYS = new Layout();

    static {
        Layout u = UPRIGHT;
        u.date = new float[] {.5f, .105f, .08f};
        u.shift = new float[] {.5f, .143f, .07f};
        u.timeBox = new float[] {.16f, .19f, .84f, .272f};
        u.clock = new float[] {.503f, .2325f, .21f};
        u.reelBox = new float[] {.16f, .315f, .84f, .46f};
        u.reels = new float[] {.5f, .3935f, .56f};
        u.stamp = new float[] {.5f, .387f, .76f};
        u.level = new float[] {.505f, .52f, .21f};
        u.left = new float[] {.5f, .572f, .075f};
        u.power = new float[] {.5f, .608f, .06f};
        u.words = new float[] {.5f, .718f, .066f, .78f};
        u.mark = new float[] {.5f, .865f, .13f};
        u.guest = new float[] {.5f, .335f, .74f};
        u.welcome = new float[] {.5f, .652f, .062f, .76f};
        u.welcomeBox = new float[] {.08f, .555f, .92f, .75f};
        Layout s = SIDEWAYS;
        s.date = new float[] {.29f, .15f, .08f};
        s.shift = new float[] {.29f, .235f, .07f};
        s.timeBox = new float[] {.105f, .35f, .475f, .565f};
        s.clock = new float[] {.292f, .461f, .24f};
        s.words = new float[] {.29f, .76f, .062f, .43f};
        s.reelBox = new float[] {.585f, .15f, .915f, .49f};
        s.reels = new float[] {.75f, .3325f, .26f};
        s.stamp = new float[] {.75f, .315f, .34f};
        s.level = new float[] {.752f, .615f, .2f};
        s.left = new float[] {.75f, .719f, .07f};
        s.power = new float[] {.75f, .789f, .056f};
        s.mark = new float[] {.75f, .885f, .088f};
        s.guest = new float[] {.27f, .5f, .8f};
        s.welcome = new float[] {.715f, .505f, .066f, .39f};
        s.welcomeBox = new float[] {.50f, .24f, .93f, .77f};
    }

    /** What to show in one frame. */
    static final class State {
        String date = "";
        String clock = "";
        String file = "";
        /** The shift, or how many notifications are waiting. */
        String shift = "";
        String left = "";
        /** Charging power, current and temperature, and how the charger is connected. */
        String power = "";
        String plug = "";
        /** The user's own line for this hour. */
        String words = "";
        float level;
        boolean full;
        boolean low;
        /** The user's own mark, or null. It takes the display's colour, unless it keeps its own. */
        Bitmap mark;
        /** Whether the mark keeps its own colours, dimmed while resting. */
        boolean markOwn;
        /** The user's own picture that visits after plugging in, or null. It keeps its own colours. */
        Bitmap guest;
        /** Only outlined numbers and a few dim lamps, for the night and once full. */
        boolean rest;
        /** How far everything but the lamps has drifted, and the radius of the screen's own corners, in pixels. */
        float driftX;
        float driftY;
        float corner;
        /** The camera's cutout in the screen, or null. */
        Region camera;
        /** Shown in the resting view too. */
        String waiting = "";
        /** Milliseconds on a steady clock, for the reels and the running light. */
        long now;
    }

    private final Typeface solid;
    private final Typeface outline;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint scan = new Paint();
    private final Path tape = new Path();
    /** The user's line, and how it was split into rows. */
    private String fitted = "";
    private List<String> rows = List.of();
    private float[] lamps;
    private int lampsW;
    private int lampsH;
    private float lampsIn;
    private float lampsCorner;
    private int lampsBefore;
    private Region lampsCamera;

    private Hue hue = AMBER;

    Desk(AssetManager assets) {
        solid = Typeface.createFromAsset(assets, "nightdesk_light.ttf");
        outline = Typeface.createFromAsset(assets, "nightdesk_outline.ttf");
        text.setTextAlign(Paint.Align.CENTER);
    }

    void colour(String name) {
        hue = Config.ICE.equals(name) ? ICE : AMBER;
    }

    void draw(Canvas c, int w, int h, State s) {
        measure(w, h);
        place(w, h, s);
        Layout at = w > h ? SIDEWAYS : UPRIGHT;
        String level = Math.round(s.level) + "%";
        if (s.rest) {
            c.drawColor(Color.BLACK);
            lamps(c, w, h, s, hue.restText, 0);
            c.save();
            c.translate(s.driftX, s.driftY);
            words(c, w, h, at.shift, s.waiting, hue.restText, solid);
            words(c, w, h, at.clock, s.clock, hue.restBig, outline);
            words(c, w, h, at.level, level, hue.restBig, outline);
            words(c, w, h, at.left, s.left, hue.restText, solid);
            mark(c, w, h, at.mark, s, hue.restMark);
            c.restore();
            return;
        }
        int plain = s.low ? 0xFFFF7A6B : hue.text;
        int big = s.low ? 0xFFFFE0DA : hue.pale;
        int line = s.low ? 0xFFB8382F : hue.line;
        c.drawColor(hue.back);
        lamps(c, w, h, s, plain, big);
        c.save();
        c.translate(s.driftX, s.driftY);
        grid(c, w, h);
        words(c, w, h, at.date, s.date, plain, solid);
        box(c, w, h, at.timeBox, "time", s.file, plain, line);
        box(c, w, h, at.reelBox, s.full ? "recharged" : "recharging", s.plug, plain, line);
        words(c, w, h, at.clock, s.clock, big, solid);
        words(c, w, h, at.shift, s.shift, line, solid);
        words(c, w, h, at.level, level, big, solid);
        words(c, w, h, at.left, s.left, plain, solid);
        words(c, w, h, at.power, s.power, line, solid);
        if (!s.words.equals(fitted)) {
            fitted = s.words;
            rows = fit(fitted, 38);
        }
        lines(c, w, h, at.words, rows, plain, Integer.MAX_VALUE);
        mark(c, w, h, at.mark, s, line);
        reels(c, w, h, at.reels, s, plain, big, line);
        c.restore();
    }

    private void words(Canvas c, int w, int h, float[] at, String s, int color, Typeface face) {
        text.setTypeface(face);
        text.setTextSize(at[2] * Math.min(w, h));
        text.setColor(color);
        c.drawText(s, at[0] * w, at[1] * h - (text.ascent() + text.descent()) / 2, text);
    }

    private void mark(Canvas c, int w, int h, float[] at, State s, int color) {
        if (s.mark == null) return;
        if (!s.markOwn) picture.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        else if (s.rest) picture.setAlpha(115);
        picture(c, w, h, at, s.mark);
        picture.setColorFilter(null);
        picture.setAlpha(255);
    }

    /** A box, with two labels set into the top border. */
    private void box(Canvas c, int w, int h, float[] at, String name, String file, int plain, int line) {
        int min = Math.min(w, h);
        float top = at[1] * h;
        fill(hue.pane);
        c.drawRoundRect(at[0] * w, top, at[2] * w, at[3] * h, min * .009f, min * .009f, shape);
        stroke(line, min * .0045f);
        c.drawRoundRect(at[0] * w, top, at[2] * w, at[3] * h, min * .009f, min * .009f, shape);
        text.setTypeface(solid);
        text.setTextSize(min * .062f);
        label(c, name, at[0] * w + min * .038f + text.measureText(name) / 2, top, min, plain);
        if (!file.isEmpty()) label(c, file, at[2] * w - min * .038f - text.measureText(file) / 2, top, min, plain);
    }

    private void label(Canvas c, String s, float x, float y, int min, int color) {
        float half = text.measureText(s) / 2 + min * .012f;
        fill(hue.pane);
        c.drawRect(x - half, y - min * .01f, x + half, y + min * .01f, shape);
        text.setColor(color);
        c.drawText(s, x, y - (text.ascent() + text.descent()) / 2, text);
    }

    /** A faint grid, twenty-five squares to the short side. */
    private void grid(Canvas c, int w, int h) {
        float step = Math.min(w, h) * .04f;
        stroke(0x10FFFFFF, step * .06f);
        for (float x = 0; x < w; x += step) c.drawLine(x, 0, x, h, shape);
        for (float y = 0; y < h; y += step) c.drawLine(0, y, w, y, shape);
    }

    /** Lines of centred text, in a size that lets the longest one fit the width. */
    private void lines(Canvas c, int w, int h, float[] at, List<String> lines, int color, int letters) {
        if (lines.isEmpty()) return;
        int min = Math.min(w, h);
        text.setTypeface(solid);
        text.setTextSize(at[2] * min);
        float widest = 1;
        for (String l : lines) widest = Math.max(widest, text.measureText(l));
        if (widest > at[3] * w) text.setTextSize(at[2] * min * at[3] * w / widest);
        float row = text.getTextSize() * 1.2f;
        float y = at[1] * h - row * (lines.size() - 1) / 2 - (text.ascent() + text.descent()) / 2;
        text.setColor(color);
        text.setTextAlign(Paint.Align.LEFT);
        for (String l : lines) {
            if (letters <= 0) break;
            float x = at[0] * w - text.measureText(l) / 2;
            int end = Math.min(letters, l.length());
            // Never half of an emoji.
            if (end < l.length() && Character.isLowSurrogate(l.charAt(end))) end++;
            c.drawText(l, 0, end, x, y, text);
            letters -= l.length();
            y += row;
        }
        text.setTextAlign(Paint.Align.CENTER);
    }

    /**
     * Starts every sentence on a new line. A sentence that is too long is split into lines of about the same length,
     * after a comma where that works.
     */
    static List<String> fit(String s, int most) {
        List<String> out = new ArrayList<>();
        if (s.isBlank()) return out;
        for (String sentence : s.trim().split("(?<=[.!?])\\s+")) {
            String[] words = sentence.split("\\s+");
            int rows = Math.min(words.length, (sentence.length() + most - 1) / most);
            float aim = (float) sentence.length() / rows;
            // best[r][i] is the lowest cost of setting the words from i onwards in r rows.
            double[][] best = new double[rows + 1][words.length + 1];
            int[][] next = new int[rows + 1][words.length + 1];
            for (double[] b : best) Arrays.fill(b, 1e12);
            best[0][words.length] = 0;
            for (int r = 1; r <= rows; r++) {
                for (int i = 0; i < words.length; i++) {
                    int length = -1;
                    for (int j = i + 1; j <= words.length; j++) {
                        length += words[j - 1].length() + 1;
                        double cost = length > most ? 1e6 * length : (length - aim) * (length - aim);
                        if (j < words.length && words[j - 1].endsWith(",")) cost -= 60;
                        if (cost + best[r - 1][j] < best[r][i]) {
                            best[r][i] = cost + best[r - 1][j];
                            next[r][i] = j;
                        }
                    }
                }
            }
            for (int r = rows, i = 0; r > 0; i = next[r][i], r--) {
                out.add(String.join(" ", Arrays.copyOfRange(words, i, next[r][i])));
            }
        }
        return out;
    }

    /** Rows for a notification: who it is from, then the start of what it says. */
    static List<String> memo(String title, String said) {
        List<String> out = new ArrayList<>();
        if (!title.isEmpty()) out.addAll(wrap(title, 28, 1));
        if (!said.isEmpty()) out.addAll(even(said, 28, 5 - out.size()));
        if (out.isEmpty()) out.add("You have a new memo.");
        return out;
    }

    /** As wrap, but text that fits is spread over rows of about the same length, so that no word is left alone. */
    private static List<String> even(String s, int most, int rows) {
        List<String> best = wrap(s, most, rows);
        while (--most > 0) {
            List<String> next = wrap(s, most, rows);
            if (!String.join(" ", next).equals(s) || next.size() > best.size()) break;
            best = next;
        }
        return best;
    }

    /** Fills each row in turn, breaks words that are longer than a row, and ends with an ellipsis if the rows run out. */
    static List<String> wrap(String s, int most, int rows) {
        List<String> out = new ArrayList<>();
        String rest = s.trim();
        while (!rest.isEmpty()) {
            if (rest.length() <= most) {
                out.add(rest);
                break;
            }
            boolean last = out.size() == rows - 1;
            int room = last ? most - 1 : most;
            int cut = rest.lastIndexOf(' ', room);
            if (cut < room / 2) cut = Character.isLowSurrogate(rest.charAt(room)) ? room - 1 : room;
            out.add(rest.substring(0, cut).trim() + (last ? "\u2026" : ""));
            if (last) break;
            rest = rest.substring(cut).trim();
        }
        return out;
    }

    /** A visit: the picture pops up in its own colours and sways, while the rows are typed out in a box with two labels. */
    void guest(Canvas c, int w, int h, State s, String name, String file, List<String> said, long since, long lasts) {
        Layout at = w > h ? SIDEWAYS : UPRIGHT;
        long edge = Math.min(since, lasts - since);
        // The desk is covered first, so that the two never mix.
        c.drawColor(hue.back & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, edge / 120f))) << 24);
        if (edge < 120) return;
        c.saveLayerAlpha(0, 0, w, h, Math.round(255 * Math.min(1, (edge - 120) / 230f)));
        grid(c, w, h);
        int min = Math.min(w, h);
        float t = Math.min(1, (since - 120) / 500f) - 1;
        // Overshoots a little before it settles.
        float pop = 1 + 2.2f * t * t * t + 1.2f * t * t;
        float x = at.guest[0] * w;
        float y = at.guest[1] * h;
        c.save();
        c.translate(0, (1 - pop) * min * .3f - Math.abs((float) Math.sin(since / 1200.0 * Math.PI)) * min * .012f);
        c.scale(.6f + .4f * pop, .6f + .4f * pop, x, y);
        c.rotate(2.5f * (float) Math.sin(since / 1200.0 * Math.PI), x, y + at.guest[2] * min / 2);
        if (s.guest != null) picture(c, w, h, at.guest, s.guest);
        c.restore();
        if (!said.isEmpty()) {
            box(c, w, h, at.welcomeBox, name, file, hue.text, hue.line);
            lines(c, w, h, at.welcome, said, hue.pale, (int) Math.max(0, (since - 700) / 32));
        }
        c.restore();
    }

    private void picture(Canvas c, int w, int h, float[] at, Bitmap b) {
        float tall = at[2] * Math.min(w, h);
        // A wide picture is kept inside its half of the screen.
        float wide = Math.min(tall * b.getWidth() / b.getHeight(), (w > h ? .42f : .8f) * w);
        tall = wide * b.getHeight() / b.getWidth();
        float x = at[0] * w;
        float y = at[1] * h;
        c.drawBitmap(b, null, new RectF(x - wide / 2, y - tall / 2, x + wide / 2, y + tall / 2), picture);
    }

    private void measure(int w, int h) {
        if (lamps != null && w == lampsW && h == lampsH) return;
        lamps = null;
        lampsW = w;
        lampsH = h;
        int min = Math.min(w, h);
        scan.setShader(new LinearGradient(0, 0, 0, min * .0105f, new int[] {0, 0, 0x33000000, 0x33000000},
            new float[] {0, .66f, .67f, 1}, Shader.TileMode.REPEAT));
    }

    /**
     * Lines the lamps up with the screen's edge. To protect the screen, the ring widens and narrows by three
     * thousandths of the short side instead of drifting, so its margin stays the same all round.
     */
    private void place(int w, int h, State s) {
        int min = Math.min(w, h);
        float in = Math.round(min * (.026f + .003f * (float) Math.sin(s.now / 120000.0)) * 2) / 2f;
        if (lamps != null && in == lampsIn && s.corner == lampsCorner && s.camera == lampsCamera) return;
        lampsCamera = s.camera;
        lampsIn = in;
        lampsCorner = s.corner;
        lampsBefore = beforeCorner(w, h, in, s.corner);
        lamps = lampPlaces(w, h, in, s.corner);
        // No lamp is cut in half by the camera, wherever it is.
        for (int i = 0; s.camera != null && i < LAMPS; i++) {
            if (hits(s.camera, lamps[2 * i], lamps[2 * i + 1], min * MAIN_LAMP)) lamps[2 * i] = -min;
        }
    }

    static boolean hits(Region camera, float x, float y, float r) {
        Region lamp = new Region((int) (x - r), (int) (y - r), (int) Math.ceil(x + r), (int) Math.ceil(y + r));
        return lamp.op(camera, Region.Op.INTERSECT);
    }

    /**
     * Lamps along a line that keeps the same distance from the edge everywhere, clockwise from the top middle. A large
     * lamp sits in the middle of every side and every corner, and the ones between are evenly spaced.
     */
    static float[] lampPlaces(int w, int h, float in, float corner) {
        float r = radius(w, h, in, corner);
        Path edge = new Path();
        edge.moveTo(w / 2f, in);
        edge.lineTo(w - in - r, in);
        edge.arcTo(w - in - 2 * r, in, w - in, in + 2 * r, 270, 90, false);
        edge.arcTo(w - in - 2 * r, h - in - 2 * r, w - in, h - in, 0, 90, false);
        edge.arcTo(in, h - in - 2 * r, in + 2 * r, h - in, 90, 90, false);
        edge.arcTo(in, in, in + 2 * r, in + 2 * r, 180, 90, false);
        edge.close();
        PathMeasure along = new PathMeasure(edge, false);
        float quarter = along.getLength() / 4;
        float toCorner = w / 2f - in - r + (float) Math.PI * r / 4;
        int count = LAMPS / 4;
        int before = beforeCorner(w, h, in, corner);
        float[] places = new float[LAMPS * 2];
        float[] spot = new float[2];
        for (int i = 0; i < LAMPS; i++) {
            int side = i / count;
            int step = step(i);
            float far = step <= before ? toCorner * step / before : toCorner + (quarter - toCorner) * (step - before) / (count - before);
            along.getPosTan(side % 2 == 0 ? side * quarter + far : (side + 1) * quarter - far, spot, null);
            places[2 * i] = spot[0];
            places[2 * i + 1] = spot[1];
        }
        return places;
    }

    private static float radius(int w, int h, float in, float corner) {
        return Math.max(corner - in, Math.min(w, h) * .03f);
    }

    /** How many lamps there are from the top middle to the middle of a corner, so that the spacing stays even. */
    private static int beforeCorner(int w, int h, float in, float corner) {
        float bend = (float) Math.PI * radius(w, h, in, corner) / 4;
        float across = w / 2f - in - radius(w, h, in, corner) + bend;
        float down = h / 2f - in - radius(w, h, in, corner) + bend;
        return Math.max(1, Math.min(LAMPS / 4 - 1, Math.round(LAMPS / 4f * across / (across + down))));
    }

    /** A lamp's place in its quarter of the ring. Every second quarter is the mirror image of the one before it. */
    private static int step(int i) {
        int count = LAMPS / 4;
        return i / count % 2 == 0 ? i % count : count - i % count;
    }

    private void lamps(Canvas c, int w, int h, State s, int plain, int big) {
        int min = Math.min(w, h);
        int lit = Math.round(s.level / 100 * LAMPS);
        // One lamp at a time turns pale, then there is a long pause.
        long light = s.full || s.rest ? -1 : s.now / 50 % 200;
        shape.setStyle(Paint.Style.FILL);
        for (int i = 0; i < LAMPS; i++) {
            int step = step(i);
            boolean large = step == 0 || step == LAMPS / 4 || step == lampsBefore;
            boolean on = i < lit;
            if (s.rest && !(on && large)) continue;
            float r = min * (large ? MAIN_LAMP : LAMP);
            shape.setColor(on ? plain : hue.line & 0xFFFFFF | 0x60000000);
            if (on && i == light) {
                shape.setColor(big);
                // A main lamp has little room to grow beside the camera.
                r *= large ? 1.1f : 1.35f;
            }
            c.drawCircle(lamps[2 * i], lamps[2 * i + 1], r, shape);
        }
    }

    /** Tape on a reel, as a radius, for a share of the tape from 0 to 100. */
    static float tape(float share) {
        return 20 + .36f * share - .001f * share * share;
    }

    /** Tape moves from the left reel to the right one as the battery fills. Drawn in units of its own. */
    private void reels(Canvas c, int w, int h, float[] at, State s, int plain, int big, int line) {
        c.save();
        c.translate(at[0] * w, at[1] * h);
        float scale = at[2] * w / 282;
        c.scale(scale, scale);
        c.translate(-225, -236);
        float a = tape(100 - s.level);
        float b = tape(s.level);
        tape.reset();
        tape.moveTo(140 - a, 226);
        tape.quadTo(140 - a, 287, 207, 287);
        tape.moveTo(310 + b, 226);
        tape.quadTo(310 + b, 287, 243, 287);
        stroke(plain, 2.5f);
        c.drawPath(tape, shape);
        reel(c, 140, a, s, plain, big, line);
        reel(c, 310, b, s, plain, big, line);
        fill(line);
        c.drawRoundRect(207, 276, 243, 298, 3, 3, shape);
        fill(big);
        if (s.full || s.now / 1000 % 2 == 1) shape.setAlpha(60);
        c.drawRect(216, 283, 234, 291, shape);
        c.restore();
    }

    private void reel(Canvas c, float x, float r, State s, int plain, int big, int line) {
        c.save();
        // Whole turns a minute, and a fuller reel turns more slowly.
        if (!s.full) c.rotate((float) (s.now * .006 * Math.round(345 / r) % 360), x, 226);
        stroke(line, 4);
        c.drawCircle(x, 226, 51, shape);
        for (int i = 0; i < 3; i++) {
            c.drawLine(x, 188, x, 175, shape);
            c.rotate(120, x, 226);
        }
        fill(plain);
        c.drawCircle(x, 226, r, shape);
        stroke(line, 1.5f);
        c.drawCircle(x, 226, r - 5, shape);
        fill(big);
        c.drawCircle(x, 226, 17, shape);
        fill(hue.pane);
        for (int i = 0; i < 3; i++) {
            c.drawCircle(x, 216, 4.5f, shape);
            c.rotate(120, x, 226);
        }
        c.restore();
    }

    private void fill(int color) {
        shape.setStyle(Paint.Style.FILL);
        shape.setColor(color);
    }

    private void stroke(int color, float width) {
        shape.setStyle(Paint.Style.STROKE);
        shape.setStrokeWidth(width);
        shape.setColor(color);
    }

    /** A stamp across the reels, which lands within a third of a second. */
    void stamp(Canvas c, int w, int h, String s, long since) {
        float[] at = (w > h ? SIDEWAYS : UPRIGHT).stamp;
        int min = Math.min(w, h);
        float t = Math.min(1, since / 350f);
        float out = 1 - (1 - t) * (1 - t);
        float hw = at[2] * w / 2;
        float hh = min * .1f;
        float in = min * .0155f;
        int alpha = Math.round(255 * out);
        c.save();
        c.translate(at[0] * w, at[1] * h);
        c.rotate(-7);
        c.scale(1.8f - .8f * out, 1.8f - .8f * out);
        fill(hue.text);
        shape.setAlpha(alpha);
        c.drawRect(-hw, -hh, hw, hh, shape);
        stroke(hue.ink, min * .007f);
        shape.setAlpha(alpha);
        c.drawRect(-hw + in, -hh + in, hw - in, hh - in, shape);
        text.setTypeface(solid);
        text.setTextSize(min * .116f);
        text.setColor(hue.ink);
        text.setAlpha(alpha);
        c.drawText(s, 0, -(text.ascent() + text.descent()) / 2, text);
        c.restore();
    }

    void scanlines(Canvas c, int w, int h) {
        measure(w, h);
        c.drawRect(0, 0, w, h, scan);
    }

    /** The wake-up: how far the picture has opened, how dark it is, and until when. */
    private static final int[][] WAKE = {{2, 0, 120}, {26, 70, 200}, {95, 50, 280}, {225, 60, 370}, {225, 215, 450},
        {225, 30, 560}, {225, 170, 630}, {225, 20, 760}, {225, 0, 900}};

    /** The picture snaps open and flickers while dark bands and a bright line roll up it. */
    void warmUp(Canvas c, int w, int h, long since) {
        if (since >= WARM_UP) return;
        band(c, w, h, since, 120, 800, .42f, 0xD6000000);
        band(c, w, h, since, 200, 1000, .33f, 0xAD000000);
        band(c, w, h, since, 80, 900, .011f, hue.pale);
        for (int[] step : WAKE) {
            if (since >= step[2]) continue;
            float open = step[0] / 225f * h / 2;
            fill(step[1] << 24);
            c.drawRect(0, 0, w, h, shape);
            fill(Color.BLACK);
            if (step[0] < 225) {
                c.drawRect(0, 0, w, h / 2f - open, shape);
                c.drawRect(0, h / 2f + open, w, h, shape);
            }
            if (step[0] == 2) {
                fill(hue.pale);
                c.drawRect(.05f * w, .496f * h, .95f * w, .504f * h, shape);
            }
            break;
        }
    }

    private void band(Canvas c, int w, int h, long since, long delay, long lasts, float tall, int color) {
        float t = Math.max(0, Math.min(1, (since - delay) / (float) lasts));
        float y = (1.04f - 1.49f * t) * h;
        fill(color);
        c.drawRect(0, y, w, y + tall * h, shape);
    }
}
