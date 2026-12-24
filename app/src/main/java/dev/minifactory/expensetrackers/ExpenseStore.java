package dev.minifactory.expensetrackers;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import dev.minifactory.expensetrackers.core.Expense;
import dev.minifactory.expensetrackers.core.ParsedDebit;

import java.util.List;

/** SQLite storage for expenses and processed SMS keys. */
public class ExpenseStore extends SQLiteOpenHelper {
    public ExpenseStore(Context context) {
        super(context, "expenses.db", null, 1);
        throw new UnsupportedOperationException();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new UnsupportedOperationException();
    }

    /** Adds the expense, ignoring its id, and returns the new id. */
    public long add(Expense expense) {
        throw new UnsupportedOperationException();
    }

    /** Adds a detected expense. Returns false if the key was already processed. */
    public boolean addFromSms(ParsedDebit debit, String smsKey) {
        throw new UnsupportedOperationException();
    }

    public boolean update(Expense expense) {
        throw new UnsupportedOperationException();
    }

    public boolean delete(long id) {
        throw new UnsupportedOperationException();
    }

    /** Returns the expense, or null if absent. */
    public Expense find(long id) {
        throw new UnsupportedOperationException();
    }

    /** All expenses, newest first. */
    public List<Expense> all() {
        throw new UnsupportedOperationException();
    }
}
