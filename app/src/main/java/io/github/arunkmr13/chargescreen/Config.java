package io.github.arunkmr13.chargescreen;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything the user has chosen: images and videos by battery level, and where each piece of text goes. */
final class Config {
    static final int UPRIGHT = 0;
    static final int SIDEWAYS = 1;

    static final int TIME = 0;
    static final int DATE = 1;
    static final int LEVEL = 2;
    static final int LEFT = 3;
    static final String[] TEXT_NAMES = {"Time", "Date", "Battery level", "Time to full"};

    /** Video files are named with this ending, so the kind of file is known without opening it. */
    static final String VIDEO = ".video";

    static boolean isVideo(String file) {
        return file != null && file.endsWith(VIDEO);
    }

    /** An image or video that is used from this battery level upwards. */
    static final class Picture {
        int from;
        String file;

        Picture(int from, String file) {
            this.from = from;
            this.file = file;
        }
    }

    /** One piece of text. x and y are its centre, as a share of the screen; size is a share of the short side. */
    static final class Text {
        boolean on = true;
        float x;
        float y;
        float size;
        int color = 0xFFFFFFFF;

        Text(float x, float y, float size) {
            this.x = x;
            this.y = y;
            this.size = size;
        }
    }

    final List<List<Picture>> pictures = List.of(new ArrayList<>(), new ArrayList<>());
    final String[] plugIn = new String[2];
    final Text[][] texts = {
        {new Text(.5f, .16f, .27f), new Text(.5f, .245f, .055f), new Text(.5f, .82f, .17f), new Text(.5f, .885f, .05f)},
        {new Text(.27f, .36f, .3f), new Text(.27f, .58f, .06f), new Text(.76f, .42f, .24f), new Text(.76f, .58f, .06f)},
    };
    int dim = 0;
    /** The colours of the live display. */
    static final String AMBER = "amber";
    static final String ICE = "ice";
    String colour = AMBER;
    /** Whether the time, date and battery also show over the plug-in picture. */
    boolean plugInText = false;
    /** The user's own mark at the bottom of the live display, or null. */
    String mark;
    /** Whether the mark keeps its own colours instead of the display's. */
    boolean markOwn = false;
    /** Pictures that take turns to visit for a moment when the live display starts, and what they say. */
    final List<String> guests = new ArrayList<>();
    String welcome = "";
    /** Whether new notifications are shown, and whether that includes who they are from and what they say. */
    boolean memos = true;
    boolean memoText = true;
    /** Minutes until the resting view while charging by day, or 0 for only at night and once full. */
    int restAfter = 0;
    /** Turns the backlight down while resting. LCD screens glow even where the picture is black. */
    boolean restDim = false;
    /** Starts the screen saver as soon as the phone is plugged in. */
    boolean onPlugIn = false;
    /** Lines that take turns by the hour, one to a row. */
    String lines = "";
    /** The built-in live display, or else the user's own pictures. */
    boolean live = true;

    /** The image with the highest starting level that has been reached. Below them all, the lowest one is used. */
    String pictureFor(int side, int level) {
        Picture best = null;
        Picture lowest = null;
        for (Picture p : pictures.get(side)) {
            if (p.from <= level && (best == null || p.from > best.from)) best = p;
            if (lowest == null || p.from < lowest.from) lowest = p;
        }
        if (best == null) best = lowest;
        return best == null ? null : best.file;
    }

    private boolean has(int side) {
        return plugIn[side] != null || !pictures.get(side).isEmpty();
    }

    /** True when this way up has no pictures but the other one does, so those are shown turned. */
    boolean turned(int side) {
        return !has(side) && has(1 - side);
    }

    /** Adds an image, replacing any other that starts at the same level. */
    void put(int side, int from, String file) {
        List<Picture> list = pictures.get(side);
        list.removeIf(p -> p.from == from);
        list.add(new Picture(from, file));
        list.sort((a, b) -> a.from - b.from);
    }

    boolean uses(String file) {
        if (file.equals(mark) || guests.contains(file)) return true;
        for (int s = 0; s < 2; s++) {
            if (file.equals(plugIn[s])) return true;
            for (Picture p : pictures.get(s)) if (file.equals(p.file)) return true;
        }
        return false;
    }

    String toJson() {
        try {
            JSONArray sides = new JSONArray();
            for (int s = 0; s < 2; s++) {
                JSONArray pics = new JSONArray();
                for (Picture p : pictures.get(s)) pics.put(new JSONObject().put("from", p.from).put("file", p.file));
                JSONArray words = new JSONArray();
                for (Text t : texts[s]) {
                    words.put(new JSONObject().put("on", t.on).put("x", t.x).put("y", t.y)
                        .put("size", t.size).put("color", t.color));
                }
                sides.put(new JSONObject().put("pictures", pics).put("texts", words).putOpt("plugIn", plugIn[s]));
            }
            return new JSONObject().put("sides", sides).put("dim", dim).put("plugInText", plugInText).put("live", live).putOpt("mark", mark)
                .put("guests", new JSONArray(guests)).put("welcome", welcome).put("lines", lines).put("restAfter", restAfter).put("restDim", restDim).put("colour", colour).put("onPlugIn", onPlugIn).put("markOwn", markOwn)
                .put("memos", memos).put("memoText", memoText).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static Config fromJson(String json) {
        Config c = new Config();
        if (json == null) return c;
        try {
            JSONObject root = new JSONObject(json);
            c.dim = root.optInt("dim", 0);
            c.plugInText = root.optBoolean("plugInText", false);
            c.live = root.optBoolean("live", true);
            if (root.has("mark")) c.mark = root.getString("mark");
            // Up to version 0.8.0 there was only one.
            if (root.has("guest")) c.guests.add(root.getString("guest"));
            JSONArray guests = root.optJSONArray("guests");
            for (int i = 0; guests != null && i < guests.length(); i++) c.guests.add(guests.getString(i));
            c.welcome = root.optString("welcome", "");
            c.restAfter = root.optInt("restAfter", 0);
            c.restDim = root.optBoolean("restDim", false);
            c.markOwn = root.optBoolean("markOwn", false);
            c.onPlugIn = root.optBoolean("onPlugIn", false);
            c.colour = root.optString("colour", AMBER);
            c.lines = root.optString("lines", "");
            c.memos = root.optBoolean("memos", true);
            c.memoText = root.optBoolean("memoText", true);
            JSONArray sides = root.getJSONArray("sides");
            for (int s = 0; s < 2; s++) {
                JSONObject side = sides.getJSONObject(s);
                JSONArray pics = side.getJSONArray("pictures");
                for (int i = 0; i < pics.length(); i++) {
                    c.put(s, pics.getJSONObject(i).getInt("from"), pics.getJSONObject(i).getString("file"));
                }
                if (side.has("plugIn")) c.plugIn[s] = side.getString("plugIn");
                JSONArray words = side.getJSONArray("texts");
                for (int i = 0; i < Math.min(words.length(), c.texts[s].length); i++) {
                    JSONObject w = words.getJSONObject(i);
                    Text t = c.texts[s][i];
                    t.on = w.getBoolean("on");
                    t.x = (float) w.getDouble("x");
                    t.y = (float) w.getDouble("y");
                    t.size = (float) w.getDouble("size");
                    t.color = w.getInt("color");
                }
            }
            return c;
        } catch (JSONException e) {
            return new Config();
        }
    }

    static Config load(Context context) {
        return fromJson(context.getSharedPreferences("config", Context.MODE_PRIVATE).getString("json", null));
    }

    /** Saves the choices, and deletes image files that nothing uses any more. */
    void save(Context context) {
        context.getSharedPreferences("config", Context.MODE_PRIVATE).edit().putString("json", toJson()).apply();
        File[] files = folder(context).listFiles();
        if (files != null) for (File f : files) if (!uses(f.getName())) f.delete();
    }

    /** The guest whose turn it is, or null. Every call moves on to the next one. */
    String nextGuest(Context context) {
        if (guests.isEmpty()) return null;
        SharedPreferences turns = context.getSharedPreferences("turns", Context.MODE_PRIVATE);
        int turn = Math.floorMod(turns.getInt("guest", 0), guests.size());
        turns.edit().putInt("guest", (turn + 1) % guests.size()).apply();
        return guests.get(turn);
    }

    static File folder(Context context) {
        File dir = new File(context.getFilesDir(), "images");
        dir.mkdirs();
        return dir;
    }
}
