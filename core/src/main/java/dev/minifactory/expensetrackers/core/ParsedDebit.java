package dev.minifactory.expensetrackers.core;

/** A debit read from an SMS. */
public final class ParsedDebit {
    public ParsedDebit(long amountMinor, String merchant, long occurredAtMillis) {
        throw new UnsupportedOperationException();
    }

    public long amountMinor() {
        throw new UnsupportedOperationException();
    }

    /** The merchant, or an empty string if none was found. */
    public String merchant() {
        throw new UnsupportedOperationException();
    }

    public long occurredAtMillis() {
        throw new UnsupportedOperationException();
    }
}
