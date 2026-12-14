package net.smartlogic.unitconverter.measure.guide;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButton;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.activity.MainActivity;
import net.smartlogic.unitconverter.measure.common.MeasurePageActivity;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

/** With EXTRA_TOOL this is one tool's "How to use" page; without it, the pager over every guide. */
public class GuideActivity extends MeasurePageActivity {
    private static final String EXTRA_TOOL = "guide_tool";
    private ViewPager2 pager;
    private String single;
    private MaterialButton previous, next, open;
    private TextView page;

    public static Intent all(Context context) {
        return new Intent(context, GuideActivity.class);
    }

    public static Intent forTool(Context context, String toolId) {
        return all(context).putExtra(EXTRA_TOOL, toolId);
    }

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        single = getIntent().getStringExtra(EXTRA_TOOL);
        if (single != null && GuideContent.indexOf(single) < 0) single = null;
        pageTitle(getString(single == null ? R.string.guide_title : R.string.measure_help));

        pager = new ViewPager2(this);
        pager.setId(R.id.guide_pager);
        pager.setAdapter(new Pages());
        content.addView(pager);

        if (single != null) {
            footer.addView(button(getString(R.string.guide_open_all), "theme_filled_action", () -> {
                startActivity(all(this));
                finish();
            }), fill());
            return;
        }
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        previous = button(getString(R.string.tool_previous), "theme_text_action",
                () -> pager.setCurrentItem(pager.getCurrentItem() - 1));
        next = button(getString(R.string.tool_next), "theme_text_action",
                () -> pager.setCurrentItem(pager.getCurrentItem() + 1));
        page = text(R.dimen.h3, "content_secondary");
        page.setGravity(Gravity.CENTER);
        row.addView(previous);
        row.addView(page, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(next);
        footer.addView(row, fill());
        open = button("", "theme_filled_action", () -> open(GuideContent.ENTRIES[pager.getCurrentItem()].toolId));
        footer.addView(open, fill());
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) { show(position); }
        });
        show(pager.getCurrentItem());
    }

    private void show(int position) {
        previous.setEnabled(position > 0);
        next.setEnabled(position < GuideContent.ENTRIES.length - 1);
        page.setText(getString(R.string.tool_page, position + 1, GuideContent.ENTRIES.length));
        open.setText(getString(R.string.guide_open,
                CalculatorCatalog.titleForId(this, GuideContent.ENTRIES[position].toolId)));
    }

    private void open(String toolId) {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_TOOL, toolId));
        finish();
    }

    private final class Pages extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemCount() {
            return single == null ? GuideContent.ENTRIES.length : 1;
        }

        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            ScrollView scroll = new ScrollView(GuideActivity.this);
            scroll.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            return new RecyclerView.ViewHolder(scroll) { };
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            GuideContent.Entry entry = GuideContent.ENTRIES[single == null ? position : GuideContent.indexOf(single)];
            CalculatorCatalog.Entry tool = CalculatorCatalog.getById(entry.toolId);
            ScrollView scroll = (ScrollView) holder.itemView;
            scroll.removeAllViews();
            LinearLayout body = column();
            int pad = dimen(R.dimen.converter_card_padding);
            body.setPadding(pad, dimen(R.dimen.converter_spacing), pad, pad);

            LinearLayout steps = card();
            LinearLayout heading = new LinearLayout(GuideActivity.this);
            heading.setGravity(Gravity.CENTER_VERTICAL);
            ImageView icon = new ImageView(GuideActivity.this);
            icon.setImageResource(tool.iconRes);
            icon.setImageTintList(ColorStateList.valueOf(ThemeManager.get().primaryContentColor()));
            int size = dimen(R.dimen.converter_category_icon_size);
            heading.addView(icon, new LinearLayout.LayoutParams(size, size));
            TextView name = text(R.dimen.h2, "content_primary");
            name.setText(tool.titleRes);
            name.setPadding(pad, 0, 0, 0);
            androidx.core.view.ViewCompat.setAccessibilityHeading(name, true);
            heading.addView(name);
            steps.addView(heading, fillSpaced());
            String[] list = getResources().getStringArray(entry.steps);
            for (int i = 0; i < list.length; i++) {
                TextView step = text(R.dimen.converter_unit_text_size, "content_primary");
                step.setText(getString(R.string.guide_step, i + 1, list[i]));
                steps.addView(step, fillSpaced());
            }
            body.addView(steps, fillSpaced());

            LinearLayout tips = card();
            TextView label = text(R.dimen.converter_label_text_size, "content_secondary");
            label.setText(R.string.guide_tips);
            tips.addView(label, fillSpaced());
            for (String tip : getResources().getStringArray(entry.tips)) {
                TextView line = text(R.dimen.converter_unit_text_size, "content_primary");
                line.setText(getString(R.string.guide_tip, tip));
                tips.addView(line, fillSpaced());
            }
            body.addView(tips, fillSpaced());
            scroll.addView(body);
            ThemeApplier.apply(scroll);
        }
    }
}
