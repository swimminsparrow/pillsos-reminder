package swimminsparrow.ricordamelo.core.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import swimminsparrow.ricordamelo.core.data.models.Farmaco;
import swimminsparrow.ricordamelo.core.data.dao.SOSMessageDao;
import swimminsparrow.ricordamelo.core.data.dao.SOSOutboxDao;

/**
 * SQLite open-helper for the app database.
 *
 * VERSION HISTORY
 *  1 – original schema (AvvertimiTable only)
 *  2 – added AppSettingsTable; migrated previousAlarms from SharedPreferences
 *  3 – added SOS messaging and outbox tables (sos_sent_history, sos_received_history, sos_outbox)
 *  4 – added interval/cycle calendar patterns to AvvertimiTable (ScheduleType, IntervalDays, CycleOn, CycleOff, StartDate)
 *      and merged Ore & Minuti into single Times column ("08:30,14:00,20:15")
 */
public class AvvertimiDBHelper extends SQLiteOpenHelper {

    public static final int    DATABASE_VERSION = 4;
    public static final String DATABASE_NAME    = "AvvertimiDatabase";

    public AvvertimiDBHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(Farmaco.FarmacoTable.SQL_CREATE);
        db.execSQL(SOSMessageDao.SQL_CREATE_SENT);
        db.execSQL(SOSMessageDao.SQL_CREATE_RECEIVED);
        db.execSQL(SOSOutboxDao.SQL_CREATE_OUTBOX);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            db.execSQL(SOSMessageDao.SQL_CREATE_SENT);
            db.execSQL(SOSMessageDao.SQL_CREATE_RECEIVED);
            db.execSQL(SOSOutboxDao.SQL_CREATE_OUTBOX);
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE " + Farmaco.FarmacoTable.TABLE_NAME + " ADD COLUMN " + Farmaco.FarmacoTable.SCHEDULE_TYPE + " INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE " + Farmaco.FarmacoTable.TABLE_NAME + " ADD COLUMN " + Farmaco.FarmacoTable.INTERVAL_DAYS + " INTEGER DEFAULT 1");
            db.execSQL("ALTER TABLE " + Farmaco.FarmacoTable.TABLE_NAME + " ADD COLUMN " + Farmaco.FarmacoTable.CYCLE_ON + " INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE " + Farmaco.FarmacoTable.TABLE_NAME + " ADD COLUMN " + Farmaco.FarmacoTable.CYCLE_OFF + " INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE " + Farmaco.FarmacoTable.TABLE_NAME + " ADD COLUMN " + Farmaco.FarmacoTable.START_DATE + " INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE " + Farmaco.FarmacoTable.TABLE_NAME + " ADD COLUMN " + Farmaco.FarmacoTable.TIMES + " TEXT");
            migrateLegacyTimes(db);
        }
    }

    private void migrateLegacyTimes(SQLiteDatabase db) {
        android.database.Cursor cursor = db.query(Farmaco.FarmacoTable.TABLE_NAME,
                new String[]{Farmaco.FarmacoTable.ID, Farmaco.FarmacoTable.ORE, Farmaco.FarmacoTable.MINUTI},
                null, null, null, null, null);
        if (cursor == null) return;
        try {
            while (cursor.moveToNext()) {
                int id = cursor.getInt(0);
                String oreStr = cursor.getString(1);
                String minStr = cursor.getString(2);
                if (oreStr != null && minStr != null && !oreStr.isEmpty() && !minStr.isEmpty()) {
                    String[] ore = oreStr.split(",");
                    String[] min = minStr.split(",");
                    int count = Math.min(ore.length, min.length);
                    java.util.List<String> combined = new java.util.ArrayList<>();
                    for (int i = 0; i < count; i++) {
                        try {
                            int h = Integer.parseInt(ore[i].trim());
                            int m = Integer.parseInt(min[i].trim());
                            combined.add(String.format(java.util.Locale.US, "%02d:%02d", h, m));
                        } catch (NumberFormatException ignored) {}
                    }
                    if (!combined.isEmpty()) {
                        android.content.ContentValues cv = new android.content.ContentValues();
                        cv.put(Farmaco.FarmacoTable.TIMES, android.text.TextUtils.join(",", combined));
                        db.update(Farmaco.FarmacoTable.TABLE_NAME, cv,
                                Farmaco.FarmacoTable.ID + " = ?", new String[]{String.valueOf(id)});
                    }
                }
            }
        } finally {
            cursor.close();
        }
    }

    @Override
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Keep current schema when downgrading during development.
    }
}