package net.smartlogic.unitconverter.measure.common;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import net.smartlogic.unitconverter.theme.WindowChrome;

/** Secondary page shared by Guide and Projects: Back, title, header actions, content, footer. */
public abstract class MeasurePageActivity extends AppCompatActivity {
    private LinearLayout root, header;
    private TextView title;
    protected FrameLayout content;
    protected LinearLayout footer;

    @Override protected void onCreate(@Nullable Bundle state) {
        setTheme(R.style.AppTheme);
        super.onCreate(state);
        net.smartlogic.unitconverter.helper.AppLanguage.initializeAfterActivityCreated(this);
        if (getSupportActionBar() != null) getSupportActionBar().hide();

        root = column();
        header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setMinimumHeight(dimen(R.dimen.converter_touch_target));
        headerAction(R.drawable.ic_settings_back, R.string.history_back, this::finish);
        title = text(R.dimen.h2, "content_primary");
        title.setPadding(dimen(R.dimen.converter_spacing), 0, 0, 0);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(header);
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        footer = column();
        int pad = dimen(R.dimen.converter_card_padding);
        footer.setPadding(pad, dimen(R.dimen.converter_small_spacing), pad, dimen(R.dimen.converter_spacing));
        root.addView(footer);
        setContentView(root);
        WindowChrome.apply(this);
    }

    @Override protected void onResume() {
        super.onResume();
        WindowChrome.apply(this);
        applyTheme();
    }

    protected final void applyTheme() {
        root.setBackgroundColor(ThemeManager.get().background());
        ThemeApplier.apply(root);
        for (int i = 0; i < header.getChildCount(); i++) {
            if (header.getChildAt(i) instanceof ImageButton button) {
                button.setImageTintList(ColorStateList.valueOf(ThemeManager.get().primaryContentColor()));
            }
        }
    }

    protected final void pageTitle(@NonNull CharSequence value) {
        title.setText(value);
        setTitle(value);
    }

    protected final ImageButton headerAction(@DrawableRes int icon, @StringRes int description, Runnable run) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(icon);
        button.setContentDescription(getString(description));
        android.util.TypedValue ripple = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
        button.setBackgroundResource(ripple.resourceId);
        button.setOnClickListener(v -> run.run());
        int size = dimen(R.dimen.converter_touch_target);
        header.addView(button, new LinearLayout.LayoutParams(size, size));
        return button;
    }

    public final int dimen(int id) {
        return getResources().getDimensionPixelSize(id);
    }

    public final LinearLayout column() {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    /** Text styled by the shared theme tags: content_primary, content_secondary, content_accent. */
    public final TextView text(int sizeDimen, String tag) {
        TextView view = new TextView(this);
        view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(sizeDimen));
        view.setTag(tag);
        return view;
    }

    /** Buttons take the shared theme_filled_action / theme_outline_action / theme_text_action styling. */
    public final MaterialButton button(CharSequence label, String tag, Runnable run) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label);
        button.setTag(tag);
        button.setAllCaps(false);
        button.setMinHeight(dimen(R.dimen.converter_touch_target));
        button.setMinimumHeight(dimen(R.dimen.converter_touch_target));
        button.setCornerRadius(dimen(R.dimen.graphy_node_corner_radius));
        button.setOnClickListener(v -> run.run());
        return button;
    }

    /** Outlined card using the shared surface tag. */
    public final LinearLayout card() {
        LinearLayout card = column();
        card.setTag("theme_outlined_surface");
        int pad = dimen(R.dimen.converter_card_padding);
        card.setPadding(pad, pad, pad, pad);
        return card;
    }

    public static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public final LinearLayout.LayoutParams fillSpaced() {
        LinearLayout.LayoutParams params = fill();
        params.bottomMargin = dimen(R.dimen.converter_spacing);
        return params;
    }

    public final View divider() {
        View line = new View(this);
        line.setTag("theme_divider");
        line.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                dimen(R.dimen.theme_outline)));
        return line;
    }
}
