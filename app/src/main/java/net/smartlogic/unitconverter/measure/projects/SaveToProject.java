package net.smartlogic.unitconverter.measure.projects;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.DatabaseHelper;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.theme.ThemeApplier;

import java.util.List;
import java.util.function.Consumer;

/** Saves a tool's newest reading, taken in this session, into a project. */
public final class SaveToProject {
    private static final int RECENT = 50;

    private SaveToProject() {
    }

    public static void show(@NonNull FragmentActivity activity, @NonNull String toolId, long since) {
        Context app = activity.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        // Same serial queue as history writes, so a reading held a moment ago is already stored.
        DatabaseHelper.executeHistoryWork(() -> {
            CalculationHistoryItem latest = null;
            try (DatabaseHelper database = new DatabaseHelper(app)) {
                for (CalculationHistoryItem item : database.getHistoryPage(Long.MAX_VALUE, RECENT)) {
                    if (toolId.equals(item.calculatorId()) && item.createdAt() >= since) {
                        latest = item;
                        break;
                    }
                }
            }
            List<ProjectStore.Project> projects = new ProjectStore(app).projects();
            CalculationHistoryItem reading = latest;
            main.post(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (reading == null) {
                    Toast.makeText(app, R.string.project_nothing_to_save, Toast.LENGTH_LONG).show();
                    return;
                }
                choose(activity, toolId, reading, projects);
            });
        });
    }

    private static void choose(FragmentActivity activity, String toolId, CalculationHistoryItem reading,
            List<ProjectStore.Project> projects) {
        CharSequence[] names = new CharSequence[projects.size() + 1];
        names[0] = activity.getString(R.string.projects_new);
        for (int i = 0; i < projects.size(); i++) names[i + 1] = projects.get(i).name;
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.project_save_title, reading.result()))
                .setItems(names, (d, which) -> {
                    if (which > 0) save(activity, toolId, reading, projects.get(which - 1).id, names[which].toString());
                    else askText(activity, R.string.projects_new, R.string.projects_name, "", false,
                            name -> save(activity, toolId, reading, 0, name));
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        ThemeApplier.applyDialog(dialog);
    }

    private static void save(Context context, String toolId, CalculationHistoryItem reading, long projectId,
            String name) {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        DatabaseHelper.executeHistoryWork(() -> {
            int message = R.string.project_saved;
            try {
                ProjectStore store = new ProjectStore(app);
                long target = projectId > 0 ? projectId : store.create(name);
                store.addItem(target, toolId, reading.expression(), reading.result(), reading.payload(),
                        Confidence.of(app, toolId));
            } catch (RuntimeException failure) {
                message = R.string.project_error;
            }
            int shown = message;
            main.post(() -> Toast.makeText(app, app.getString(shown, name), Toast.LENGTH_SHORT).show());
        });
    }

    /** One text field dialog; blank names are ignored, blank notes are allowed. */
    static void askText(Context context, int title, int hint, String initial, boolean multiline,
            Consumer<String> done) {
        EditText field = new EditText(context);
        field.setHint(hint);
        field.setText(initial);
        field.setSingleLine(!multiline);
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(title)
                .setView(field)
                .setPositiveButton(android.R.string.ok, (d, which) -> {
                    String value = field.getText().toString().trim();
                    if (multiline || !value.isEmpty()) done.accept(value);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
        ThemeApplier.applyDialog(dialog);
        field.setTextColor(net.smartlogic.unitconverter.theme.ThemeManager.get().primaryContentColor());
        field.setHintTextColor(net.smartlogic.unitconverter.theme.ThemeManager.get().secondaryContentColor());
    }
}
