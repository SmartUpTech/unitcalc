package net.smartlogic.unitconverter.measure.common;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.widget.AutoSizeEditText;
import net.smartlogic.unitconverter.widget.ViewportContent;

/**
 * Fixed one-screen form: controls on top, shared keypad below. When the height is short it first
 * hides the diagram, then shrinks fields and keys, then puts labels beside their fields, then drops
 * secondary results, and finally the result caption.
 */
public final class MeasureFormLayout extends ViewGroup implements ViewportContent {
    private static final int LAST_LEVEL = 4;
    private static final int[] FIELD_IDS = {R.id.measure_field_0, R.id.measure_field_1, R.id.measure_field_2};
    private int viewport;
    private boolean fits = true;
    private boolean wide;
    private boolean diagram;
    private boolean details;

    public MeasureFormLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** Which optional blocks have content; the layout decides whether there is room for them. */
    public void setContent(boolean hasDiagram, boolean hasDetails) {
        diagram = hasDiagram;
        details = hasDetails;
        requestLayout();
    }

    @Override public void setViewportHeight(int height) {
        viewport = height;
    }

    @Override public boolean fitsViewport() {
        return fits;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = viewport > 0 ? viewport : MeasureSpec.getSize(heightSpec);
        wide = width >= dim(R.dimen.bmi_wide_width) && width > height;
        int gap = dim(R.dimen.converter_compact_row_spacing);
        int column = wide ? (width - gap * 3) / 2 : width - gap * 2;
        View controls = getChildAt(0);
        View keypad = getChildAt(1);
        int keys = 0;
        for (int level = 0; level <= LAST_LEVEL; level++) {
            applyLevel(level);
            forceLayoutTree(controls);
            controls.measure(MeasureSpec.makeMeasureSpec(column, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int row = dim(level == 0 ? R.dimen.converter_touch_target : R.dimen.measure_compact_key_height);
            ViewGroup rows = (ViewGroup) keypad;
            for (int i = 0; i < rows.getChildCount(); i++) rows.getChildAt(i).setMinimumHeight(row);
            keys = row * 4;
            int required = wide ? Math.max(controls.getMeasuredHeight(), keys) + gap * 2
                    : controls.getMeasuredHeight() + keys + gap * 2;
            fits = required <= height;
            if (fits) break;
        }
        int spare = wide ? height - gap * 2 : height - gap * 2 - controls.getMeasuredHeight();
        keys = Math.max(keys, Math.min(spare, dim(R.dimen.measure_keypad_max_height)));
        keypad.measure(MeasureSpec.makeMeasureSpec(column, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(keys, MeasureSpec.EXACTLY));
        setMeasuredDimension(width, height);
    }

    private void applyLevel(int level) {
        findViewById(R.id.measure_diagram).setVisibility(diagram && level == 0 ? VISIBLE : GONE);
        boolean inline = level >= 2;
        for (int id : FIELD_IDS) {
            LinearLayout field = findViewById(id);
            field.setOrientation(inline ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            field.setGravity(Gravity.CENTER_VERTICAL);
            View label = field.getChildAt(0);
            ViewGroup box = (ViewGroup) field.getChildAt(1);
            LinearLayout.LayoutParams labelParams = (LinearLayout.LayoutParams) label.getLayoutParams();
            LinearLayout.LayoutParams boxParams = (LinearLayout.LayoutParams) box.getLayoutParams();
            labelParams.width = inline ? 0 : LayoutParams.MATCH_PARENT;
            labelParams.weight = inline ? 2 : 0;
            boxParams.width = inline ? 0 : LayoutParams.MATCH_PARENT;
            boxParams.weight = inline ? 5 : 0;
            int minimum = dim(level >= 1 ? R.dimen.measure_compact_field_height : R.dimen.converter_row_height);
            box.setMinimumHeight(minimum);
            AutoSizeEditText input = (AutoSizeEditText) box.getChildAt(0);
            input.setMinHeight(minimum);
            input.setCompactValue(level >= 1);
        }
        findViewById(R.id.measure_details).setVisibility(details && level < 3 ? VISIBLE : GONE);
        android.widget.TextView caption = findViewById(R.id.measure_caption);
        caption.setVisibility(caption.length() > 0 && level < LAST_LEVEL ? VISIBLE : GONE);
    }

    private static void forceLayoutTree(View view) {
        view.forceLayout();
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) forceLayoutTree(group.getChildAt(i));
        }
    }

    private int dim(int id) {
        return getResources().getDimensionPixelSize(id);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int gap = dim(R.dimen.converter_compact_row_spacing);
        View controls = getChildAt(0);
        View keypad = getChildAt(1);
        controls.layout(gap, gap, gap + controls.getMeasuredWidth(), gap + controls.getMeasuredHeight());
        int left = wide ? getMeasuredWidth() - gap - keypad.getMeasuredWidth() : gap;
        int top = getMeasuredHeight() - gap - keypad.getMeasuredHeight();
        keypad.layout(left, top, left + keypad.getMeasuredWidth(), top + keypad.getMeasuredHeight());
    }
}
