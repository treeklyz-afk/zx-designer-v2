package com.zxdesigner.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Movie;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.io.InputStream;

/**
 * Zero-dependency, API 24–35 crash-proof Animated GIF player for ZX Designer.
 * - API 28+ (Android 9–15): native ImageDecoder + AnimatedImageDrawable (smooth & fast).
 * - API 24–27: software-layer android.graphics.Movie fallback.
 * - Respects Settings -> Smooth Animations toggle.
 */
public final class GifView {
    private GifView() {}

    public static View create(Context ctx, String assetPath, ImageView.ScaleType scaleType) {
        boolean animate = ZxPrefs.smoothAnimations(ctx);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                ImageDecoder.Source src = ImageDecoder.createSource(ctx.getAssets(), assetPath);
                Drawable d = ImageDecoder.decodeDrawable(src);
                ImageView iv = new ImageView(ctx);
                iv.setScaleType(scaleType != null ? scaleType : ImageView.ScaleType.FIT_CENTER);
                iv.setImageDrawable(d);
                if (d instanceof AnimatedImageDrawable) {
                    AnimatedImageDrawable aid = (AnimatedImageDrawable) d;
                    aid.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);
                    if (animate) aid.start();
                }
                return iv;
            } catch (Throwable ignored) {
                // Fall through to Movie fallback
            }
        }
        try {
            InputStream is = ctx.getAssets().open(assetPath);
            Movie movie = Movie.decodeStream(is);
            try { is.close(); } catch (Exception ignored) {}
            if (movie != null && movie.duration() > 0) {
                return new LegacyMovieView(ctx, movie, animate);
            }
        } catch (Throwable ignored) {}

        // Safe empty placeholder if device fails to decode GIF
        return new FrameLayout(ctx);
    }

    public static void stop(View v) {
        if (v == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && v instanceof ImageView) {
            Drawable d = ((ImageView) v).getDrawable();
            if (d instanceof AnimatedImageDrawable) {
                try { ((AnimatedImageDrawable) d).stop(); } catch (Exception ignored) {}
            }
        } else if (v instanceof LegacyMovieView) {
            ((LegacyMovieView) v).running = false;
        }
    }

    @SuppressWarnings("deprecation")
    private static final class LegacyMovieView extends View {
        private final Movie movie;
        private long startMs = 0L;
        volatile boolean running;

        LegacyMovieView(Context ctx, Movie movie, boolean animate) {
            super(ctx);
            this.movie = movie;
            this.running = animate;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (movie == null) return;
            long now = SystemClock.uptimeMillis();
            if (startMs == 0L) startMs = now;
            int dur = Math.max(100, movie.duration());
            int relTime = running ? (int) ((now - startMs) % dur) : 0;
            movie.setTime(relTime);
            float sx = movie.width() > 0 ? (float) getWidth() / movie.width() : 1f;
            float sy = movie.height() > 0 ? (float) getHeight() / movie.height() : 1f;
            float scale = Math.min(sx, sy);
            float dx = (getWidth() - movie.width() * scale) / 2f;
            float dy = (getHeight() - movie.height() * scale) / 2f;
            canvas.save();
            canvas.translate(dx, dy);
            canvas.scale(scale, scale);
            movie.draw(canvas, 0, 0);
            canvas.restore();
            if (running) invalidate();
        }
    }
}
