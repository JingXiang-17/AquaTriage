package com.aquatriage.module2_priority;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.aquatriage.R;
import com.google.android.material.card.MaterialCardView;

public final class QueueSkeletonCardView extends MaterialCardView {
    private final Paint sweepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path cardClipPath = new Path();
    private ValueAnimator animator;
    private float sweepFraction;
    private float sweepWidth;
    private float cardRadius;

    public QueueSkeletonCardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        cardRadius = getResources().getDimension(R.dimen.radius_card);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        sweepWidth = width * 0.6f;
        if (sweepWidth > 0f) {
            int surface = androidx.core.content.ContextCompat.getColor(
                    getContext(), R.color.aqua_surface);
            int highlight = ColorUtils.setAlphaComponent(surface, 180);
            sweepPaint.setShader(new LinearGradient(0f, 0f, sweepWidth, 0f,
                    new int[]{Color.TRANSPARENT, highlight, Color.TRANSPARENT},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        }
        cardClipPath.reset();
        cardClipPath.addRoundRect(new RectF(0f, 0f, width, height),
                cardRadius, cardRadius, Path.Direction.CW);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (sweepWidth <= 0f || getHeight() == 0) {
            return;
        }
        float x = sweepFraction * (getWidth() + sweepWidth) - sweepWidth;
        int save = canvas.save();
        canvas.clipPath(cardClipPath);
        canvas.translate(x, 0f);
        canvas.drawRoundRect(0f, 0f, sweepWidth, getHeight(),
                cardRadius, cardRadius, sweepPaint);
        canvas.restoreToCount(save);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimation();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateAnimation();
    }

    private void updateAnimation() {
        if (isShown() && ValueAnimator.areAnimatorsEnabled()) {
            startAnimation();
        } else {
            stopAnimation();
        }
    }

    private void startAnimation() {
        if (animator != null) {
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(650);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(valueAnimator -> {
            sweepFraction = (float) valueAnimator.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    private void stopAnimation() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }
}
