package dev.minifactory.expensetrackers.core;

/** A debit read from an SMS. */
public final class ParsedDebit {
    private final long amountMinor;
    private final String merchant;
    private final long occurredAtMillis;

    public ParsedDebit(long amountMinor, String merchant, long occurredAtMillis) {
        this.amountMinor = amountMinor;
        this.merchant = merchant == null ? "" : merchant;
        this.occurredAtMillis = occurredAtMillis;
    }

    public long amountMinor() {
        return amountMinor;
    }

    /** The merchant, or an empty string if none was found. */
    public String merchant() {
        return merchant;
    }

    public long occurredAtMillis() {
        return occurredAtMillis;
    }
}
