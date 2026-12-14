package net.smartlogic.unitconverter.widget;

import android.content.Context;
import android.os.Build;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.appcompat.widget.AppCompatEditText;

import net.smartlogic.unitconverter.R;

/** Single-line amount editor; refits from its styled maximum on every measurement. */
public final class AutoSizeEditText extends AppCompatEditText {
    private final TextPaint measurementPaint = new TextPaint();
    private float maximumSp;
    private final float styledMaximumSp;
    private final int styledMinimumHeight;
    private boolean canonicalInput;
    private char displayedDecimal;
    private net.smartlogic.unitconverter.helper.NumberFormatSettings grouping;

    public static void useCanonicalInput(android.widget.EditText field) {
        if (field instanceof AutoSizeEditText) {
            AutoSizeEditText editor = (AutoSizeEditText) field;
            editor.canonicalInput = true;
            editor.refreshDecimalDisplay();
        }
    }

    /**
     * Also shows the digit grouping chosen in Settings. Separators are drawn by spans, so the text,
     * selection and caret stay canonical, including while typing.
     */
    public void setGrouped() {
        if (!canonicalInput) return;
        grouping = net.smartlogic.unitconverter.helper.Preferences.getInstance(getContext())
                .getRegionalProfile().numbers;
        applyGrouping();
        requestLayout();
        invalidate();
    }

    private void applyGrouping() {
        android.text.Editable text = getText();
        if (text == null) return;
        for (Separator old : text.getSpans(0, text.length(), Separator.class)) text.removeSpan(old);
        if (grouping == null || !text.toString().matches("[+-]?[0-9]*(?:\\.[0-9]*)?")) return;
        int start = text.length() > 0 && (text.charAt(0) == '-' || text.charAt(0) == '+') ? 1 : 0;
        int end = android.text.TextUtils.indexOf(text, '.');
        if (end < 0) end = text.length();
        for (int i = start; i < end; i++) {
            if (grouping.separatesBefore(i, start, end)) {
                text.setSpan(new Separator(grouping.groupSeparator), i, i + 1,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }

    /** Draws a group separator ahead of the digit it covers. */
    private static final class Separator extends android.text.style.ReplacementSpan {
        private final String separator;
        Separator(String separator) { this.separator = separator; }
        @Override public int getSize(android.graphics.Paint paint, CharSequence text, int start, int end,
                android.graphics.Paint.FontMetricsInt metrics) {
            if (metrics != null) paint.getFontMetricsInt(metrics);
            return Math.round(paint.measureText(separator) + paint.measureText(text, start, end));
        }
        @Override public void draw(android.graphics.Canvas canvas, CharSequence text, int start, int end,
                float x, int top, int y, int bottom, android.graphics.Paint paint) {
            canvas.drawText(separator, x, y, paint);
            canvas.drawText(text, start, end, x + paint.measureText(separator), y, paint);
        }
    }

    /** A length-preserving display transformation keeps selection and saved text canonical. */
    public void refreshDecimalDisplay() {
        if (!canonicalInput) return;
        final char decimal = net.smartlogic.unitconverter.helper.Preferences.getInstance(getContext())
                .getDecimalSeparator().charAt(0);
        if (decimal == displayedDecimal) return;
        displayedDecimal = decimal;
        int start = getSelectionStart(), end = getSelectionEnd();
        setTransformationMethod(new android.text.method.ReplacementTransformationMethod() {
            @Override protected char[] getOriginal() { return new char[]{'.'}; }
            @Override protected char[] getReplacement() { return new char[]{decimal}; }
        });
        if (start >= 0 && end >= 0) setSelection(Math.min(start, length()), Math.min(end, length()));
    }

    @Override public boolean onTextContextMenuItem(int id) {
        if (canonicalInput && (id == android.R.id.paste || id == android.R.id.pasteAsPlainText)) {
            var clipboard = (android.content.ClipboardManager) getContext()
                    .getSystemService(Context.CLIPBOARD_SERVICE);
            var clip = clipboard.getPrimaryClip();
            if (clip == null || clip.getItemCount() != 1 || getText() == null) return true;
            try {
                String canonical = net.smartlogic.unitconverter.helper.Preferences.getInstance(getContext())
                        .getRegionalProfile().numbers.normalizeInput(clip.getItemAt(0).coerceToText(getContext()).toString());
                int start = Math.max(0, Math.min(getSelectionStart(), getSelectionEnd()));
                int end = Math.max(0, Math.max(getSelectionStart(), getSelectionEnd()));
                String proposed = getText().subSequence(0, start) + canonical + getText().subSequence(end, length());
                if (proposed.matches("[+-]?[0-9]*(?:\\.[0-9]*)?")) getText().replace(start, end, canonical);
            } catch (IllegalArgumentException invalid) {
                announceForAccessibility(getContext().getString(R.string.regional_invalid_number));
            }
            return true;
        }
        return super.onTextContextMenuItem(id);
    }

    public AutoSizeEditText(Context context, AttributeSet attrs) {
        super(context, attrs);
        maximumSp = Build.VERSION.SDK_INT >= 34
                ? TypedValue.deriveDimension(TypedValue.COMPLEX_UNIT_SP, getTextSize(),
                        getResources().getDisplayMetrics())
                : getTextSize() / getResources().getDisplayMetrics().scaledDensity;
        styledMaximumSp = maximumSp;
        styledMinimumHeight = getMinimumHeight();
    }

    /** Selects the shared compact numeric typography for constrained tool layouts. */
    public void setCompactValue(boolean compact) {
        float compactSp = getResources().getInteger(R.integer.converter_compact_value_max_sp);
        float maximum = compact ? Math.min(styledMaximumSp, compactSp) : styledMaximumSp;
        if (maximumSp != maximum) {
            maximumSp = maximum;
            forceLayout();
        }
    }

    /** Width the current value takes at its largest size, for rows that hug their value. */
    int preferredWidth() {
        TextPaint probe = measurementPaint;
        probe.set(getPaint());
        probe.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, maximumSp,
                getResources().getDisplayMetrics()));
        String text = String.valueOf(getText());
        if (text.isEmpty()) text = String.valueOf(getHint());
        else if (grouping != null && text.matches("[+-]?[0-9]*(?:\\.[0-9]*)?")) text = grouping.displayCanonical(text);
        // A little room for the caret.
        return (int) Math.ceil(probe.measureText(text) + getResources().getDisplayMetrics().density * 4)
                + getCompoundPaddingLeft() + getCompoundPaddingRight();
    }

    @Override protected void onTextChanged(CharSequence text, int start, int before, int count) {
        super.onTextChanged(text, start, before, count);
        if (grouping != null) applyGrouping();
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        // The row's geometry belongs to the maximum text role, not the current
        // fitted size. Recompute from the current typeface/scaling and padding so
        // resizing, deleting and clearing cannot pull the keypad upward.
        TextPaint probe = measurementPaint;
        probe.set(getPaint());
        probe.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, maximumSp,
                getResources().getDisplayMetrics()));
        android.graphics.Paint.FontMetricsInt metrics = probe.getFontMetricsInt();
        int lineHeight = getIncludeFontPadding() ? metrics.bottom - metrics.top
                : metrics.descent - metrics.ascent;
        setMinimumHeight(Math.max(styledMinimumHeight,
                lineHeight + getCompoundPaddingTop() + getCompoundPaddingBottom()));
        super.onMeasure(widthSpec, heightSpec);
        int width = getMeasuredWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight();
        if (width <= 0) return;
        float minimum = getResources().getInteger(R.integer.value_text_min_sp);
        float step = getResources().getInteger(R.integer.value_text_step_sp);
        CharSequence text = getText();
        if (getTransformationMethod() != null) {
            text = getTransformationMethod().getTransformation(text, this);
        }
        if (grouping != null && text.toString().matches("[+-]?[0-9]*(?:[.,][0-9]*)?")) {
            // Separators are drawn by spans, which measureText cannot see.
            text = grouping.displayCanonical(text.toString().replace(',', '.'));
        }
        float size = maximumSp;
        while (true) {
            probe.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size,
                    getResources().getDisplayMetrics()));
            boolean fits = probe.measureText(text, 0, text.length()) <= width;
            if (size <= minimum || fits) break;
            size = Math.max(minimum, size - step);
        }
        if (Math.abs(getTextSize() - probe.getTextSize()) > 0.01f) {
            setTextSize(TypedValue.COMPLEX_UNIT_PX, probe.getTextSize());
            super.onMeasure(widthSpec, heightSpec);
        }
    }
}
