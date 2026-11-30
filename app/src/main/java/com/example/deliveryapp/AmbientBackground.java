package com.example.deliveryapp;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;

/** Visual-only, lifecycle-aware ambient background. No input or data handling. */
final class AmbientBackground extends Drawable {
    // Six luminous colourways. Only the page backdrop changes; all cards,
    // controls, photos, shadows and foreground colours remain independent.
    private static final int[] BACKDROP_COLORS = {
        0xFFFFDCC3, // sunrise peach
        0xFFFFEDAA, // honey gold
        0xFFCEEFDD, // fresh mint
        0xFFD2E7FF, // sky blue
        0xFFE5D8FA, // soft lavender
        0xFFFAD3E3  // rose pink
    };
    private static final int[] ACCENT_COLORS = {
        0x38FF9A55, 0x38FFBD36, 0x3858CFA0,
        0x3869AAFA, 0x38AD83EE, 0x38F27BAA
    };
    private static final double TAU = 2.0 * Math.PI;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Matrix matrix = new Matrix();
    // Cached shaders: no new gradient objects are allocated on animation frames.
    private final RadialGradient[] accents = createAccents();
    private final RadialGradient highlight = glow(0xA0FFFFFF);
    private final RadialGradient softLight = glow(0x70FFFFFF);
    private float phase = 0f;
    private final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);

    private static RadialGradient glow(int color) {
        return new RadialGradient(0f, 0f, 1f,
            new int[]{color, color & 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
    }

    private static RadialGradient[] createAccents() {
        RadialGradient[] gradients = new RadialGradient[ACCENT_COLORS.length];
        for (int i = 0; i < gradients.length; i++) {
            gradients[i] = glow(ACCENT_COLORS[i]);
        }
        return gradients;
    }

    private AmbientBackground() {
        animator.setDuration(30000L);
        animator.setInterpolator(new LinearInterpolator());
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.addUpdateListener(a -> {
            phase = (float) a.getAnimatedValue();
            invalidateSelf();
        });
    }

    static void install(AppCompatActivity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        AmbientBackground background = new AmbientBackground();
        content.getChildAt(0).setBackground(background);
        activity.getLifecycle().addObserver((LifecycleEventObserver) (source, event) -> {
            if (event == Lifecycle.Event.ON_RESUME) {
                if (ValueAnimator.areAnimatorsEnabled() && !background.animator.isStarted()) {
                    background.animator.start();
                }
            } else if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_DESTROY) {
                background.animator.cancel();
            }
        });
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        paint.setShader(null);
        paint.setColor(backdropColor(phase));
        canvas.drawRect(b, paint);
        double angle = phase * TAU;
        float radius = Math.max(w * 1.0f, h * 0.55f);
        float position = (phase % 1f) * BACKDROP_COLORS.length;
        int index = (int) position;
        float mix = position - index;
        mix = mix * mix * (3f - 2f * mix);
        float x = (float)(0.88 + 0.19 * Math.cos(angle));
        float y = (float)(0.65 + 0.20 * Math.sin(angle));
        // The accent glow follows the active colourway, instead of adding
        // the same warm tint to blue, mint and lavender backgrounds.
        drawGlow(canvas, b, accents[index], x, y, radius,
            Math.round(255f * (1f - mix)));
        drawGlow(canvas, b, accents[(index + 1) % accents.length],
            x, y, radius, Math.round(255f * mix));
        drawGlow(canvas, b, highlight,
            (float)(0.10 + 0.22 * Math.sin(angle)),
            (float)(0.15 + 0.10 * Math.cos(angle)), radius, 255);
        drawGlow(canvas, b, softLight,
            (float)(0.20 + 0.20 * Math.cos(angle + 1.0)),
            (float)(0.96 + 0.10 * Math.sin(angle + 1.0)), radius * 0.8f, 255);
        paint.setShader(null);
    }

    /** Smooth interpolation between consecutive pastel colours, including the loop seam. */
    private static int backdropColor(float phase) {
        float position = (phase % 1f) * BACKDROP_COLORS.length;
        int index = (int) position;
        float t = position - index;
        t = t * t * (3f - 2f * t); // ease in and out at each colour stop
        int from = BACKDROP_COLORS[index];
        int to = BACKDROP_COLORS[(index + 1) % BACKDROP_COLORS.length];
        return Color.rgb(
            Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t),
            Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t),
            Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t));
    }

    private void drawGlow(Canvas canvas, Rect b, RadialGradient gradient,
                          float x, float y, float radius, int opacity) {
        if (opacity <= 0) return;
        matrix.setScale(radius, radius);
        matrix.postTranslate(b.left + x * b.width(), b.top + y * b.height());
        gradient.setLocalMatrix(matrix);
        paint.setColor(Color.WHITE);
        paint.setShader(gradient);
        paint.setAlpha(opacity);
        canvas.drawRect(b, paint);
        paint.setAlpha(255);
    }

    @Override public void setAlpha(int alpha) { /* Always opaque page background. */ }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
