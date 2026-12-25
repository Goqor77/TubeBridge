package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Lightweight, resolution-independent TubeBridge launch animation. No video or bitmaps. */
public final class TubeIntroView extends View {
    private static final long REVEAL_DURATION_MS = 2200L;
    private static final long FINAL_HOLD_MS = 2500L;
    private static final String TITLE = "TubeBridge";
    private static final String CREDIT = "Developed by Hamato Yoshi";
    private static final int RED = 0xffff0033;
    private static final float ICON_W = 136f, ICON_H = 92f, GAP = 23f;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint title = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint credit = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF box = new RectF(-ICON_W / 2, -ICON_H / 2, ICON_W / 2, ICON_H / 2);
    private final Path outline = new Path();
    private final Path partial = new Path();
    private final Path play = new Path();
    private final PathMeasure measure;
    private final LinearGradient fill = new LinearGradient(0, -46, 0, 46,
            0xffff2851, 0xffe50028, Shader.TileMode.CLAMP);
    private final LinearGradient underline = new LinearGradient(-210, 0, 210, 0,
            new int[]{0x00ff0033, 0xffff244b, 0x00ff0033}, null, Shader.TileMode.CLAMP);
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
        credit.setTextSize(25f);
        credit.setTextAlign(Paint.Align.CENTER);
        lockupWidth = ICON_W + GAP + title.measureText(TITLE);
        outline.addRoundRect(box, 25, 25, Path.Direction.CW);
        measure = new PathMeasure(outline, true);
        play.moveTo(-16, -27); play.lineTo(29, 0); play.lineTo(-16, 27); play.close();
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
        float reveal = ease(t, .37f, .73f);
        float fillAmount = ease(t, .21f, .40f);
        float triangle = ease(t, .33f, .45f);
        float trace = ease(t, .02f, .31f);
        float creditAmount = ease(t, .72f, .88f);
        float finalCenter = -lockupWidth / 2 + ICON_W / 2;
        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f - 16 * scale);
        canvas.scale(scale, scale);
        canvas.save();
        canvas.translate(finalCenter * reveal, 0);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.4f);
        paint.setColor(0xff343434);
        paint.setAlpha(alpha((1 - fillAmount) * ease(t, 0f, .08f)));
        canvas.drawPath(outline, paint);
        partial.reset();
        if (trace > 0) {
            measure.getSegment(0, measure.getLength() * trace, partial, true);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 4; i >= 1; i--) {
                paint.setStrokeWidth(2f + i * 5f);
                paint.setColor(RED);
                paint.setAlpha(alpha((.035f + (4 - i) * .021f) * (1 - .80f * fillAmount)));
                canvas.drawPath(partial, paint);
            }
            paint.setColor(0xffff657e);
            paint.setAlpha(alpha(1 - .85f * fillAmount));
            paint.setStrokeWidth(2.2f);
            canvas.drawPath(partial, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(fill);
        paint.setAlpha(alpha(fillAmount));
        canvas.drawRoundRect(box, 25, 25, paint);
        paint.setShader(null);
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
            paint.setShader(underline);
            paint.setAlpha(alpha(.85f * creditAmount));
            canvas.drawRect(-210, 65, 210, 67.5f, paint);
            paint.setShader(null);
            credit.setColor(0xffbbbbbb);
            credit.setAlpha(alpha(creditAmount));
            canvas.drawText(CREDIT, 0, 105, credit);
        }
        canvas.restore();
    }
}
