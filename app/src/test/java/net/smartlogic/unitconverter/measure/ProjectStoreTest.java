package net.smartlogic.unitconverter.measure;

import android.app.Application;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import net.smartlogic.unitconverter.helper.DatabaseHelper;
import net.smartlogic.unitconverter.measure.projects.ProjectStore;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 35)
public class ProjectStoreTest {
    private final Context context = RuntimeEnvironment.getApplication();

    @Test public void versionFourUpgradeKeepsHistoryAndAddsProjectTables() {
        File file = context.getDatabasePath("UnitCalc.db");
        file.getParentFile().mkdirs();
        try (SQLiteDatabase old = SQLiteDatabase.openOrCreateDatabase(file, null)) {
            old.execSQL("CREATE TABLE calculation_history(id INTEGER PRIMARY KEY AUTOINCREMENT, expression TEXT,"
                    + " result TEXT, created_at INTEGER, calculator_id TEXT, payload TEXT)");
            old.execSQL("INSERT INTO calculation_history(expression, result, created_at, calculator_id)"
                    + " VALUES('1+1', '2', 5, 'calculator')");
            old.setVersion(4);
        }
        try (DatabaseHelper helper = new DatabaseHelper(context)) {
            assertEquals(1, helper.getAllHistory().size());
        }
        assertTrue(new ProjectStore(context).projects().isEmpty());
    }

    @Test public void deletedProjectComesBackWithItsMeasurements() throws Exception {
        ProjectStore store = new ProjectStore(context);
        long id = store.create("Living room");
        store.setNote(id, "Check wall B");
        store.addItem(id, "pythagoras", "a 3, b 4", "c = 5", null, "exact");
        ProjectStore.Deleted deleted = store.deleteProject(id);
        assertTrue(store.projects().isEmpty());
        assertTrue(store.items(id).isEmpty());
        store.restoreProject(deleted);
        assertEquals("Check wall B", store.project(id).note);
        assertEquals("c = 5", store.items(id).get(0).value());
        assertEquals(1, store.project(id).items);

    }
}
