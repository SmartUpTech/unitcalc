package net.smartlogic.unitconverter.measure.projects;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.smartlogic.unitconverter.helper.DatabaseHelper;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Projects and their measurements. Call on DatabaseHelper.executeHistoryWork. */
public final class ProjectStore {
    public static final class Project {
        public final long id, updatedAt;
        public final String name, note;
        public final int items;

        Project(long id, String name, String note, long updatedAt, int items) {
            this.id = id;
            this.name = name;
            this.note = note;
            this.updatedAt = updatedAt;
            this.items = items;
        }
    }

    public static final class Item {
        public final long id, projectId, createdAt;
        public final String toolId, payload, confidence;

        Item(long id, long projectId, String toolId, String payload, String confidence, long createdAt) {
            this.id = id;
            this.projectId = projectId;
            this.toolId = toolId;
            this.payload = payload;
            this.confidence = confidence;
            this.createdAt = createdAt;
        }

        public String label() { return field("label"); }

        public String value() { return field("result"); }

        private String field(String name) {
            try { return new JSONObject(payload).optString(name); }
            catch (JSONException | NullPointerException broken) { return ""; }
        }
    }

    /** Everything needed to put a deleted project back with its original ids. */
    public static final class Deleted {
        final Project project;
        final long createdAt;
        final List<Item> items;

        Deleted(Project project, long createdAt, List<Item> items) {
            this.project = project;
            this.createdAt = createdAt;
            this.items = items;
        }
    }

    private final Context context;

    public ProjectStore(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    public static void createTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS measure_project(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " name TEXT, note TEXT, created_at INTEGER, updated_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS measure_item(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " project_id INTEGER, tool_id TEXT, value_si REAL, unit TEXT, payload TEXT,"
                + " confidence TEXT, created_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS measure_photo(id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " project_id INTEGER, path TEXT, labels TEXT, created_at INTEGER)");
    }

    private interface Query<T> { T run(SQLiteDatabase db); }

    private <T> T with(Query<T> query) {
        try (DatabaseHelper helper = new DatabaseHelper(context)) {
            return query.run(helper.getWritableDatabase());
        }
    }

    /** Most recently edited first. */
    public List<Project> projects() {
        return with(db -> queryProjects(db, null, null));
    }

    @Nullable public Project project(long id) {
        return with(db -> {
            List<Project> found = queryProjects(db, "WHERE p.id = ?", new String[]{Long.toString(id)});
            return found.isEmpty() ? null : found.get(0);
        });
    }

    private static List<Project> queryProjects(SQLiteDatabase db, String where, String[] args) {
        List<Project> result = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT p.id, p.name, p.note, p.updated_at,"
                + " (SELECT COUNT(*) FROM measure_item i WHERE i.project_id = p.id)"
                + " FROM measure_project p " + (where == null ? "" : where)
                + " ORDER BY p.updated_at DESC, p.id DESC", args)) {
            while (c.moveToNext()) {
                result.add(new Project(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getInt(4)));
            }
        }
        return result;
    }

    public long create(@NonNull String name) {
        return with(db -> {
            long now = System.currentTimeMillis();
            ContentValues values = new ContentValues();
            values.put("name", name);
            values.put("note", "");
            values.put("created_at", now);
            values.put("updated_at", now);
            return db.insertOrThrow("measure_project", null, values);
        });
    }

    public void rename(long id, String name) { set(id, "name", name); }

    public void setNote(long id, String note) { set(id, "note", note); }

    private void set(long id, String column, String value) {
        with(db -> {
            ContentValues values = new ContentValues();
            values.put(column, value);
            values.put("updated_at", System.currentTimeMillis());
            return db.update("measure_project", values, "id = ?", new String[]{Long.toString(id)});
        });
    }

    public List<Item> items(long projectId) {
        return with(db -> queryItems(db, projectId));
    }

    private static List<Item> queryItems(SQLiteDatabase db, long projectId) {
        List<Item> result = new ArrayList<>();
        try (Cursor c = db.query("measure_item",
                new String[]{"id", "project_id", "tool_id", "payload", "confidence", "created_at"},
                "project_id = ?", new String[]{Long.toString(projectId)}, null, null, "id")) {
            while (c.moveToNext()) {
                result.add(new Item(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3),
                        c.getString(4), c.getLong(5)));
            }
        }
        return result;
    }

    /** value_si stays empty until a tool reports its reading in SI units. */
    public long addItem(long projectId, String toolId, String label, String result, @Nullable String data,
            String confidence) {
        String payload;
        try { payload = new JSONObject().put("label", label).put("result", result).putOpt("data", data).toString(); }
        catch (JSONException impossible) { throw new IllegalStateException(impossible); }
        return with(db -> {
            long id = db.insertOrThrow("measure_item", null,
                    itemValues(projectId, toolId, payload, confidence, System.currentTimeMillis()));
            touch(db, projectId);
            return id;
        });
    }

    private static ContentValues itemValues(long projectId, String toolId, String payload, String confidence,
            long createdAt) {
        ContentValues values = new ContentValues();
        values.put("project_id", projectId);
        values.put("tool_id", toolId);
        values.put("payload", payload);
        values.put("confidence", confidence);
        values.put("created_at", createdAt);
        return values;
    }

    private static void touch(SQLiteDatabase db, long projectId) {
        ContentValues values = new ContentValues();
        values.put("updated_at", System.currentTimeMillis());
        db.update("measure_project", values, "id = ?", new String[]{Long.toString(projectId)});
    }

    public void deleteItem(Item item) {
        with(db -> {
            db.delete("measure_item", "id = ?", new String[]{Long.toString(item.id)});
            touch(db, item.projectId);
            return null;
        });
    }

    public void restoreItem(Item item) {
        with(db -> {
            restore(db, item);
            touch(db, item.projectId);
            return null;
        });
    }

    private static void restore(SQLiteDatabase db, Item item) {
        ContentValues values = itemValues(item.projectId, item.toolId, item.payload, item.confidence, item.createdAt);
        values.put("id", item.id);
        db.insertWithOnConflict("measure_item", null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    @Nullable public Deleted deleteProject(long id) {
        return with(db -> {
            String[] args = {Long.toString(id)};
            List<Project> found = queryProjects(db, "WHERE p.id = ?", args);
            if (found.isEmpty()) return null;
            long createdAt = 0;
            try (Cursor c = db.query("measure_project", new String[]{"created_at"}, "id = ?", args, null, null, null)) {
                if (c.moveToFirst()) createdAt = c.getLong(0);
            }
            Deleted deleted = new Deleted(found.get(0), createdAt, queryItems(db, id));
            db.beginTransaction();
            try {
                db.delete("measure_item", "project_id = ?", args);
                db.delete("measure_photo", "project_id = ?", args);
                db.delete("measure_project", "id = ?", args);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return deleted;
        });
    }

    public void restoreProject(Deleted deleted) {
        with(db -> {
            db.beginTransaction();
            try {
                ContentValues values = new ContentValues();
                values.put("id", deleted.project.id);
                values.put("name", deleted.project.name);
                values.put("note", deleted.project.note);
                values.put("created_at", deleted.createdAt);
                values.put("updated_at", deleted.project.updatedAt);
                db.insertWithOnConflict("measure_project", null, values, SQLiteDatabase.CONFLICT_IGNORE);
                for (Item item : deleted.items) restore(db, item);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            return null;
        });
    }
}
