package dev.minifactory.expensetrackers.core;

/** One recorded expense. Amounts are in paise, times in epoch milliseconds. */
public final class Expense {
    private final long id;
    private final long amountMinor;
    private final String merchant;
    private final Category category;
    private final long occurredAtMillis;
    private final Source source;

    public Expense(long id, long amountMinor, String merchant, Category category,
                   long occurredAtMillis, Source source) {
        this.id = id;
        this.amountMinor = amountMinor;
        this.merchant = merchant == null ? "" : merchant;
        this.category = category;
        this.occurredAtMillis = occurredAtMillis;
        this.source = source;
    }

    public long id() {
        return id;
    }

    public long amountMinor() {
        return amountMinor;
    }

    public String merchant() {
        return merchant;
    }

    public Category category() {
        return category;
    }

    public long occurredAtMillis() {
        return occurredAtMillis;
    }

    public Source source() {
        return source;
    }
}
