package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Lightweight, resolution-independent TubeBridge launch animation. No video or bitmaps. */
public final class TubeIntroView extends View {
    private static final long REVEAL_DURATION_MS = 1000L;
    private static final long FINAL_HOLD_MS = 2000L;
    private static final String TITLE = "TubeBridge";
    private static final String CREDIT = "Developed by Hamato Yoshi";
    private static final int RED = 0xffff0033;
    private static final float ICON_W = 144f, GAP = 24f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint title = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint credit = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path logo = new Path();
    private final Path play = new Path();
    private final float lockupWidth;
    private ValueAnimator animator;
    private Runnable pendingFinish;
    private float progress;

    public TubeIntroView(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        setContentDescription(TITLE + ". " + CREDIT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextSize(69f);
        credit.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        credit.setTextSize(29f);
        credit.setTextAlign(Paint.Align.CENTER);
        lockupWidth = ICON_W + GAP + title.measureText(TITLE);
        // Match the solid red launcher icon, including its curved sides.
        logo.moveTo(0, -50);
        logo.cubicTo(58, -50, 66, -49, 70, -28);
        logo.cubicTo(73, -14, 73, 14, 70, 28);
        logo.cubicTo(66, 49, 58, 50, 0, 50);
        logo.cubicTo(-58, 50, -66, 49, -70, 28);
        logo.cubicTo(-73, 14, -73, -14, -70, -28);
        logo.cubicTo(-66, -49, -58, -50, 0, -50);
        logo.close();
        play.moveTo(-14, -22); play.lineTo(24, 0); play.lineTo(-14, 22); play.close();
    }

    public void start(Runnable finish) {
        stop();
        setProgress(0f);
        ValueAnimator next = ValueAnimator.ofFloat(0f, 1f);
        animator = next;
        next.setDuration(REVEAL_DURATION_MS);
        next.setInterpolator(new LinearInterpolator());
        next.addUpdateListener(a -> setProgress((float) a.getAnimatedValue()));
        next.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (animator != next) return;
                animator = null;
                setProgress(1f);
                // Keep the final title card still and readable, without rendering animation frames.
                Runnable hold = new Runnable() {
                    @Override public void run() {
                        if (pendingFinish != this) return;
                        pendingFinish = null;
                        finish.run();
                    }
                };
                pendingFinish = hold;
                postDelayed(hold, FINAL_HOLD_MS);
            }
        });
        next.start();
    }

    public void stop() {
        Runnable hold = pendingFinish;
        pendingFinish = null;
        if (hold != null) removeCallbacks(hold);
        ValueAnimator current = animator;
        animator = null;
        if (current != null) {
            current.removeAllListeners();
            current.removeAllUpdateListeners();
            current.cancel();
        }
    }

    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        stop();
        super.onDetachedFromWindow();
    }

    private static float ease(float t, float start, float end) {
        float x = Math.max(0f, Math.min(1f, (t - start) / (end - start)));
        return x * x * (3f - 2f * x);
    }

    private static int alpha(float value) { return Math.round(255 * Math.max(0, Math.min(1, value))); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = Math.min(getWidth() / 960f, getHeight() / 540f);
        float t = progress;
        // Solid logo appears first, then shifts left while the wordmark is revealed.
        float logoAmount = ease(t, 0f, .28f);
        float triangle = ease(t, .12f, .34f);
        float reveal = ease(t, .30f, .72f);
        float creditAmount = ease(t, .58f, 1f);
        float finalCenter = -lockupWidth / 2 + ICON_W / 2;
        float iconScale = .72f + .28f * logoAmount;
        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f - 16 * scale);
        canvas.scale(scale, scale);
        canvas.save();
        canvas.translate(finalCenter * reveal, 0);
        canvas.scale(iconScale, iconScale);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(RED);
        paint.setAlpha(alpha(logoAmount));
        canvas.drawPath(logo, paint);
        paint.setColor(Color.WHITE);
        paint.setAlpha(alpha(triangle));
        canvas.drawPath(play, paint);
        canvas.restore();
        float textX = finalCenter * reveal + ICON_W / 2 + GAP;
        float baseline = -(title.ascent() + title.descent()) / 2;
        if (reveal > 0) {
            canvas.save();
            canvas.clipRect(textX, -66, textX + title.measureText(TITLE) * reveal + 1, 70);
            title.setColor(Color.WHITE);
            title.setAlpha(alpha(reveal));
            canvas.drawText(TITLE, textX, baseline, title);
            canvas.restore();
        }
        if (creditAmount > 0) {
            credit.setColor(0xffe0e0e0);
            credit.setAlpha(alpha(creditAmount));
            canvas.drawText(CREDIT, 0, 105 + 9 * (1 - creditAmount), credit);
        }
        canvas.restore();
    }
}
