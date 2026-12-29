package io.github.arunkmr13.chargescreen;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.view.Surface;
import android.view.TextureView;
import android.widget.FrameLayout;
import java.io.File;
import java.io.IOException;

/** Plays one silent video behind the text, filling the screen. */
final class VideoLayer implements TextureView.SurfaceTextureListener {
    static final long LONGEST_PLUG_IN = 15000;

    private final ScreenView screen;
    private TextureView view;
    private MediaPlayer player;
    private Surface surface;
    private File file;
    private boolean once;
    private boolean ready;
    private boolean paused;
    private boolean leaving;

    VideoLayer(ScreenView screen) {
        this.screen = screen;
    }

    /** True while a video is showing or about to. */
    boolean active() {
        return file != null;
    }

    /** Starts a video. With once, it plays through a single time, for the plug-in moment. */
    void play(File file, boolean once) {
        stop();
        this.file = file;
        this.once = once;
        view = new TextureView(screen.getContext());
        view.setOpaque(false);
        view.setAlpha(0);
        view.setSurfaceTextureListener(this);
        screen.addView(view, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        MediaPlayer p = new MediaPlayer();
        player = p;
        try {
            p.setDataSource(file.getPath());
            p.setVolume(0, 0);
            p.setLooping(!once);
            p.setOnErrorListener((m, what, extra) -> {
                if (m == player) fail();
                return true;
            });
            p.setOnPreparedListener(m -> {
                if (m != player) return;
                ready = true;
                if (this.once) screen.plugInLasts(Math.min(LONGEST_PLUG_IN, Math.max(1000, m.getDuration())));
                fit(screen.getWidth(), screen.getHeight());
                begin();
            });
            p.setOnVideoSizeChangedListener((m, w, h) -> fit(screen.getWidth(), screen.getHeight()));
            p.setOnInfoListener((m, what, extra) -> {
                if (m == player && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) view.animate().alpha(1).setDuration(600);
                return false;
            });
            p.prepareAsync();
        } catch (IOException | RuntimeException e) {
            fail();
        }
    }

    private void begin() {
        if (!ready || surface == null || paused) return;
        player.start();
    }

    /** Stops playing while the page is hidden, and carries on afterwards. */
    void pause(boolean pause) {
        paused = pause;
        if (!ready) return;
        if (pause) player.pause();
        else begin();
    }

    private void fail() {
        stop();
        screen.invalidate();
    }

    /** Lets the image underneath show through, then stops. */
    void fadeOut() {
        if (view == null || leaving) return;
        leaving = true;
        TextureView old = view;
        old.animate().alpha(0).setDuration(600).withEndAction(() -> {
            if (view == old) stop();
        });
    }

    void stop() {
        file = null;
        ready = false;
        leaving = false;
        if (player != null) player.release();
        player = null;
        if (surface != null) surface.release();
        surface = null;
        if (view != null) {
            view.animate().cancel();
            view.setSurfaceTextureListener(null);
            screen.removeView(view);
        }
        view = null;
    }

    /** How much to stretch a view-sized picture so that the video covers the screen in its own proportions. */
    static float[] scale(int w, int h, int videoW, int videoH) {
        float s = Math.max((float) w / videoW, (float) h / videoH) * Renderer.OVERSCAN;
        return new float[] {videoW * s / w, videoH * s / h};
    }

    void fit(int w, int h) {
        if (!ready || view == null || w == 0 || h == 0 || player.getVideoWidth() == 0 || player.getVideoHeight() == 0) return;
        float[] s = scale(w, h, player.getVideoWidth(), player.getVideoHeight());
        Matrix m = new Matrix();
        m.setScale(s[0], s[1], w / 2f, h / 2f);
        view.setTransform(m);
    }

    /** A small still for the settings list. Returns null if the video can't be read. */
    static Bitmap firstFrame(File file, int size) {
        try (MediaMetadataRetriever r = new MediaMetadataRetriever()) {
            r.setDataSource(file.getPath());
            return r.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, size * 2, size * 2);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture texture, int w, int h) {
        if (player == null) return;
        surface = new Surface(texture);
        player.setSurface(surface);
        begin();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int w, int h) {
        fit(w, h);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
        if (player != null) player.setSurface(null);
        if (surface != null) surface.release();
        surface = null;
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture texture) {}
}
