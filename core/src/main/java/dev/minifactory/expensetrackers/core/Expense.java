package dev.minifactory.expensetrackers.core;

/** One recorded expense. Amounts are in paise, times in epoch milliseconds. */
public final class Expense {
    public Expense(long id, long amountMinor, String merchant, Category category,
                   long occurredAtMillis, Source source) {
        throw new UnsupportedOperationException();
    }

    public long id() {
        throw new UnsupportedOperationException();
    }

    public long amountMinor() {
        throw new UnsupportedOperationException();
    }

    public String merchant() {
        throw new UnsupportedOperationException();
    }

    public Category category() {
        throw new UnsupportedOperationException();
    }

    public long occurredAtMillis() {
        throw new UnsupportedOperationException();
    }

    public Source source() {
        throw new UnsupportedOperationException();
    }
}
