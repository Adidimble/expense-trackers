package dev.minifactory.expensetrackers.core;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

/** Calculations over lists of expenses. */
public final class ExpenseMath {
    private ExpenseMath() {
    }

    /** Sum in paise of the expenses that fall in the given month in the given zone. */
    public static long monthTotal(List<Expense> expenses, YearMonth month, ZoneId zone) {
        throw new UnsupportedOperationException();
    }

    /** Returns a new list ordered newest first. */
    public static List<Expense> newestFirst(List<Expense> expenses) {
        throw new UnsupportedOperationException();
    }
}
