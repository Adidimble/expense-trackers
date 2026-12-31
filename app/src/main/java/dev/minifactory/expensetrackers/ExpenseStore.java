package dev.minifactory.expensetrackers;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import dev.minifactory.expensetrackers.core.Category;
import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.ParsedDebit;
import dev.minifactory.expensetrackers.core.Source;

import java.util.ArrayList;
import java.util.List;

/** SQLite storage for expenses and processed SMS keys. */
public class ExpenseStore extends SQLiteOpenHelper {
    private static final String EXPENSES = "expenses";
    private static final String SMS_KEYS = "processed_sms";
    private static final String[] COLUMNS =
            {"id", "amount_minor", "merchant", "category", "occurred_at", "source"};

    public ExpenseStore(Context context) {
        super(context, "expenses.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + EXPENSES + " (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "amount_minor INTEGER, merchant TEXT, category TEXT, occurred_at INTEGER, "
                + "source TEXT)");
        db.execSQL("CREATE TABLE " + SMS_KEYS + " (sms_key TEXT PRIMARY KEY)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Version 1 is the only schema so far.
    }

    /** Adds the expense, ignoring its id, and returns the new id. */
    public long add(Expense expense) {
        return getWritableDatabase().insertOrThrow(EXPENSES, null, values(expense));
    }

    /** Adds a detected expense. Returns false if the key was already processed. */
    public boolean addFromSms(ParsedDebit debit, String smsKey) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues key = new ContentValues();
            key.put("sms_key", smsKey);
            if (db.insertWithOnConflict(SMS_KEYS, null, key, SQLiteDatabase.CONFLICT_IGNORE) == -1) {
                return false;
            }
            db.insertOrThrow(EXPENSES, null, values(new Expense(0, debit.amountMinor(),
                    debit.merchant(), Category.OTHER, debit.occurredAtMillis(), Source.SMS)));
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public boolean update(Expense expense) {
        return getWritableDatabase().update(EXPENSES, values(expense), "id = ?",
                new String[] {Long.toString(expense.id())}) > 0;
    }

    public boolean delete(long id) {
        return getWritableDatabase().delete(EXPENSES, "id = ?",
                new String[] {Long.toString(id)}) > 0;
    }

    /** Returns the expense, or null if absent. */
    public Expense find(long id) {
        try (Cursor c = getReadableDatabase().query(EXPENSES, COLUMNS, "id = ?",
                new String[] {Long.toString(id)}, null, null, null)) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    /** All expenses, newest first. */
    public List<Expense> all() {
        List<Expense> expenses = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(EXPENSES, COLUMNS, null, null, null, null,
                "occurred_at DESC, id DESC")) {
            while (c.moveToNext()) {
                expenses.add(read(c));
            }
        }
        return expenses;
    }

    private static ContentValues values(Expense expense) {
        ContentValues values = new ContentValues();
        values.put("amount_minor", expense.amountMinor());
        values.put("merchant", expense.merchant());
        values.put("category", expense.category().name());
        values.put("occurred_at", expense.occurredAtMillis());
        values.put("source", expense.source().name());
        return values;
    }

    /** Reads a row selected with COLUMNS. */
    private static Expense read(Cursor c) {
        return new Expense(c.getLong(0), c.getLong(1), c.getString(2),
                Category.valueOf(c.getString(3)), c.getLong(4), Source.valueOf(c.getString(5)));
    }
}
