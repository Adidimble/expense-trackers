package dev.minifactory.expensetrackers.core;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Calculations over lists of expenses. */
public final class ExpenseMath {
    private ExpenseMath() {
    }

    /** Sum in paise of the expenses that fall in the given month in the given zone. */
    public static long monthTotal(List<Expense> expenses, YearMonth month, ZoneId zone) {
        long total = 0;
        for (Expense e : expenses) {
            if (YearMonth.from(Instant.ofEpochMilli(e.occurredAtMillis()).atZone(zone))
                    .equals(month)) {
                total = Math.addExact(total, e.amountMinor());
            }
        }
        return total;
    }

    /** Returns a new list ordered newest first. */
    public static List<Expense> newestFirst(List<Expense> expenses) {
        List<Expense> sorted = new ArrayList<>(expenses);
        Comparator<Expense> oldestFirst = Comparator.comparingLong(Expense::occurredAtMillis)
                .thenComparingLong(Expense::id);
        Collections.sort(sorted, oldestFirst.reversed());
        return sorted;
    }
}
