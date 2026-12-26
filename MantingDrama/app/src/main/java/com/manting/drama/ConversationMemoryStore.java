package com.manting.drama;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Small, local-first conversation memory for low-RAM Android TV devices.
 *
 * Privacy contract:
 * - Memory is OFF until the user explicitly enables it.
 * - Only text is stored; callers must never pass raw audio.
 * - No network or cloud upload is performed by this class.
 * - All database operations are short and intended to run off the UI thread.
 */
public final class ConversationMemoryStore extends SQLiteOpenHelper {
    private final Context appContext;
    private static final String DB_NAME = "manting_memory.db";
    private static final int DB_VERSION = 1;
    private static final String PREFS = "manting_memory_consent";
    private static final String KEY_ENABLED = "memory_enabled";
    private static final int MAX_MESSAGES = 3000;

    public static final class Message {
        public final long id;
        public final long conversationId;
        public final String role;
        public final String text;
        public final long createdAt;

        Message(long id, long conversationId, String role, String text, long createdAt) {
            this.id = id;
            this.conversationId = conversationId;
            this.role = role;
            this.text = text;
            this.createdAt = createdAt;
        }
    }

    public static final class Preference {
        public final long id;
        public final String category;
        public final String value;
        public final String source;
        public final long updatedAt;

        Preference(long id, String category, String value, String source, long updatedAt) {
            this.id = id;
            this.category = category;
            this.value = value;
            this.source = source;
            this.updatedAt = updatedAt;
        }
    }

    public ConversationMemoryStore(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
        appContext = context.getApplicationContext();
        setWriteAheadLoggingEnabled(false);
    }

    public static boolean isEnabled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false);
    }

    /** Call only after the user has seen and accepted the memory explanation. */
    public static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE conversations (" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL DEFAULT ''," +
                "created_at INTEGER NOT NULL," +
                "updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE messages (" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "conversation_id INTEGER NOT NULL," +
                "role TEXT NOT NULL CHECK(role IN ('user','assistant','system'))," +
                "body TEXT NOT NULL," +
                "created_at INTEGER NOT NULL," +
                "FOREIGN KEY(conversation_id) REFERENCES conversations(_id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX idx_messages_conversation_time " +
                "ON messages(conversation_id, created_at)");
        db.execSQL("CREATE INDEX idx_messages_time ON messages(created_at)");
        db.execSQL("CREATE TABLE preferences (" +
                "_id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "category TEXT NOT NULL," +
                "value TEXT NOT NULL," +
                "source TEXT NOT NULL DEFAULT 'user', " +
                "updated_at INTEGER NOT NULL," +
                "UNIQUE(category,value))");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future migrations must preserve user data; never drop tables here.
    }

    public long startConversation(String title) {
        if (!isEnabled(appContext)) return -1L;
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("title", safe(title, 160));
        values.put("created_at", now);
        values.put("updated_at", now);
        return getWritableDatabase().insert("conversations", null, values);
    }

    public boolean appendMessage(long conversationId, String role, String text) {
        if (!isEnabled(getContext()) || conversationId <= 0) return false;
        if (!("user".equals(role) || "assistant".equals(role) || "system".equals(role))) return false;
        String body = safe(text, 12000);
        if (body.trim().isEmpty()) return false;

        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("conversation_id", conversationId);
        values.put("role", role);
        values.put("body", body);
        values.put("created_at", now);
        long inserted = db.insert("messages", null, values);
        if (inserted < 0) return false;

        ContentValues update = new ContentValues();
        update.put("updated_at", now);
        db.update("conversations", update, "_id=?", new String[]{String.valueOf(conversationId)});
        pruneIfNeeded(db);
        return true;
    }

    public List<Message> searchMessages(String query, int limit) {
        ArrayList<Message> result = new ArrayList<>();
        if (!isEnabled(getContext())) return result;
        String term = query == null ? "" : query.trim();
        if (term.isEmpty()) return result;
        int safeLimit = Math.max(1, Math.min(limit, 100));
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,conversation_id,role,body,created_at FROM messages " +
                "WHERE body LIKE ? ESCAPE '\\' ORDER BY created_at DESC LIMIT ?",
                new String[]{"%" + escapeLike(term) + "%", String.valueOf(safeLimit)});
        try {
            while (c.moveToNext()) result.add(new Message(
                    c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getLong(4)));
        } finally { c.close(); }
        return result;
    }

    public List<Message> getRecentMessages(long conversationId, int limit) {
        ArrayList<Message> result = new ArrayList<>();
        if (!isEnabled(getContext()) || conversationId <= 0) return result;
        int safeLimit = Math.max(1, Math.min(limit, 100));
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,conversation_id,role,body,created_at FROM messages " +
                "WHERE conversation_id=? ORDER BY created_at DESC LIMIT ?",
                new String[]{String.valueOf(conversationId), String.valueOf(safeLimit)});
        try {
            while (c.moveToNext()) result.add(new Message(
                    c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getLong(4)));
        } finally { c.close(); }
        java.util.Collections.reverse(result);
        return result;
    }

    /** Stores an explicit or inferred preference; inferred values must be labelled as such. */
    public boolean putPreference(String category, String value, boolean userConfirmed) {
        if (!isEnabled(getContext())) return false;
        String c = safe(category, 80).trim();
        String v = safe(value, 240).trim();
        if (c.isEmpty() || v.isEmpty()) return false;
        ContentValues values = new ContentValues();
        values.put("category", c);
        values.put("value", v);
        values.put("source", userConfirmed ? "user" : "inferred");
        values.put("updated_at", System.currentTimeMillis());
        long id = getWritableDatabase().insertWithOnConflict(
                "preferences", null, values, SQLiteDatabase.CONFLICT_REPLACE);
        return id >= 0;
    }

    public List<Preference> getPreferences() {
        ArrayList<Preference> result = new ArrayList<>();
        if (!isEnabled(getContext())) return result;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,category,value,source,updated_at FROM preferences ORDER BY updated_at DESC",
                null);
        try {
            while (c.moveToNext()) result.add(new Preference(
                    c.getLong(0), c.getString(1), c.getString(2), c.getString(3), c.getLong(4)));
        } finally { c.close(); }
        return result;
    }

    public boolean deleteMessage(long messageId) {
        if (!isEnabled(getContext()) || messageId <= 0) return false;
        return getWritableDatabase().delete("messages", "_id=?",
                new String[]{String.valueOf(messageId)}) > 0;
    }

    public boolean deletePreference(long preferenceId) {
        if (!isEnabled(getContext()) || preferenceId <= 0) return false;
        return getWritableDatabase().delete("preferences", "_id=?",
                new String[]{String.valueOf(preferenceId)}) > 0;
    }

    public void clearAllMemory(Context context) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("messages", null, null);
            db.delete("conversations", null, null);
            db.delete("preferences", null, null);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        setEnabled(context, false);
    }

    /** Export is returned to the caller; this method never uploads or shares it. */
    public JSONObject exportJson() throws JSONException {
        JSONObject root = new JSONObject();
        JSONArray messages = new JSONArray();
        JSONArray preferences = new JSONArray();
        if (isEnabled(getContext())) {
            Cursor m = getReadableDatabase().rawQuery(
                    "SELECT conversation_id,role,body,created_at FROM messages ORDER BY created_at ASC", null);
            try {
                while (m.moveToNext()) {
                    JSONObject row = new JSONObject();
                    row.put("conversationId", m.getLong(0));
                    row.put("role", m.getString(1));
                    row.put("text", m.getString(2));
                    row.put("createdAt", m.getLong(3));
                    messages.put(row);
                }
            } finally { m.close(); }
            for (Preference p : getPreferences()) {
                JSONObject row = new JSONObject();
                row.put("category", p.category);
                row.put("value", p.value);
                row.put("source", p.source);
                row.put("updatedAt", p.updatedAt);
                preferences.put(row);
            }
        }
        root.put("memoryEnabled", isEnabled(appContext));
        root.put("messages", messages);
        root.put("preferences", preferences);
        return root;
    }

    private void pruneIfNeeded(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM messages", null);
        int count = 0;
        try { if (c.moveToFirst()) count = c.getInt(0); } finally { c.close(); }
        if (count > MAX_MESSAGES) {
            db.execSQL("DELETE FROM messages WHERE _id IN (" +
                    "SELECT _id FROM messages ORDER BY created_at ASC LIMIT " +
                    (count - MAX_MESSAGES) + ")");
        }
    }

    private static String safe(String value, int max) {
        if (value == null) return "";
        String s = value.replace("\u0000", "").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
