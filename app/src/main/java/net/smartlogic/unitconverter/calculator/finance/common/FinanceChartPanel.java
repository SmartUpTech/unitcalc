package net.smartlogic.unitconverter.calculator.finance.common;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;
import net.smartlogic.unitconverter.graphy.chart.ValueChartRenderer;
import net.smartlogic.unitconverter.graphy.chart.ValueChartView;
import net.smartlogic.unitconverter.helper.InteractionFeedbackManager;
import net.smartlogic.unitconverter.helper.PreparedDocumentFiles;
import net.smartlogic.unitconverter.theme.CalculatorThemes;
import net.smartlogic.unitconverter.theme.ThemeApplier;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;

/**
 * The Graphy pane of a finance tool: a three-way switch showing one chart at a time, and saving that
 * chart as PDF or PNG. Create it while the fragment is constructed so the picker can be registered.
 */
public final class FinanceChartPanel {
    private static final String DIRECTORY = "finance_chart_exports", PREFIX = "finance-chart-", STATE = "chart_export";
    private static final int[] BUTTONS = {R.id.finance_chart_first, R.id.finance_chart_second, R.id.finance_chart_third};
    private static final ExecutorService DOCUMENTS = Executors.newSingleThreadExecutor();

    private final Fragment fragment;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ActivityResultLauncher<Intent> picker;
    private String pending;
    private View page;
    private int[] labels;
    private IntFunction<ValueChartData> charts;
    private int selected;
    private boolean binding;
    private String title = "";

    public FinanceChartPanel(Fragment fragment) {
        this.fragment = fragment;
        picker = fragment.registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), response -> {
            String path = pending;
            pending = null;
            if (path == null) return;
            Context context = fragment.requireContext().getApplicationContext();
            var uri = response.getResultCode() == android.app.Activity.RESULT_OK && response.getData() != null
                    ? response.getData().getData() : null;
            DOCUMENTS.execute(() -> {
                try {
                    if (uri == null) PreparedDocumentFiles.discard(context, DIRECTORY, PREFIX, path);
                    else {
                        PreparedDocumentFiles.save(context, DIRECTORY, PREFIX, path, uri);
                        main.post(() -> Toast.makeText(context, R.string.emi_export_saved, Toast.LENGTH_SHORT).show());
                    }
                } catch (Exception failure) {
                    main.post(() -> Toast.makeText(context, R.string.emi_export_error, Toast.LENGTH_LONG).show());
                }
            });
        });
    }

    public int selected() { return selected; }
    public void select(int index) { selected = Math.max(0, Math.min(2, index)); }

    public void restore(@Nullable Bundle state) { if (state != null) pending = state.getString(STATE); }
    public void save(Bundle out) { out.putString(STATE, pending); }

    /** {@code charts} returns null while there is no current result. */
    public void bind(View page, String title, int[] labels, IntFunction<ValueChartData> charts, Runnable download) {
        this.page = page;
        this.title = title;
        this.labels = labels;
        this.charts = charts;
        MaterialButtonToggleGroup modes = page.findViewById(R.id.finance_chart_modes);
        for (int i = 0; i < BUTTONS.length; i++) {
            MaterialButton button = page.findViewById(BUTTONS[i]);
            button.setText(labels[i]);
            InteractionFeedbackManager.configure(button);
        }
        modes.addOnButtonCheckedListener((group, id, checked) -> {
            if (binding || !checked) return;
            for (int i = 0; i < BUTTONS.length; i++) if (BUTTONS[i] == id) selected = i;
            render();
        });
        View save = page.findViewById(R.id.finance_chart_download);
        InteractionFeedbackManager.configure(save);
        save.setOnClickListener(v -> download.run());
    }

    public void unbind() { page = null; charts = null; }

    /** Rebuilds the chart from the current result, theme and font; never keeps stale data. */
    public void render() {
        if (page == null) return;
        binding = true;
        ((MaterialButtonToggleGroup) page.findViewById(R.id.finance_chart_modes)).check(BUTTONS[selected]);
        binding = false;
        FrameLayout body = page.findViewById(R.id.emi_body);
        body.removeAllViews();
        ValueChartData data = charts.apply(selected);
        if (data != null) body.addView(new ValueChartView(page.getContext(), data), new FrameLayout.LayoutParams(-1, -1));
        page.findViewById(R.id.finance_chart_download).setEnabled(data != null);
        page.findViewById(R.id.emi_more).setEnabled(data != null);
        ThemeApplier.apply(page);
    }

    public void export(boolean pdf) {
        ValueChartData data = charts == null ? null : charts.apply(selected);
        if (data == null || pending != null) return;
        Context context = fragment.requireContext().getApplicationContext();
        Configuration paper = new Configuration(fragment.requireContext().getResources().getConfiguration());
        paper.densityDpi = 160;
        paper.fontScale = 1f;
        Context document = context.createConfigurationContext(paper);
        String heading = title + " · " + fragment.getString(labels[selected]);
        DOCUMENTS.execute(() -> {
            try {
                File file = PreparedDocumentFiles.create(context, DIRECTORY, PREFIX, pdf ? "pdf" : "png", out -> {
                    int width = document.getResources().getInteger(R.integer.finance_chart_export_width);
                    int height = document.getResources().getInteger(R.integer.finance_chart_export_height);
                    if (pdf) {
                        PdfDocument pages = new PdfDocument();
                        try {
                            PdfDocument.Page sheet = pages.startPage(new PdfDocument.PageInfo.Builder(width / 2, height / 2, 1).create());
                            draw(document, sheet.getCanvas(), width / 2, height / 2, heading, data);
                            pages.finishPage(sheet);
                            pages.writeTo(out);
                        } finally { pages.close(); }
                    } else {
                        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                        Canvas canvas = new Canvas(bitmap);
                        canvas.scale(2, 2);
                        draw(document, canvas, width / 2, height / 2, heading, data);
                        boolean written = bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                        bitmap.recycle();
                        if (!written) throw new java.io.IOException("png");
                    }
                });
                main.post(() -> launch(file, pdf));
            } catch (Exception failure) {
                main.post(() -> Toast.makeText(context, R.string.emi_export_error, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void launch(File file, boolean pdf) {
        if (!fragment.isAdded() || fragment.isHidden()) { file.delete(); return; }
        pending = file.getAbsolutePath();
        try {
            picker.launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(pdf ? "application/pdf" : "image/png")
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_TITLE, title + (pdf ? ".pdf" : ".png")));
        } catch (RuntimeException unavailable) {
            file.delete();
            pending = null;
            Toast.makeText(fragment.requireContext(), R.string.emi_export_error, Toast.LENGTH_LONG).show();
        }
    }

    private static void draw(Context context, Canvas canvas, int width, int height, String heading, ValueChartData data) {
        var theme = CalculatorThemes.PORCELAIN_WHITE;
        canvas.drawColor(theme.background());
        float margin = context.getResources().getDimension(R.dimen.graphy_spacing_md);
        android.text.TextPaint paint = new android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(net.smartlogic.unitconverter.theme.AppearanceTypography.typeface(context));
        paint.setTextSize(context.getResources().getDimension(R.dimen.graphy_value_text_size));
        paint.setColor(theme.primaryContentColor());
        var title = android.text.StaticLayout.Builder.obtain(heading, 0, heading.length(), paint,
                (int) (width - margin * 2)).build();
        canvas.save();
        canvas.translate(margin, margin);
        title.draw(canvas);
        canvas.restore();
        ValueChartRenderer.draw(context, canvas, new RectF(margin, margin * 2 + title.getHeight(), width - margin, height - margin),
                data, theme, context.getResources().getDimension(R.dimen.graphy_label_text_size));
    }
}
