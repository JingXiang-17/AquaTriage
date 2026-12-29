package com.aquatriage.General_Module.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;

import androidx.annotation.NonNull;

import org.osmdroid.views.MapView;

public final class AccessibleMapView extends MapView {
    private final int touchSlop;
    private float downX;
    private float downY;
    private boolean moved;

    public AccessibleMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    @Override
    public boolean dispatchTouchEvent(@NonNull MotionEvent event) {
        ViewParent parent = getParent();
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            moved = false;
        } else if (action == MotionEvent.ACTION_MOVE) {
            float deltaX = event.getX() - downX;
            float deltaY = event.getY() - downY;
            moved |= deltaX * deltaX + deltaY * deltaY > touchSlop * touchSlop;
        } else if (action == MotionEvent.ACTION_POINTER_DOWN
                || action == MotionEvent.ACTION_CANCEL) {
            moved = true;
        }

        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(
                    action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL);
        }

        boolean isClick = action == MotionEvent.ACTION_UP && !moved;
        boolean handled = super.dispatchTouchEvent(event);
        if (isClick) {
            performClick();
        }
        return handled;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
