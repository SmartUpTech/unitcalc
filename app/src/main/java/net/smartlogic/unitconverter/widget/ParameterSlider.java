package net.smartlogic.unitconverter.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.theme.AppearanceTypography;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.math.BigDecimal;
import java.util.Collections;

/**
 * Shared flat slider tinted only by theme roles. It keeps the exact value it was given, so typed
 * values outside the scale pin the thumb without being changed.
 */
public final class ParameterSlider extends View {
    public interface Listener {
        /** A value chosen by dragging, tapping, keys or accessibility actions. */
        void onValue(BigDecimal value);
        default void onTracking(boolean tracking) { }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int touchSlop;
    private SliderScale scale = SliderScale.parse(new String[]{"0", "1:1"});
    private BigDecimal value;
    private String valueText = "", minText = "", maxText = "";
    private boolean captions = true, tracking;
    private float downX;
    private Listener listener;
    private Bubble bubble;

    public ParameterSlider(Context context, @Nullable AttributeSet attributes) {
        super(context, attributes);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setListener(Listener listener) { this.listener = listener; }
    public SliderScale scale() { return scale; }
    public BigDecimal value() { return value; }
    public boolean isTracking() { return tracking; }

    public void setScale(SliderScale scale, String minText, String maxText) {
        this.scale = scale;
        this.minText = minText;
        this.maxText = maxText;
        invalidate();
    }

    /** Null represents an empty field: the thumb rests at the minimum. */
    public void setValue(@Nullable BigDecimal value, String text) {
        this.value = value;
        valueText = text;
        setStateDescriptionCompat(text);
        updateBubble();
        invalidate();
    }

    /** Captions are the first thing reclaimed when vertical space is short. */
    public void setCaptionsVisible(boolean visible) {
        if (captions == visible) return;
        captions = visible;
        requestLayout();
        invalidate();
    }

    private void setStateDescriptionCompat(String text) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) setStateDescription(text);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int height = dim(R.dimen.converter_touch_target);
        if (captions) height = Math.max(height, Math.round(trackCenterWithCaptions()
                + dim(R.dimen.finance_slider_thumb_size) / 2f + captionHeight()));
        setMeasuredDimension(resolveSize(dim(R.dimen.converter_touch_target) * 3, widthSpec),
                resolveSize(height, heightSpec));
    }

    private float trackCenterWithCaptions() { return dim(R.dimen.finance_slider_caption_track_center); }
    private float captionHeight() {
        captionPaint();
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return metrics.descent - metrics.ascent;
    }
    private void captionPaint() {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(getResources().getDimension(R.dimen.graphy_label_text_size));
        paint.setTypeface(AppearanceTypography.typeface(getContext()));
    }

    // Inset by the halo so it is never cut off at either end.
    private float trackStart() { return dim(R.dimen.finance_slider_halo_radius); }
    private float trackEnd() { return getWidth() - trackStart(); }
    private float trackY() { return captions ? trackCenterWithCaptions() : getHeight() / 2f; }
    private boolean rtl() { return getLayoutDirection() == LAYOUT_DIRECTION_RTL; }

    private float thumbX() {
        float fraction = scale.size() < 2 ? 0 : (float) scale.indexOf(value) / (scale.size() - 1);
        if (rtl()) fraction = 1 - fraction;
        return trackStart() + (trackEnd() - trackStart()) * fraction;
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        CalculatorTheme theme = ThemeManager.get();
        float y = trackY(), x = thumbX(), half = dim(R.dimen.finance_slider_track_height) / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ColorUtils.setAlphaComponent(theme.secondaryContentColor(), 0x4D));
        RectF track = new RectF(trackStart() - half, y - half, trackEnd() + half, y + half);
        canvas.drawRoundRect(track, half, half, paint);
        paint.setColor(theme.accentContentColor());
        if (rtl()) track.left = x; else track.right = x;
        canvas.drawRoundRect(track, half, half, paint);
        float radius = dim(R.dimen.finance_slider_thumb_size) / 2f;
        paint.setColor(ColorUtils.setAlphaComponent(theme.accentContentColor(), 0x2E));
        canvas.drawCircle(x, y, dim(tracking ? R.dimen.finance_slider_halo_active_radius
                : R.dimen.finance_slider_halo_radius), paint);
        paint.setColor(theme.background());
        canvas.drawCircle(x, y, radius, paint);
        paint.setColor(theme.accentContentColor());
        canvas.drawCircle(x, y, radius - dim(R.dimen.finance_slider_thumb_ring), paint);
        if (captions) {
            captionPaint();
            paint.setColor(theme.secondaryContentColor());
            float baseline = getHeight() - paint.getFontMetrics().descent;
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(rtl() ? maxText : minText, 0, baseline, paint);
            paint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(rtl() ? minText : maxText, getWidth(), baseline, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }
    }

    private int indexAt(float x) {
        float fraction = (x - trackStart()) / Math.max(1, trackEnd() - trackStart());
        if (rtl()) fraction = 1 - fraction;
        return Math.round(Math.max(0, Math.min(1, fraction)) * (scale.size() - 1));
    }

    private void choose(BigDecimal next) {
        if (value != null && next.compareTo(value) == 0) return;
        if (Preferences.getInstance(getContext()).isKeyVibrationEnabled()) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        value = next;
        if (listener != null) listener.onValue(next);
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downX = event.getX();
                // Horizontal drags belong to the slider, never to the workspace pager.
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                setTracking(true);
                if (Math.abs(event.getX() - thumbX()) > dim(R.dimen.finance_slider_thumb_size)) {
                    choose(scale.value(indexAt(event.getX())));
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                // A resting finger must not snap a typed value to a stop.
                if (Math.abs(event.getX() - downX) > touchSlop || Math.abs(event.getX() - thumbX()) > touchSlop) {
                    downX = -touchSlop * 2f;
                    choose(scale.value(indexAt(event.getX())));
                }
                return true;
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                setTracking(false);
                return true;
            }
            default -> { return super.onTouchEvent(event); }
        }
    }

    private void setTracking(boolean tracking) {
        if (this.tracking == tracking) return;
        this.tracking = tracking;
        setPressed(tracking);
        if (tracking) showBubble(); else hideBubble();
        if (listener != null) listener.onTracking(tracking);
        invalidate();
    }

    private void showBubble() {
        ViewGroup root = (ViewGroup) getRootView();
        bubble = new Bubble();
        root.getOverlay().add(bubble);
        updateBubble();
    }

    private void updateBubble() {
        if (bubble == null) return;
        ViewGroup root = (ViewGroup) getRootView();
        Rect bounds = new Rect(0, 0, getWidth(), getHeight());
        root.offsetDescendantRectToMyCoords(this, bounds);
        bubble.setBounds(0, 0, root.getWidth(), root.getHeight());
        bubble.anchorX = bounds.left + thumbX();
        bubble.anchorY = bounds.top + trackY() - dim(R.dimen.finance_slider_thumb_size) / 2f;
        bubble.invalidateSelf();
        root.invalidate();
    }

    private void hideBubble() {
        if (bubble == null) return;
        ViewGroup root = (ViewGroup) getRootView();
        root.getOverlay().remove(bubble);
        root.invalidate();
        bubble = null;
    }

    @Override protected void onDetachedFromWindow() {
        hideBubble();
        tracking = false;
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setSystemGestureExclusionRects(Collections.singletonList(new Rect(0, 0, w, h)));
        }
    }

    /** Value bubble drawn in the window overlay so it never takes layout space. */
    private final class Bubble extends Drawable {
        float anchorX, anchorY;

        @Override public void draw(@NonNull Canvas canvas) {
            CalculatorTheme theme = ThemeManager.get();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTypeface(AppearanceTypography.typeface(getContext()));
            p.setTextSize(getResources().getDimension(R.dimen.graphy_value_text_size));
            Paint.FontMetrics metrics = p.getFontMetrics();
            float padding = dim(R.dimen.converter_spacing), pointer = dim(R.dimen.converter_small_spacing) * 1.5f;
            float width = p.measureText(valueText) + padding * 3;
            float height = metrics.descent - metrics.ascent + padding * 2;
            float left = Math.max(0, Math.min(getBounds().width() - width, anchorX - width / 2));
            float bottom = anchorY - pointer;
            RectF body = new RectF(left, bottom - height, left + width, bottom);
            p.setColor(theme.accentContentColor());
            canvas.drawRoundRect(body, padding, padding, p);
            Path tip = new Path();
            tip.moveTo(anchorX - pointer, bottom - 1);
            tip.lineTo(anchorX + pointer, bottom - 1);
            tip.lineTo(anchorX, bottom + pointer - 1);
            tip.close();
            canvas.drawPath(tip, p);
            p.setColor(theme.onAccentColor());
            canvas.drawText(valueText, left + (width - p.measureText(valueText)) / 2, bottom - padding - metrics.descent, p);
        }
        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(@Nullable android.graphics.ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (isEnabled() && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)) {
            int direction = keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1;
            choose(scale.step(value, rtl() ? -direction : direction));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public CharSequence getAccessibilityClassName() { return android.widget.SeekBar.class.getName(); }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,
                0, scale.size() - 1, scale.indexOf(value)));
        if (isEnabled()) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            CharSequence label = getContentDescription();
            info.setContentDescription(label == null ? valueText : label + ", " + valueText);
        }
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (isEnabled() && (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
            choose(scale.step(value, action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1));
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }

    private int dim(int id) { return getResources().getDimensionPixelSize(id); }
}
