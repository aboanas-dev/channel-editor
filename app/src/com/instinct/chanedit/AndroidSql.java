package com.instinct.chanedit;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import chanedit.SqliteFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** SQLite backend using the platform engine. Works on private copies in the cache dir. */
final class AndroidSql implements SqliteFile.Backend {
    private final byte[] data;
    private final File dir;

    static SqliteFile.Factory factory(final File cacheDir) {
        return new SqliteFile.Factory() {
            public SqliteFile.Backend open(byte[] d) { return new AndroidSql(d, cacheDir); }
        };
    }

    private AndroidSql(byte[] d, File dir) { data = d; this.dir = dir; }

    private File fresh() {
        try {
            File f = File.createTempFile("chan", ".db", dir);
            FileOutputStream o = new FileOutputStream(f);
            o.write(data);
            o.close();
            return f;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("cannot write temp database: " + e.getMessage());
        }
    }

    private static void wipe(File f) {
        f.delete();
        new File(f.getPath() + "-journal").delete();
        new File(f.getPath() + "-wal").delete();
        new File(f.getPath() + "-shm").delete();
    }

    public List<String[]> query(String sql) {
        File f = fresh();
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            Cursor c = db.rawQuery(sql, null);
            List<String[]> out = new ArrayList<>();
            while (c.moveToNext()) {
                String[] r = new String[c.getColumnCount()];
                for (int i = 0; i < r.length; i++) r[i] = c.isNull(i) ? null : c.getString(i);
                out.add(r);
            }
            c.close();
            return out;
        } finally {
            if (db != null) db.close();
            wipe(f);
        }
    }

    public byte[] applyAndDump(List<String> statements) {
        File f = fresh();
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            db.beginTransaction();
            try {
                for (String s : statements) db.execSQL(s);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
            Cursor c = db.rawQuery("PRAGMA integrity_check", null);
            boolean ok = c.moveToFirst() && "ok".equals(c.getString(0));
            c.close();
            if (!ok) throw new IllegalStateException("SQLite integrity check failed after the edit");
            db.close();
            db = null;
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return bo.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e.getMessage());
        } finally {
            if (db != null) db.close();
            wipe(f);
        }
    }
}
