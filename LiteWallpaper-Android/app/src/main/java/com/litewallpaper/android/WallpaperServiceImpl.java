package com.litewallpaper.android;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** Live wallpaper renderer for still images, GIFs and local video documents. */
public class WallpaperServiceImpl extends WallpaperService {
    @Override public Engine onCreateEngine() { return new WallpaperEngine(); }

    private class WallpaperEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private Movie movie;
        private Bitmap bitmap;
        private MediaPlayer player;
        private Uri selectedUri;
        private long started;
        private boolean visible;
        private boolean video;
        private SurfaceHolder currentHolder;
        private final Runnable drawTask = new Runnable() {
            @Override public void run() { drawFrame(); }
        };
        private final Runnable rotationTask = new Runnable() {
            @Override public void run() {
                if (!visible) return;
                android.content.SharedPreferences prefs = getSharedPreferences("wallpaper", MODE_PRIVATE);
                if (prefs.getBoolean("rotate", false)) rotateWallpaper();
                handler.postDelayed(this, 30_000L);
            }
        };

        private ArrayList<String> readOrderedLibrary(android.content.SharedPreferences prefs) {
            ArrayList<String> items = new ArrayList<>();
            String json = prefs.getString("library_ordered", null);
            if (json != null) {
                try {
                    org.json.JSONArray array = new org.json.JSONArray(json);
                    for (int i = 0; i < array.length(); i++) {
                        String item = array.optString(i, null);
                        if (item != null && !items.contains(item)) items.add(item);
                    }
                } catch (org.json.JSONException ignored) { }
            }
            if (items.isEmpty()) items.addAll(prefs.getStringSet("library", Collections.<String>emptySet()));
            return items;
        }

        private void rotateWallpaper() {
            android.content.SharedPreferences prefs = getSharedPreferences("wallpaper", MODE_PRIVATE);
            ArrayList<String> items = readOrderedLibrary(prefs);
            if (items.size() < 2) return;
            String current = prefs.getString("uri", null);
            int index = items.indexOf(current);
            int next = index < 0 ? 0 : (index + 1) % items.size();
            String selected = items.get(next);
            if (!selected.equals(current)) {
                prefs.edit().putString("uri", selected).apply();
                loadMedia();
                if (visible && !video) drawFrame();
            }
        }

        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            loadMedia();
            handler.removeCallbacks(rotationTask);
            handler.postDelayed(rotationTask, 30_000L);
        }

        private void loadMedia() {
            releaseMedia();
            String value = getSharedPreferences("wallpaper", MODE_PRIVATE).getString("uri", null);
            if (value == null) return;
            selectedUri = Uri.parse(value);
            String mime = getContentResolver().getType(selectedUri);
            video = mime != null && mime.startsWith("video/");
            if (video) {
                prepareVideo();
                return;
            }
            try (InputStream in = getContentResolver().openInputStream(selectedUri)) {
                if (in == null) return;
                byte[] bytes = readAll(in);
                movie = Movie.decodeByteArray(bytes, 0, bytes.length);
                if (movie == null) bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            } catch (Exception ignored) { }
        }

        private void prepareVideo() {
            try {
                player = new MediaPlayer();
                player.setDataSource(WallpaperServiceImpl.this, selectedUri);
                player.setLooping(true);
                boolean sound = getSharedPreferences("wallpaper", MODE_PRIVATE).getBoolean("sound", false);
                player.setVolume(sound ? 1f : 0f, sound ? 1f : 0f);
                player.setOnPreparedListener(mp -> {
                    try {
                        if (currentHolder != null && currentHolder.getSurface() != null
                                && currentHolder.getSurface().isValid()) {
                            mp.setSurface(currentHolder.getSurface());
                        }
                        boolean crop = getSharedPreferences("wallpaper", MODE_PRIVATE).getBoolean("crop", true);
                        mp.setVideoScalingMode(crop
                                ? MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                                : MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT);
                        if (visible) mp.start();
                    } catch (IllegalStateException ignored) { }
                });
                player.setOnErrorListener((mp, what, extra) -> true);
                player.prepareAsync();
            } catch (Exception e) {
                if (player != null) { player.release(); player = null; }
            }
        }

        private byte[] readAll(InputStream in) throws Exception {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toByteArray();
        }

        private void releaseMedia() {
            handler.removeCallbacks(drawTask);
            if (player != null) {
                try { player.setSurface(null); } catch (Exception ignored) { }
                try { player.release(); } catch (Exception ignored) { }
                player = null;
            }
            if (bitmap != null) { bitmap.recycle(); bitmap = null; }
            movie = null;
            started = 0;
        }

        @Override public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            currentHolder = holder;
            if (video && player != null) {
                try { player.setSurface(holder.getSurface()); } catch (Exception ignored) { }
            }
            if (visible && !video) drawFrame();
        }

        @Override public void onVisibilityChanged(boolean isVisible) {
            visible = isVisible;
            handler.removeCallbacks(rotationTask);
            if (visible) handler.postDelayed(rotationTask, 30_000L);
            if (video && player != null) {
                try {
                    if (visible && !player.isPlaying()) player.start();
                    else if (!visible && player.isPlaying()) player.pause();
                } catch (IllegalStateException ignored) { }
            } else if (visible) {
                drawFrame();
            } else {
                handler.removeCallbacks(drawTask);
            }
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            currentHolder = holder;
            if (video && player != null) {
                try { player.setSurface(holder.getSurface()); } catch (Exception ignored) { }
            } else {
                drawFrame();
            }
        }

        private void drawFrame() {
            if (!visible || video) return;
            SurfaceHolder holder = getSurfaceHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas == null) return;
                canvas.drawColor(0xff101318);
                if (movie != null) {
                    int duration = Math.max(1, movie.duration());
                    if (started == 0) started = System.currentTimeMillis();
                    movie.setTime((int) ((System.currentTimeMillis() - started) % duration));
                    boolean crop = getSharedPreferences("wallpaper", MODE_PRIVATE).getBoolean("crop", true);
                    float sx = (float) canvas.getWidth() / Math.max(1, movie.width());
                    float sy = (float) canvas.getHeight() / Math.max(1, movie.height());
                    float scale = crop ? Math.max(sx, sy) : Math.min(sx, sy);
                    canvas.save();
                    canvas.scale(scale, scale);
                    movie.draw(canvas, (canvas.getWidth() / scale - movie.width()) / 2f,
                            (canvas.getHeight() / scale - movie.height()) / 2f);
                    canvas.restore();
                } else if (bitmap != null) {
                    boolean crop = getSharedPreferences("wallpaper", MODE_PRIVATE).getBoolean("crop", true);
                    float sx = (float) canvas.getWidth() / bitmap.getWidth();
                    float sy = (float) canvas.getHeight() / bitmap.getHeight();
                    float scale = crop ? Math.max(sx, sy) : Math.min(sx, sy);
                    float width = bitmap.getWidth() * scale;
                    float height = bitmap.getHeight() * scale;
                    canvas.drawBitmap(bitmap, null, new android.graphics.RectF(
                            (canvas.getWidth() - width) / 2, (canvas.getHeight() - height) / 2,
                            (canvas.getWidth() + width) / 2, (canvas.getHeight() + height) / 2), null);
                }
            } catch (Exception ignored) {
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas);
            }
            if (movie != null && visible) handler.postDelayed(drawTask, 33);
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            if (player != null) {
                try { player.setSurface(null); } catch (Exception ignored) { }
            }
            currentHolder = null;
            super.onSurfaceDestroyed(holder);
        }

        @Override public void onDestroy() {
            visible = false;
            handler.removeCallbacks(rotationTask);
            releaseMedia();
            super.onDestroy();
        }
    }
}
