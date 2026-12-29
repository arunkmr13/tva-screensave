package io.github.arunkmr13.chargescreen;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Choose images and videos, set the levels they start at, and place the text. */
public final class SettingsActivity extends Activity {
    private static final int PICK = 1;
    private static final int PLUG_IN = -1;
    private static final int MARK = -2;
    private static final int GUEST = -3;

    private Config config;
    private EditorView preview;
    private LiveView sample;
    private TextView hint;
    private LinearLayout mark;
    private LinearLayout images;
    private LinearLayout texts;
    private int side = Config.UPRIGHT;
    /** The level the image being picked is for, PLUG_IN, MARK or GUEST. Kept if Android restarts the page meanwhile. */
    private int pickFor;
    private final ExecutorService copier = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        config = Config.load(this);
        if (state != null) {
            side = state.getInt("side");
            pickFor = state.getInt("pickFor");
        }

        LinearLayout page = column();
        int gap = dp(20);
        page.setPadding(gap, gap, gap, gap * 2);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsets.CONSUMED;
        });

        TextView title = label(getString(R.string.app_name), 28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        page.addView(title);

        RadioGroup turn = new RadioGroup(this);
        turn.setOrientation(LinearLayout.HORIZONTAL);
        for (String name : new String[] {"Upright", "Sideways"}) {
            RadioButton b = new RadioButton(this);
            b.setText(name);
            b.setTextSize(16);
            b.setId(turn.getChildCount() + 1);
            b.setMinHeight(dp(48));
            b.setPadding(dp(4), 0, dp(24), 0);
            turn.addView(b);
        }
        turn.check(side + 1);
        turn.setOnCheckedChangeListener((g, id) -> {
            side = id - 1;
            preview.fakeSide = side;
            preview.requestLayout();
            sample.fakeSide = side;
            sample.requestLayout();
            preview.refresh();
            fill();
        });
        page.addView(turn);

        preview = new EditorView(this, config, this::save);
        preview.fakeSide = side;
        LinearLayout.LayoutParams middle = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        middle.gravity = Gravity.CENTER_HORIZONTAL;
        middle.topMargin = dp(8);
        page.addView(preview, middle);
        sample = new LiveView(this, config);
        sample.fakeLevel = preview.fakeLevel;
        sample.fakeSide = side;
        sample.setContentDescription("Preview of the live display.");
        page.addView(sample, middle);
        hint = note("Drag the text to move it.");
        page.addView(hint);
        page.addView(slider("Try a battery level", 0, 100, preview.fakeLevel, "%", v -> {
            preview.fakeLevel = v;
            preview.refresh();
            sample.fakeLevel = v;
            sample.invalidate();
        }));

        Switch own = new Switch(this);
        own.setText("Use my own pictures");
        own.setTextSize(17);
        own.setMinHeight(dp(48));
        own.setChecked(!config.live);
        own.setOnCheckedChangeListener((v, on) -> {
            config.live = !on;
            save();
            fill();
        });
        page.addView(own);

        mark = column();
        page.addView(mark);
        images = column();
        page.addView(images);
        texts = column();
        page.addView(texts);

        page.addView(heading("Brightness"));
        page.addView(slider("Darken the picture", 0, 80, config.dim, "%", v -> {
            config.dim = v;
            save();
        }));

        page.addView(heading("Turn it on"));
        page.addView(button("Preview full screen", () -> startActivity(new Intent(this, PreviewActivity.class))));
        page.addView(button("Open Android's screen saver settings", this::openSystemSettings));
        page.addView(heading("Credits"));
        page.addView(note("Font: VT323 by The VT323 Project Authors, under the SIL Open Font License 1.1. The outline and thinner digits are derived from it."));
        page.addView(note("Pictures and lines that you add belong to their makers. The project's CREDITS.md names the ones used so far."));

        setContentView(scroll);
        fill();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("side", side);
        out.putInt("pickFor", pickFor);
    }

    private void openSystemSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
        } catch (RuntimeException e) {
            toast("Open Settings and search for Screen saver.");
        }
    }

    private void openAccess() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, MemoService.class).flattenToString()));
        } catch (RuntimeException e) {
            toast("Open Settings and search for Notification access.");
        }
    }

    private void openOverlay() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", getPackageName(), null)));
        } catch (RuntimeException e) {
            toast("Open Settings and search for Display over other apps.");
        }
    }

    /** The access button goes away once access is allowed. */
    @Override
    protected void onRestart() {
        super.onRestart();
        fill();
    }

    private void save() {
        config.save(this);
        preview.refresh();
        sample.invalidate();
    }

    /** Draws the image and text lists for the chosen orientation. */
    private void fill() {
        int pictures = config.live ? View.GONE : View.VISIBLE;
        for (View v : new View[] {preview, hint, images, texts}) v.setVisibility(pictures);
        sample.setVisibility(config.live ? View.VISIBLE : View.GONE);
        mark.setVisibility(config.live ? View.VISIBLE : View.GONE);
        mark.removeAllViews();
        mark.addView(heading("Colours"));
        mark.addView(toggle("Ice blue instead of amber", Config.ICE.equals(config.colour), on -> {
            config.colour = on ? Config.ICE : Config.AMBER;
            sample.invalidate();
        }));
        mark.addView(note("Guest pictures keep their own colours, and so can your mark. A low battery is always red."));
        mark.addView(heading("Notifications"));
        mark.addView(note("A guest brings each new notification for 8 seconds, and the line under the date counts the ones waiting. Silent notifications and those held back by Do Not Disturb are left out. At night only the count shows. While the phone is locked, private messages follow your lock screen's setting."));
        if (!MemoService.allowed(this)) {
            mark.addView(note("Android asks you to allow this first. The app never saves or sends your notifications."));
            mark.addView(button("Allow notification access", this::openAccess));
        }
        mark.addView(toggle("Show new notifications", config.memos, on -> config.memos = on));
        mark.addView(toggle("Show who they're from and what they say", config.memoText, on -> config.memoText = on));
        mark.addView(heading("Plugging in"));
        mark.addView(toggle("Start as soon as I plug in", config.onPlugIn, on -> {
            config.onPlugIn = on;
            // After the switch has finished moving.
            mark.post(this::fill);
        }));
        mark.addView(note("Android itself waits until the screen times out. This opens the charging screen right away, over the lock screen too. It never opens over a call. A touch or the power button closes it."));
        if (config.onPlugIn && !MemoService.allowed(this)) {
            mark.addView(note("This also needs notification access, because Android tells only running apps about the charger."));
        }
        if (config.onPlugIn && !Settings.canDrawOverlays(this)) {
            mark.addView(note("Android asks you to let the app display over other apps, so that it can start by itself."));
            mark.addView(button("Allow display over other apps", this::openOverlay));
        }
        mark.addView(heading("Rest mode"));
        mark.addView(note("A black screen with only the outlined time, the battery level and a few dim lamps. It always comes on at night, from 11 pm to 6 am, and a minute after the battery is full. It can also come on while charging by day."));
        mark.addView(slider("Rest by day after, 0 for never", 0, 30, config.restAfter, " min", v -> {
            config.restAfter = v;
            save();
        }));
        mark.addView(toggle("Turn the screen down while resting", config.restDim, on -> config.restDim = on));
        mark.addView(note("For LCD screens, which glow even where the picture is black."));
        mark.addView(heading("Mark at the bottom"));
        if (config.mark == null) {
            mark.addView(note("Optional. Choose a PNG with a clear background. It takes the colour of the display, or keeps its own."));
            mark.addView(button("Add a mark", () -> pick(MARK)));
        } else {
            mark.addView(imageRow("Mark", config.mark, () -> pick(MARK), () -> {
                config.mark = null;
                save();
                sample.loadPictures();
                fill();
            }));
            mark.addView(toggle("Keep the mark's own colours", config.markOwn, on -> config.markOwn = on));
        }
        mark.addView(heading("Lines that change every hour"));
        mark.addView(note("Optional. Write one on each row, and they take turns."));
        mark.addView(writing("Your lines", config.lines, s -> config.lines = s));
        mark.addView(heading("Guests"));
        mark.addView(note("Optional. One of these pictures visits for 9 seconds when the screen saver starts or you plug in, and they take turns. Choose PNGs with a clear background."));
        for (String g : config.guests) {
            mark.addView(guestRow(g));
        }
        mark.addView(button("Add a guest", () -> pick(GUEST)));
        if (!config.guests.isEmpty()) mark.addView(writing("What they say", config.welcome, t -> config.welcome = t));
        images.removeAllViews();
        images.addView(heading(side == Config.UPRIGHT ? "Upright pictures" : "Sideways pictures"));
        if (config.pictures.get(side).isEmpty()) {
            images.addView(note(side == Config.UPRIGHT
                ? "None yet. Best size: 1080 by 2424 pixels. Images: PNG, JPEG or WebP. Videos: MP4, which loop without sound."
                : "None yet. Best size: 2424 by 1080 pixels. Images: PNG, JPEG or WebP. Videos: MP4, which loop without sound."));
        }
        for (Config.Picture p : config.pictures.get(side)) {
            images.addView(imageRow("From " + p.from + "%", p.file, () -> pick(p.from), () -> {
                config.pictures.get(side).remove(p);
                save();
                fill();
            }));
        }
        images.addView(button("Add an image or video", this::askLevel));
        images.addView(heading("Plug-in picture"));
        images.addView(note("Optional. It shows when the screen saver starts, or when you plug in while it is showing. An image stays for 4 seconds. A video plays once, up to 15 seconds."));
        if (config.plugIn[side] == null) {
            images.addView(button("Add a plug-in image or video", () -> pick(PLUG_IN)));
        } else {
            images.addView(imageRow("Plug-in", config.plugIn[side], () -> pick(PLUG_IN), () -> {
                config.plugIn[side] = null;
                save();
                fill();
            }));
            Switch over = new Switch(this);
            over.setText("Show the text over it");
            over.setTextSize(17);
            over.setMinHeight(dp(48));
            over.setChecked(config.plugInText);
            over.setOnCheckedChangeListener((v, on) -> {
                config.plugInText = on;
                save();
            });
            images.addView(over);
        }

        texts.removeAllViews();
        texts.addView(heading("Text"));
        for (int i = 0; i < Config.TEXT_NAMES.length; i++) {
            Config.Text t = config.texts[side][i];
            Switch s = new Switch(this);
            s.setText(Config.TEXT_NAMES[i]);
            s.setTextSize(17);
            s.setMinHeight(dp(48));
            s.setChecked(t.on);
            texts.addView(s);
            LinearLayout more = column();
            more.setVisibility(t.on ? View.VISIBLE : View.GONE);
            more.addView(slider(Config.TEXT_NAMES[i] + " size", 3, 60, Math.round(t.size * 100), "", v -> {
                t.size = v / 100f;
                save();
            }));
            Button color = button("", null);
            showColor(color, t.color);
            color.setOnClickListener(v -> askColor(t, color));
            more.addView(color);
            texts.addView(more);
            s.setOnCheckedChangeListener((b, on) -> {
                t.on = on;
                more.setVisibility(on ? View.VISIBLE : View.GONE);
                save();
            });
        }
    }

    private void askLevel() {
        NumberPicker n = new NumberPicker(this);
        n.setMinValue(0);
        n.setMaxValue(100);
        n.setWrapSelectorWheel(false);
        int count = config.pictures.get(side).size();
        n.setValue(count == 0 ? 0 : Math.min(100, config.pictures.get(side).get(count - 1).from + 25));
        new AlertDialog.Builder(this)
            .setTitle("Show it from which battery level?")
            .setView(n)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Choose", (d, w) -> {
                n.clearFocus();
                pick(n.getValue());
            })
            .show();
    }

    private void askColor(Config.Text t, Button button) {
        EditText hex = new EditText(this);
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        hex.setText(hex(t.color));
        hex.setSelectAllOnFocus(true);
        hex.setContentDescription("Colour code");
        new AlertDialog.Builder(this)
            .setTitle("Colour code, such as #FFCC00")
            .setView(hex)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Use", (d, w) -> {
                Integer c = parseColor(hex.getText().toString());
                if (c == null) {
                    toast("That isn't a colour code. Use # and six letters or digits.");
                    return;
                }
                t.color = c;
                showColor(button, c);
                save();
            })
            .show();
    }

    static Integer parseColor(String s) {
        s = s.trim();
        if (!s.startsWith("#")) s = "#" + s;
        return s.matches("#[0-9a-fA-F]{6}") ? Integer.valueOf(Color.parseColor(s)) : null;
    }

    static String hex(int color) {
        return String.format("#%06X", color & 0xFFFFFF);
    }

    private void showColor(Button b, int color) {
        b.setText("Colour " + hex(color));
    }

    private void pick(int forLevel) {
        pickFor = forLevel;
        startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES), PICK);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        int level = pickFor;
        int to = side;
        // Recordings can be large, so the copy runs in the background.
        copier.execute(() -> {
            File copy = copy(uri);
            runOnUiThread(() -> use(copy, level, to));
        });
    }

    private void use(File copy, int level, int to) {
        if (isDestroyed()) {
            if (copy != null) copy.delete();
            return;
        }
        if (copy == null || !copy.renameTo(new File(Config.folder(this), copy.getName()))) {
            toast("That file couldn't be opened. Try a PNG, JPEG or WebP image, or an MP4 video.");
            return;
        }
        if (level == MARK) config.mark = copy.getName();
        else if (level == GUEST) config.guests.add(copy.getName());
        else if (level == PLUG_IN) config.plugIn[to] = copy.getName();
        else config.put(to, level, copy.getName());
        save();
        sample.loadPictures();
        fill();
    }

    @Override
    protected void onDestroy() {
        copier.shutdown();
        super.onDestroy();
    }

    /** Keeps the app's own copy, so the screen saver still works if the original is moved or deleted. */
    private File copy(Uri uri) {
        String type = getContentResolver().getType(uri);
        boolean video = type != null && type.startsWith("video/");
        File file = new File(getCacheDir(), UUID.randomUUID() + (video ? Config.VIDEO : ""));
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            Files.copy(in, file.toPath());
        } catch (IOException | RuntimeException e) {
            file.delete();
            return null;
        }
        if (thumbnail(file, 64) == null) {
            file.delete();
            return null;
        }
        return file;
    }

    static Bitmap thumbnail(File file, int size) {
        return Config.isVideo(file.getName()) ? VideoLayer.firstFrame(file, size) : ScreenView.read(file, size);
    }

    // ---- small building blocks ----

    private View guestRow(String file) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView thumb = new ImageView(this);
        Bitmap b = thumbnail(new File(Config.folder(this), file), dp(56));
        if (b != null) thumb.setImageBitmap(b);
        row.addView(thumb, new LinearLayout.LayoutParams(dp(56), dp(56)));
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        row.addView(button("Remove", () -> {
            config.guests.remove(file);
            save();
            fill();
        }), wrap());
        return row;
    }

    private View imageRow(String title, String file, Runnable change, Runnable remove) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        ImageView thumb = new ImageView(this);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap b = thumbnail(new File(Config.folder(this), file), dp(56));
        if (b != null) thumb.setImageBitmap(b);
        row.addView(thumb, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView name = label(title, 17);
        name.setPadding(dp(14), 0, 0, 0);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(button("Change", change), wrap());
        row.addView(button("Remove", remove), wrap());
        return row;
    }

    private Switch toggle(String name, boolean on, Consumer<Boolean> changed) {
        Switch s = new Switch(this);
        s.setText(name);
        s.setTextSize(17);
        s.setMinHeight(dp(48));
        s.setChecked(on);
        s.setOnCheckedChangeListener((v, now) -> {
            changed.accept(now);
            save();
        });
        return s;
    }

    private EditText writing(String name, String value, Consumer<String> changed) {
        EditText text = new EditText(this);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setText(value);
        text.setHint(name);
        text.setTextSize(16);
        text.setMinHeight(dp(48));
        text.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                changed.accept(s.toString());
                save();
            }
        });
        return text;
    }

    private View slider(String name, int min, int max, int value, String unit, IntConsumer changed) {
        LinearLayout box = column();
        TextView text = label(name + ": " + value + unit, 15);
        text.setPadding(0, dp(8), 0, 0);
        SeekBar bar = new SeekBar(this);
        bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(value);
        bar.setMinimumHeight(dp(48));
        bar.setContentDescription(name);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (!user) return;
                text.setText(name + ": " + v + unit);
                changed.accept(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {}

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });
        box.addView(text);
        box.addView(bar);
        return box;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private TextView label(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        return t;
    }

    private TextView heading(String s) {
        TextView t = label(s, 20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(28), 0, dp(4));
        t.setAccessibilityHeading(true);
        return t;
    }

    private TextView note(String s) {
        TextView t = label(s, 14);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private Button button(String s, Runnable run) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        if (run != null) b.setOnClickListener(v -> run.run());
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
