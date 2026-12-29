package com.aquatriage.General_Module.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;

import androidx.annotation.Nullable;

/**
 * Interactive square crop view for avatars, WhatsApp-style: the image always
 * covers the whole view and the crop circle always stays fully inside the
 * photo — cropping into the empty background is impossible, so the extracted
 * circle contains nothing but real image pixels. Drag to pan, pinch to zoom;
 * a crosshair and centre dot mark the crop origin.
 */
public class RoundCropView extends android.view.View {

    private Bitmap source;
    private final Matrix transform = new Matrix();
    private final Paint maskPaint = new Paint();
    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final ScaleGestureDetector scaleDetector;
    private final GestureDetector dragDetector;
    private final int touchSlop;
    private float touchDownX;
    private float touchDownY;
    private boolean touchMoved;
    private boolean laidOut;

    public RoundCropView(Context context) {
        this(context, null);
    }

    public RoundCropView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setClickable(true);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        maskPaint.setColor(0xB3000000); // dimmed outside the circle
        maskPaint.setStyle(Paint.Style.FILL);
        circlePaint.setStyle(Paint.Style.STROKE);
        circlePaint.setColor(0xFFFFFFFF);
        circlePaint.setStrokeWidth(3f);
        crossPaint.setColor(0xAAFFFFFF);
        crossPaint.setStyle(Paint.Style.STROKE);
        crossPaint.setStrokeWidth(2f);
        dotPaint.setColor(0xFFFFFFFF);
        dotPaint.setStyle(Paint.Style.FILL);
        scaleDetector = new ScaleGestureDetector(context,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        transform.postScale(detector.getScaleFactor(),
                                detector.getScaleFactor(),
                                detector.getFocusX(), detector.getFocusY());
                        clampTransform();
                        invalidate();
                        return true;
                    }
                });
        dragDetector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onScroll(MotionEvent e1, MotionEvent e2,
                                            float distanceX, float distanceY) {
                        transform.postTranslate(-distanceX, -distanceY);
                        clampTransform();
                        invalidate();
                        return true;
                    }
                });
    }

    @Override
    public boolean performClick() {
                super.performClick();
                return true;
    }

    /** Loads an image file fitted to the view, centred. */
    public void setImageFile(@Nullable String path) {
        if (path == null) {
            return;
        }
        Bitmap decoded = BitmapFactory.decodeFile(path);
        if (decoded != null) {
            setImageBitmap(decoded);
        }
    }

    public void setImageBitmap(@Nullable Bitmap bitmap) {
        source = bitmap;
        laidOut = false; // refit on the next layout pass
        if (source != null && getWidth() > 0 && getHeight() > 0) {
            fitImage();
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (source != null && !laidOut) {
            fitImage();
        }
    }

    /**
     * Initial placement: scale so the image covers the whole view square,
     * centred — the minimum zoom that keeps the circle inside the photo.
     */
    private void fitImage() {
        laidOut = true;
        transform.reset();
        float scale = Math.max(
                (float) getWidth() / source.getWidth(),
                (float) getHeight() / source.getHeight());
        transform.postScale(scale, scale);
        float dx = (getWidth() - source.getWidth() * scale) / 2f;
        float dy = (getHeight() - source.getHeight() * scale) / 2f;
        transform.postTranslate(dx, dy);
        clampTransform();
        invalidate();
    }

    /**
     * The hard constraint: the crop circle (centred, radius cropRadius) must be
     * fully covered by the image — cropping into the empty background is
     * impossible. The image may be smaller than the view, but never smaller
     * than the circle, and its edges may never slide inside the circle.
     */
    private void clampTransform() {
        if (source == null) {
            return;
        }
        float[] values = new float[9];
        transform.getValues(values);
        float scale = values[Matrix.MSCALE_X];
        float r = cropRadius();
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;

        // Zoom: the scaled image must at least cover the circle's diameter
        float minScale = Math.max(2 * r / source.getWidth(), 2 * r / source.getHeight());
        if (scale < minScale) {
            scale = minScale;
        }

        // Pan: image edges must never enter the circle. The image may extend
        // past the view; the circle must always sit fully on image pixels.
        float scaledW = source.getWidth() * scale;
        float scaledH = source.getHeight() * scale;
        float minX = cx + r - scaledW; // right edge of image >= cx + r
        float maxX = cx - r;           // left edge of image <= cx - r
        float minY = cy + r - scaledH;
        float maxY = cy - r;
        values[Matrix.MTRANS_X] = Math.max(minX, Math.min(maxX, values[Matrix.MTRANS_X]));
        values[Matrix.MTRANS_Y] = Math.max(minY, Math.min(maxY, values[Matrix.MTRANS_Y]));
        values[Matrix.MSCALE_X] = scale;
        values[Matrix.MSCALE_Y] = scale;
        transform.setValues(values);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touchDownX = event.getX();
            touchDownY = event.getY();
            touchMoved = false;
        } else if (action == MotionEvent.ACTION_MOVE) {
            float deltaX = event.getX() - touchDownX;
            float deltaY = event.getY() - touchDownY;
            touchMoved |= deltaX * deltaX + deltaY * deltaY > touchSlop * touchSlop;
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            touchMoved = true;
        }
        boolean isClick = action == MotionEvent.ACTION_UP
                && !touchMoved && !scaleDetector.isInProgress();
        boolean scaled = scaleDetector.onTouchEvent(event);
        boolean dragged = dragDetector.onTouchEvent(event);
        boolean handledByView = super.onTouchEvent(event);
        if (isClick && !handledByView) {
            performClick();
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touchMoved = false;
        }
        return isClick || scaled || dragged || handledByView;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (source == null) {
            return;
        }
        canvas.drawBitmap(source, transform, null);
        // Dim everything outside the crop circle
        Path outside = new Path();
        outside.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
        outside.addCircle(getWidth() / 2f, getHeight() / 2f,
                cropRadius(), Path.Direction.CCW);
        canvas.drawPath(outside, maskPaint);
        // Circle outline + crosshair + centre dot
        float r = cropRadius();
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        canvas.drawCircle(cx, cy, r, circlePaint);
        canvas.drawLine(cx - r, cy, cx + r, cy, crossPaint);
        canvas.drawLine(cx, cy - r, cx, cy + r, crossPaint);
        canvas.drawCircle(cx, cy, 6f, dotPaint);
    }

    private float cropRadius() {
        return Math.min(getWidth(), getHeight()) / 2f * 0.8f;
    }

    /** Extracts the masked circle as a square bitmap (transparent corners). */
    @Nullable
    public Bitmap cropCircle(int outputSize) {
        if (source == null || outputSize <= 0) {
            return null;
        }
        float r = cropRadius();
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        // The circle is centred in the VIEW: sample the image around (cx, cy).
        // Inverse-map the circle's bounding box from view space into image space.
        Matrix inverse = new Matrix();
        if (!transform.invert(inverse)) {
            return null;
        }
        RectF dstBounds = new RectF(cx - r, cy - r, cx + r, cy + r);
        RectF srcBounds = new RectF();
        inverse.mapRect(srcBounds, dstBounds);
        if (srcBounds.width() <= 0 || srcBounds.height() <= 0) {
            return null;
        }

        Bitmap out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setFilterBitmap(true);
        // Draw the image so that srcBounds fills the whole output square
        android.graphics.Rect src = new android.graphics.Rect();
        srcBounds.round(src);
        canvas.drawBitmap(source, src, new RectF(0, 0, outputSize, outputSize), paint);

        // Punch out the corners: mask everything outside the output circle
        Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
        clear.setXfermode(new android.graphics.PorterDuffXfermode(
                android.graphics.PorterDuff.Mode.CLEAR));
        Path outside = new Path();
        outside.addRect(0, 0, outputSize, outputSize, Path.Direction.CW);
        outside.addCircle(outputSize / 2f, outputSize / 2f, outputSize / 2f,
                Path.Direction.CCW);
        canvas.drawPath(outside, clear);
        return out;
    }
}
