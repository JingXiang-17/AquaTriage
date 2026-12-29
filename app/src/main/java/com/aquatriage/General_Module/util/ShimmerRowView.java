package com.aquatriage.General_Module.util;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.aquatriage.R;

/**
 * Skeleton loading row that mirrors a card layout (title + status pill +
 * three text lines) with a left-to-right highlight sweep, like modern apps.
 * Drop any number of these into a container while loading; they self-animate.
 */
public class ShimmerRowView extends View {

    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator animator;
    private float sweepFraction;

    public ShimmerRowView(Context context) {
        this(context, null);
    }

    public ShimmerRowView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        blockPaint.setColor(0xFFD9DFE7); // darker base: sweep must be visible
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Fixed skeleton height: custom Views with wrap_content measure 0px
        // without an explicit onMeasure, which made the shimmer invisible.
        int height = (int) (160 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(
                MeasureSpec.getSize(widthMeasureSpec) == 0
                        ? getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec)
                        : MeasureSpec.getSize(widthMeasureSpec),
                height);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator = ValueAnimator.ofFloat(-1f, 2f);
        animator.setDuration(1300);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            sweepFraction = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        // Card background
        canvas.drawRoundRect(0, 0, w, h, 24f, 24f, blockPaint);

        // Skeleton blocks mirroring the queue/report card structure
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        int inner = w - 2 * pad;
        drawBlock(canvas, pad, pad, inner * 0.55f, 18);
        drawBlock(canvas, w - pad - 72, pad, 72, 24);
        drawBlock(canvas, pad, pad + 34, inner * 0.5f, 14);
        drawBlock(canvas, pad, pad + 56, inner * 0.42f, 14);
        drawBlock(canvas, pad, pad + 78, inner * 0.34f, 14);

        // Left-to-right highlight sweep across the whole card
        float sweepW = w * 0.6f;
        float x = sweepFraction * (w + sweepW) - sweepW;
        if (sweepPaint.getShader() == null) {
            sweepPaint.setShader(new LinearGradient(0, 0, sweepW, 0,
                    new int[]{0x00FFFFFF, 0xB3FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        }
        canvas.save();
        canvas.clipRect(0, 0, w, h);
        canvas.translate(x, 0);
        canvas.drawRoundRect(0, 0, sweepW, h, 24f, 24f, sweepPaint);
        canvas.restore();
    }

    private void drawBlock(Canvas canvas, float left, float top, float width, float height) {
        canvas.drawRoundRect(left, top, left + width, top + height, 8f, 8f, blockPaint);
    }
}
