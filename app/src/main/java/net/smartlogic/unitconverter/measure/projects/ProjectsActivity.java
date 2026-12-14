package net.smartlogic.unitconverter.measure.projects;

import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.core.widget.CompoundButtonCompat;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.DatabaseHelper;
import net.smartlogic.unitconverter.helper.PreparedDocumentFiles;
import net.smartlogic.unitconverter.measure.common.MeasurePageActivity;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.io.File;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The project list, or with EXTRA_PROJECT one project's note, measurements and export. */
public class ProjectsActivity extends MeasurePageActivity {
    private static final String EXTRA_PROJECT = "project_id";
    private static final String STATE_EXPORT = "export_path";
    /** Handed from a detail page to the list, which offers Undo. */
    private static ProjectStore.Deleted pendingDeleted;

    private ProjectStore store;
    private long projectId;
    private LinearLayout rows;
    private String query = "";
    private String exportPath;
    private ProjectStore.Project project;
    private List<ProjectStore.Item> items;
    private boolean includeNotes = true, includeAccuracy = true;

    private final ActivityResultLauncher<String> savePdf = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/pdf"), this::writeExport);
    private final ActivityResultLauncher<String> saveImage = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"), this::writeExport);

    public static Intent list(Context context) {
        return new Intent(context, ProjectsActivity.class);
    }

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        store = new ProjectStore(this);
        projectId = getIntent().getLongExtra(EXTRA_PROJECT, 0);
        if (state != null) exportPath = state.getString(STATE_EXPORT);

        LinearLayout body = column();
        rows = column();
        if (projectId == 0) {
            pageTitle(getString(R.string.projects_title));
            EditText search = new EditText(this);
            search.setId(R.id.projects_search);
            search.setHint(R.string.projects_search_hint);
            search.setSingleLine(true);
            search.setTextColor(ThemeManager.get().primaryContentColor());
            search.setHintTextColor(ThemeManager.get().secondaryContentColor());
            search.setMinimumHeight(dimen(R.dimen.converter_touch_target));
            search.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable s) {
                    query = s.toString().trim().toLowerCase(Locale.getDefault());
                    load();
                }
            });
            LinearLayout.LayoutParams params = fill();
            params.setMarginStart(dimen(R.dimen.converter_card_padding));
            params.setMarginEnd(dimen(R.dimen.converter_card_padding));
            body.addView(search, params);
            footer.addView(button(getString(R.string.projects_new), "theme_filled_action",
                    () -> SaveToProject.askText(this, R.string.projects_new, R.string.projects_name, "", false,
                            name -> work(() -> store.create(name), () -> { }))), fill());
        } else {
            headerAction(R.drawable.ic_measure_edit, R.string.project_rename, () -> {
                if (project != null) SaveToProject.askText(this, R.string.project_rename, R.string.projects_name,
                        project.name, false, name -> work(() -> store.rename(projectId, name), this::load));
            });
            headerAction(R.drawable.ic_delete, R.string.project_delete, () -> work(
                    () -> pendingDeleted = store.deleteProject(projectId), this::finish));
            footer.addView(button(getString(R.string.export_title), "theme_filled_action", this::showExport), fill());
        }
        body.addView(rows);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body);
        content.addView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        load();
        if (projectId == 0 && pendingDeleted != null) {
            ProjectStore.Deleted deleted = pendingDeleted;
            pendingDeleted = null;
            undo(R.string.project_deleted, () -> store.restoreProject(deleted));
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString(STATE_EXPORT, exportPath);
    }

    /** Runs the change on the database queue, then refreshes on the main thread. */
    private void work(Runnable change, Runnable after) {
        DatabaseHelper.executeHistoryWork(() -> {
            boolean ok = true;
            try {
                change.run();
            } catch (RuntimeException failure) {
                ok = false;
                android.util.Log.e("Projects", "Project change failed", failure);
            }
            boolean success = ok;
            runOnUiThread(() -> {
                if (isDestroyed()) return;
                if (!success) Toast.makeText(this, R.string.project_error, Toast.LENGTH_LONG).show();
                after.run();
                if (!isFinishing()) load();
            });
        });
    }

    private void undo(int message, Runnable restore) {
        Snackbar.make(content, message, Snackbar.LENGTH_LONG)
                .setAction(R.string.history_undo, v -> work(restore, () -> { })).show();
    }

    private void load() {
        DatabaseHelper.executeHistoryWork(() -> {
            if (projectId == 0) {
                List<ProjectStore.Project> projects = store.projects();
                runOnUiThread(() -> showList(projects));
            } else {
                ProjectStore.Project found = store.project(projectId);
                List<ProjectStore.Item> list = store.items(projectId);
                runOnUiThread(() -> showDetail(found, list));
            }
        });
    }

    private void showList(List<ProjectStore.Project> projects) {
        if (isDestroyed()) return;
        rows.removeAllViews();
        for (ProjectStore.Project entry : projects) {
            if (!entry.name.toLowerCase(Locale.getDefault()).contains(query)) continue;
            String count = getResources().getQuantityString(R.plurals.projects_measurements, entry.items, entry.items);
            LinearLayout row = row(entry.name, getString(R.string.projects_row_summary, count,
                    DateFormat.getDateInstance().format(new Date(entry.updatedAt))));
            row.setOnClickListener(v -> startActivity(list(this).putExtra(EXTRA_PROJECT, entry.id)));
            rows.addView(row, fill());
            rows.addView(divider());
        }
        if (rows.getChildCount() == 0) {
            rows.addView(message(projects.isEmpty() ? R.string.projects_empty : R.string.projects_no_match));
        }
        applyTheme();
    }

    private void showDetail(ProjectStore.Project found, List<ProjectStore.Item> list) {
        if (isDestroyed()) return;
        if (found == null) {
            finish();
            return;
        }
        project = found;
        items = list;
        pageTitle(found.name);
        rows.removeAllViews();
        int pad = dimen(R.dimen.converter_card_padding);

        LinearLayout note = card();
        TextView label = text(R.dimen.converter_label_text_size, "content_secondary");
        label.setText(R.string.project_note);
        note.addView(label);
        TextView body = text(R.dimen.converter_unit_text_size, "content_primary");
        boolean empty = found.note == null || found.note.isEmpty();
        body.setText(empty ? getString(R.string.project_note_hint) : found.note);
        note.addView(body);
        note.setMinimumHeight(dimen(R.dimen.converter_touch_target));
        note.setOnClickListener(v -> SaveToProject.askText(this, R.string.project_note, R.string.project_note_hint,
                found.note, true, value -> work(() -> store.setNote(projectId, value), () -> { })));
        LinearLayout.LayoutParams params = fillSpaced();
        params.setMarginStart(pad);
        params.setMarginEnd(pad);
        rows.addView(note, params);

        TextView heading = text(R.dimen.converter_label_text_size, "content_secondary");
        heading.setText(R.string.project_measurements);
        heading.setPadding(pad, dimen(R.dimen.converter_spacing), pad, 0);
        rows.addView(heading);
        for (ProjectStore.Item item : list) {
            CalculatorCatalog.Entry tool = CalculatorCatalog.getById(item.toolId);
            LinearLayout row = row(item.value(), CalculatorCatalog.titleForId(this, item.toolId) + " · " + item.label()
                    + "\n" + getString(R.string.project_item_detail, getString(Confidence.label(item.confidence)),
                    DateFormat.getDateInstance().format(new Date(item.createdAt))));
            if (tool != null) {
                ImageView icon = new ImageView(this);
                icon.setImageResource(tool.iconRes);
                icon.setImageTintList(ColorStateList.valueOf(ThemeManager.get().secondaryContentColor()));
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                        dimen(R.dimen.converter_card_padding) * 2, dimen(R.dimen.converter_card_padding) * 2);
                size.setMarginEnd(pad);
                row.addView(icon, 0, size);
            }
            ImageButton delete = new ImageButton(this);
            delete.setImageResource(R.drawable.ic_delete);
            delete.setImageTintList(ColorStateList.valueOf(ThemeManager.get().secondaryContentColor()));
            delete.setBackground(null);
            delete.setContentDescription(getString(R.string.project_item_delete, item.value()));
            delete.setOnClickListener(v -> work(() -> store.deleteItem(item),
                    () -> undo(R.string.project_item_deleted, () -> store.restoreItem(item))));
            int target = dimen(R.dimen.converter_touch_target);
            row.addView(delete, new LinearLayout.LayoutParams(target, target));
            rows.addView(row, fill());
            rows.addView(divider());
        }
        if (list.isEmpty()) rows.addView(message(R.string.project_no_measurements));
        applyTheme();
    }

    private LinearLayout row(CharSequence title, CharSequence summary) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dimen(R.dimen.converter_card_padding);
        row.setPadding(pad, dimen(R.dimen.converter_spacing), pad, dimen(R.dimen.converter_spacing));
        row.setMinimumHeight(dimen(R.dimen.converter_row_height));
        LinearLayout texts = column();
        TextView first = text(R.dimen.h2, "content_primary");
        first.setText(title);
        TextView second = text(R.dimen.converter_label_text_size, "content_secondary");
        second.setText(summary);
        texts.addView(first);
        texts.addView(second);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View message(int text) {
        TextView view = text(R.dimen.converter_unit_text_size, "content_secondary");
        view.setText(text);
        int pad = dimen(R.dimen.converter_card_padding);
        view.setPadding(pad, pad, pad, pad);
        return view;
    }

    private void showExport() {
        if (project == null) return;
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        LinearLayout body = column();
        int pad = dimen(R.dimen.converter_card_padding);
        body.setPadding(pad, pad, pad, pad);
        body.setBackgroundColor(ThemeManager.get().background());
        TextView title = text(R.dimen.h2, "content_primary");
        title.setText(R.string.export_title);
        body.addView(title, fillSpaced());
        body.addView(toggle(R.string.export_notes, includeNotes, checked -> includeNotes = checked), fill());
        body.addView(toggle(R.string.export_accuracy, includeAccuracy, checked -> includeAccuracy = checked), fill());
        body.addView(button(getString(R.string.export_share), "theme_filled_action",
                () -> export(sheet, false, true)), fill());
        body.addView(button(getString(R.string.export_pdf), "theme_outline_action",
                () -> export(sheet, false, false)), fill());
        body.addView(button(getString(R.string.export_image), "theme_outline_action",
                () -> export(sheet, true, false)), fill());
        ThemeApplier.apply(body);
        sheet.setContentView(body);
        sheet.show();
    }

    /** A check box draws correctly under this activity theme; a Material switch does not. */
    private AppCompatCheckBox toggle(int label, boolean checked, java.util.function.Consumer<Boolean> change) {
        AppCompatCheckBox view = new AppCompatCheckBox(this);
        view.setText(label);
        view.setTextColor(ThemeManager.get().primaryContentColor());
        view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.converter_unit_text_size));
        CompoundButtonCompat.setButtonTintList(view,
                ColorStateList.valueOf(ThemeManager.get().accentContentColor()));
        view.setChecked(checked);
        view.setMinHeight(dimen(R.dimen.converter_touch_target));
        view.setOnCheckedChangeListener((button, value) -> change.accept(value));
        return view;
    }

    private void export(BottomSheetDialog sheet, boolean image, boolean share) {
        sheet.dismiss();
        ProjectStore.Project snapshot = project;
        List<ProjectStore.Item> list = items;
        boolean notes = includeNotes, accuracy = includeAccuracy;
        String name = snapshot.name.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        String file = (name.isEmpty() ? "project" : name) + (image ? ".png" : ".pdf");
        DatabaseHelper.executeHistoryWork(() -> {
            try {
                File report = image ? ProjectReport.image(this, snapshot, list, notes, accuracy)
                        : ProjectReport.pdf(this, snapshot, list, notes, accuracy);
                runOnUiThread(() -> {
                    if (share) share(report);
                    else {
                        exportPath = report.getAbsolutePath();
                        (image ? saveImage : savePdf).launch(file);
                    }
                });
            } catch (java.io.IOException | RuntimeException failure) {
                android.util.Log.e("Projects", "Export failed", failure);
                runOnUiThread(() -> Toast.makeText(this, R.string.project_error, Toast.LENGTH_LONG).show());
            }
        });
    }

    private void share(File report) {
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".reports", report);
        Intent send = new Intent(Intent.ACTION_SEND).setType("application/pdf")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri(report.getName(), uri));
        startActivity(Intent.createChooser(send, getString(R.string.export_title)));
    }

    private void writeExport(Uri uri) {
        String path = exportPath;
        exportPath = null;
        if (path == null) return;
        DatabaseHelper.executeHistoryWork(() -> {
            int message = R.string.export_saved;
            try {
                if (uri == null) PreparedDocumentFiles.discard(this, ProjectReport.DIRECTORY, ProjectReport.PREFIX, path);
                else PreparedDocumentFiles.save(this, ProjectReport.DIRECTORY, ProjectReport.PREFIX, path, uri);
            } catch (java.io.IOException | RuntimeException failure) {
                message = R.string.project_error;
            }
            int shown = message;
            if (uri != null) runOnUiThread(() -> Toast.makeText(this, shown, Toast.LENGTH_SHORT).show());
        });
    }
}
